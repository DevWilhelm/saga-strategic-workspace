package com.rin.sagasia.service.impl;

import com.rin.sagasia.config.LeaveClock;
import com.rin.sagasia.dto.leave.*;
import com.rin.sagasia.entity.LeaveApprover;
import com.rin.sagasia.entity.LeaveRequest;
import com.rin.sagasia.entity.LeaveSetting;
import com.rin.sagasia.entity.PublicHoliday;
import com.rin.sagasia.entity.User;
import com.rin.sagasia.enums.*;
import com.rin.sagasia.exception.BusinessConflictException;
import com.rin.sagasia.exception.FieldValidationException;
import com.rin.sagasia.exception.ResourceNotFoundException;
import com.rin.sagasia.repository.FileRepository;
import com.rin.sagasia.repository.LeaveApproverRepository;
import com.rin.sagasia.repository.LeaveRequestRepository;
import com.rin.sagasia.repository.LeaveSettingRepository;
import com.rin.sagasia.repository.PublicHolidayRepository;
import com.rin.sagasia.repository.UserRepository;
import com.rin.sagasia.security.UserPrincipal;
import com.rin.sagasia.service.LeaveService;
import com.rin.sagasia.util.ExcelHelper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

/**
 * The leave rules from SPEC.md, "Leave Requests". Section numbers in comments refer to that spec.
 * Balances are always worked out from the requests themselves, never stored.
 */
@Service
@RequiredArgsConstructor
public class LeaveServiceImpl implements LeaveService {

    /** Statuses that use days: they count towards balances and block overlapping requests. */
    private static final Set<LeaveStatus> HOLDS_DAYS =
            EnumSet.of(LeaveStatus.PENDING, LeaveStatus.PENDING_FINAL, LeaveStatus.APPROVED, LeaveStatus.RECORDED);
    /** Waiting for a decision at either approval step. */
    private static final Set<LeaveStatus> WAITING = EnumSet.of(LeaveStatus.PENDING, LeaveStatus.PENDING_FINAL);
    private static final BigDecimal HALF = new BigDecimal("0.5");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);
    private static final int MAX_CALENDAR_DAYS = 62;
    private static final int MAX_SETTING = 366;

    private static final Map<String, Integer> DEFAULT_SETTINGS = Map.of(
            LeaveSetting.PERSONAL_DAYS, 3,
            LeaveSetting.ANNUAL_DAYS, 6,
            LeaveSetting.ANNUAL_WAIT_MONTHS_AFTER_PROBATION, 6,
            LeaveSetting.NOTICE_WORKING_DAYS, 3,
            LeaveSetting.SICK_BACKDATE_DAYS, 30);

    private final LeaveRequestRepository leaveRequestRepository;
    private final LeaveSettingRepository leaveSettingRepository;
    private final PublicHolidayRepository publicHolidayRepository;
    private final UserRepository userRepository;
    private final FileRepository fileRepository;
    private final LeaveApproverRepository leaveApproverRepository;
    private final LeaveClock leaveClock;

    @Value("${app.leave.first-approver-email:kanchanin.s@sagasiaconsulting.com}")
    private String defaultFirstApproverEmail;

    @Value("${app.leave.final-approver-email:shin@sagasiaconsulting.com}")
    private String defaultFinalApproverEmail;

    // ------------------------------------------------------------------ approvers (section 9)

    /** The approver for a step: chosen on Leave Settings, else the account with the default email. Active users only. */
    private Optional<User> approver(ApprovalStep step) {
        Optional<User> chosen = leaveApproverRepository.findById(step).map(LeaveApprover::getUser);
        Optional<User> user = chosen.isPresent()
                ? chosen
                : userRepository.findByEmailIgnoreCase(step == ApprovalStep.FIRST ? defaultFirstApproverEmail : defaultFinalApproverEmail);
        return user.filter(u -> u.getStatus() == UserStatus.ACTIVE);
    }

    private static boolean is(Optional<User> user, UUID id) {
        return user.isPresent() && user.get().getId().equals(id);
    }

    // ------------------------------------------------------------------ balances (3.1)

    @Override
    @Transactional(readOnly = true)
    public LeaveBalanceResponse getBalances(Integer year, UUID userId, UserPrincipal actor) {
        User user = userId == null || userId.equals(actor.getId()) ? currentUser(actor) : findUser(userId);
        if (!user.getId().equals(actor.getId()) && !canSeeRequestsOf(actor, user)) {
            throw new AccessDeniedException("You can only see your own leave, or your team's.");
        }
        int y = year != null ? year : leaveClock.today().getYear();
        Map<String, Integer> settings = settings();
        Totals totals = totals(user, y);
        List<LeaveTypeBalance> balances = List.of(
                limited(LeaveType.PERSONAL, entitlement(user, LeaveType.PERSONAL, y, settings), totals),
                limited(LeaveType.ANNUAL, entitlement(user, LeaveType.ANNUAL, y, settings), totals),
                new LeaveTypeBalance(LeaveType.SICK, null, totals.taken(LeaveType.SICK), totals.pending(LeaveType.SICK), null));
        return new LeaveBalanceResponse(y, user.getId(), user.getName(), user.getEmploymentType(), user.getStartDate(),
                user.getProbationEndDate(), profileComplete(user), annualEligibleFrom(user, settings), balances);
    }

    private static LeaveTypeBalance limited(LeaveType type, BigDecimal entitlement, Totals totals) {
        BigDecimal taken = totals.taken(type);
        BigDecimal pending = totals.pending(type);
        return new LeaveTypeBalance(type, entitlement, taken, pending, entitlement.subtract(taken).subtract(pending));
    }

    /** 3.1: Personal for everyone from their start year; Annual for employees from the year they become eligible (Q4: in full). */
    private BigDecimal entitlement(User user, LeaveType type, int year, Map<String, Integer> settings) {
        if (!profileComplete(user) || user.getStartDate().getYear() > year) {
            return BigDecimal.ZERO;
        }
        return switch (type) {
            case PERSONAL -> BigDecimal.valueOf(settings.get(LeaveSetting.PERSONAL_DAYS));
            case ANNUAL -> {
                LocalDate eligible = annualEligibleFrom(user, settings);
                yield eligible == null || eligible.getYear() > year
                        ? BigDecimal.ZERO
                        : BigDecimal.valueOf(settings.get(LeaveSetting.ANNUAL_DAYS));
            }
            case SICK -> BigDecimal.ZERO;
        };
    }

    /** Q3: the wait (6 months) starts when probation ends, or on the start date when there is no probation. Null for interns. */
    private static LocalDate annualEligibleFrom(User user, Map<String, Integer> settings) {
        if (!profileComplete(user) || user.getEmploymentType() == EmploymentType.INTERN) {
            return null;
        }
        LocalDate from = user.getProbationEndDate() != null ? user.getProbationEndDate().plusDays(1) : user.getStartDate();
        return from.plusMonths(settings.get(LeaveSetting.ANNUAL_WAIT_MONTHS_AFTER_PROBATION));
    }

    private static boolean profileComplete(User user) {
        return user.getEmploymentType() != null && user.getStartDate() != null;
    }

    private Totals totals(User user, int year) {
        List<LeaveRequest> requests = leaveRequestRepository.findOverlapping(
                user.getId(), HOLDS_DAYS, LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31));
        return new Totals(requests);
    }

    /** Days held per type: taken = approved or recorded, pending = waiting for a decision. */
    private record Totals(List<LeaveRequest> requests) {
        BigDecimal taken(LeaveType type) {
            return sum(type, EnumSet.of(LeaveStatus.APPROVED, LeaveStatus.RECORDED));
        }

        BigDecimal pending(LeaveType type) {
            return sum(type, WAITING);
        }

        private BigDecimal sum(LeaveType type, Set<LeaveStatus> statuses) {
            return requests.stream()
                    .filter(r -> r.getLeaveType() == type && statuses.contains(r.getStatus()))
                    .map(LeaveRequest::getWorkingDays)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
        }
    }

    // ------------------------------------------------------------------ applying (3.2, 3.4)

    @Override
    @Transactional(readOnly = true)
    public LeavePreviewResponse preview(LeaveApplyRequest request, UserPrincipal actor) {
        Check check = check(request, currentUser(actor));
        return check.toPreview();
    }

    @Override
    @Transactional
    public LeaveRequestResponse apply(LeaveApplyRequest request, UserPrincipal actor) {
        User user = currentUser(actor);
        Check check = check(request, user);
        if (request.attachmentFileId() != null && !fileRepository.existsById(request.attachmentFileId())) {
            check.errors.add(error("attachmentFileId", "The attached file can't be found. Please attach it again."));
        }
        if (!check.errors.isEmpty()) {
            throw new FieldValidationException(check.errors);
        }

        LeaveRequest leave = LeaveRequest.builder()
                .user(user)
                .leaveType(request.leaveType())
                .startDate(request.startDate())
                .endDate(request.endDate())
                .partOfDay(partOfDay(request))
                .workingDays(check.days)
                .reason(trimToNull(request.reason()))
                .attachmentFileId(request.attachmentFileId())
                .createdBy(actor.getId())
                .updatedBy(actor.getId())
                .build();

        if (request.leaveType() == LeaveType.SICK) {
            // 3.3: sick leave needs no approval.
            leave.setStatus(LeaveStatus.RECORDED);
        } else if (is(approver(ApprovalStep.FIRST), user.getId())) {
            // C4: the first approver's own leave skips straight to the final approver.
            leave.setStatus(LeaveStatus.PENDING_FINAL);
        } else {
            // Everyone else, the final approver included (C5: then the first approval is final).
            leave.setStatus(LeaveStatus.PENDING);
        }
        return toResponse(leaveRequestRepository.save(leave), actor);
    }

    /** Everything about a request that can be checked before saving it. Errors block it; warnings don't. */
    private Check check(LeaveApplyRequest request, User user) {
        Check c = new Check();
        LocalDate today = leaveClock.today();
        Map<String, Integer> settings = settings();
        LeaveType type = request.leaveType();
        LocalDate start = request.startDate();
        LocalDate end = request.endDate();

        if (!profileComplete(user)) {
            c.errors.add(error("form", "Your start date and employment type aren't set yet. Ask your admin to add them on the Users page."));
            return c;
        }
        if (type == null) c.errors.add(error("leaveType", "Choose a type of leave."));
        if (start == null) c.errors.add(error("startDate", "Choose the first day of leave."));
        if (end == null) c.errors.add(error("endDate", "Choose the last day of leave."));
        if (!c.errors.isEmpty()) {
            return c;
        }
        if (end.isBefore(start)) {
            c.errors.add(error("endDate", "The last day can't be before the first day."));
            return c;
        }
        if (start.getYear() != end.getYear()) {
            c.errors.add(error("endDate", "Please split leave over New Year into two requests."));
            return c;
        }
        PartOfDay part = partOfDay(request);
        if (part != PartOfDay.FULL && !start.equals(end)) {
            c.errors.add(error("partOfDay", "A half day is only possible when the first and last day are the same."));
            return c;
        }

        // 3.2: working days only.
        List<PublicHoliday> holidays = publicHolidayRepository.findByHolidayDateBetweenOrderByHolidayDateAsc(start, end);
        c.holidays = holidays.stream().map(LeaveServiceImpl::toHolidayResponse).toList();
        c.days = workingDays(start, end, part, holidays);
        if (c.days.signum() == 0) {
            c.errors.add(error("endDate", "These dates have no working days."));
        }

        if (start.isBefore(user.getStartDate())) {
            c.errors.add(error("startDate", "Leave can't start before your start date, " + DAY.format(user.getStartDate()) + "."));
        }
        if (type == LeaveType.SICK) {
            int backdate = settings.get(LeaveSetting.SICK_BACKDATE_DAYS);
            if (start.isBefore(today.minusDays(backdate))) {
                c.errors.add(error("startDate", "Sick Leave can be recorded up to " + backdate + " days back."));
            }
        } else if (start.isBefore(today)) {
            c.errors.add(error("startDate", "Personal and Annual Leave can't start in the past."));
        }

        if (type == LeaveType.ANNUAL) {
            if (user.getEmploymentType() == EmploymentType.INTERN) {
                c.errors.add(error("leaveType", "Annual Leave isn't available for interns."));
            } else {
                LocalDate eligible = annualEligibleFrom(user, settings);
                if (start.isBefore(eligible)) {
                    c.errors.add(error("startDate", "Annual Leave is available from " + DAY.format(eligible) + "."));
                }
            }
        }
        // C10: Personal and Annual Leave need both approvers set up, with active accounts.
        if (type != LeaveType.SICK && (approver(ApprovalStep.FIRST).isEmpty() || approver(ApprovalStep.FINAL).isEmpty())) {
            c.errors.add(error("form", "Leave approvers aren't set up yet. Ask a Super Admin."));
        }
        if (type == LeaveType.PERSONAL && trimToNull(request.reason()) == null) {
            c.errors.add(error("reason", "Please give a reason for Personal Leave."));
        }

        // 3.3: no overlap with another request that holds days (two different half days are fine).
        for (LeaveRequest other : leaveRequestRepository.findOverlapping(user.getId(), HOLDS_DAYS, start, end)) {
            boolean differentHalves = start.equals(end) && other.getStartDate().equals(other.getEndDate())
                    && part != PartOfDay.FULL && other.getPartOfDay() != PartOfDay.FULL && part != other.getPartOfDay();
            if (!differentHalves) {
                LocalDate clash = start.isAfter(other.getStartDate()) ? start : other.getStartDate();
                c.errors.add(error("startDate", "You already have leave on " + DAY.format(clash) + "."));
                break;
            }
        }

        // 3.1: enough balance (Personal and Annual only).
        if (type != LeaveType.SICK) {
            Totals totals = totals(user, start.getYear());
            BigDecimal remaining = entitlement(user, type, start.getYear(), settings)
                    .subtract(totals.taken(type)).subtract(totals.pending(type));
            c.remainingBefore = remaining;
            c.remainingAfter = remaining.subtract(c.days);
            boolean typeAllowed = type != LeaveType.ANNUAL || user.getEmploymentType() != EmploymentType.INTERN;
            if (typeAllowed && c.days.signum() > 0 && c.days.compareTo(remaining) > 0) {
                c.errors.add(error("form", "You have " + days(remaining.max(BigDecimal.ZERO)) + " " + label(type)
                        + " days left this year; this request needs " + days(c.days) + "."));
            }
            // Q8: short notice is a warning only.
            int notice = settings.get(LeaveSetting.NOTICE_WORKING_DAYS);
            if (!start.isBefore(today) && workingDaysBetween(today, start) < notice) {
                c.warnings.add("Personal and Annual Leave should be requested at least " + notice
                        + " working days ahead. You can still submit; your manager will decide.");
            }
        }
        return c;
    }

    private static final class Check {
        final List<Map<String, String>> errors = new ArrayList<>();
        final List<String> warnings = new ArrayList<>();
        BigDecimal days = BigDecimal.ZERO;
        List<PublicHolidayResponse> holidays = List.of();
        BigDecimal remainingBefore;
        BigDecimal remainingAfter;

        LeavePreviewResponse toPreview() {
            return new LeavePreviewResponse(days, holidays, remainingBefore, remainingAfter, warnings, errors);
        }
    }

    /** 3.2: Monday–Friday minus public holidays; a half day counts 0.5. */
    static BigDecimal workingDays(LocalDate start, LocalDate end, PartOfDay part, List<PublicHoliday> holidays) {
        Set<LocalDate> off = holidays.stream().map(PublicHoliday::getHolidayDate).collect(Collectors.toSet());
        long count = start.datesUntil(end.plusDays(1)).filter(d -> isWorkingDay(d, off)).count();
        if (count == 1 && part != PartOfDay.FULL) {
            return HALF;
        }
        return BigDecimal.valueOf(count).setScale(1);
    }

    private static boolean isWorkingDay(LocalDate d, Set<LocalDate> holidays) {
        return d.getDayOfWeek() != DayOfWeek.SATURDAY && d.getDayOfWeek() != DayOfWeek.SUNDAY && !holidays.contains(d);
    }

    /** Working days strictly after today and before the first day of leave: the notice given. */
    private long workingDaysBetween(LocalDate today, LocalDate start) {
        if (!start.isAfter(today.plusDays(1))) {
            return 0;
        }
        Set<LocalDate> off = publicHolidayRepository
                .findByHolidayDateBetweenOrderByHolidayDateAsc(today.plusDays(1), start.minusDays(1)).stream()
                .map(PublicHoliday::getHolidayDate).collect(Collectors.toSet());
        return today.plusDays(1).datesUntil(start).filter(d -> isWorkingDay(d, off)).count();
    }

    // ------------------------------------------------------------------ deciding and cancelling (section 9)

    @Override
    @Transactional
    public LeaveRequestResponse approve(UUID id, String note, UserPrincipal actor) {
        LeaveRequest leave = findRequest(id);
        requireDecidable(leave, actor);
        User me = findUser(actor.getId());
        Instant now = leaveClock.now();
        String text = trimToNull(note);
        boolean finalStep = leave.getStatus() == LeaveStatus.PENDING_FINAL
                // C5: for the final approver's own leave, the first approval is final.
                || is(approver(ApprovalStep.FINAL), leave.getUser().getId());
        if (leave.getStatus() == LeaveStatus.PENDING) {
            leave.setFirstApprover(me);
            leave.setFirstDecidedAt(now);
            leave.setFirstDecisionNote(text);
        }
        if (finalStep) {
            leave.setStatus(LeaveStatus.APPROVED);
            leave.setApprover(me);
            leave.setDecidedAt(now);
            leave.setDecisionNote(text);
        } else {
            leave.setStatus(LeaveStatus.PENDING_FINAL);
        }
        leave.setUpdatedBy(actor.getId());
        return toResponse(leave, actor);
    }

    @Override
    @Transactional
    public LeaveRequestResponse reject(UUID id, String note, UserPrincipal actor) {
        LeaveRequest leave = findRequest(id);
        requireDecidable(leave, actor);
        if (trimToNull(note) == null) {
            throw new FieldValidationException("note", "Please give a reason for rejecting.");
        }
        // C7: either approver can reject at their own step; it ends the request.
        leave.setStatus(LeaveStatus.REJECTED);
        leave.setApprover(findUser(actor.getId()));
        leave.setDecidedAt(leaveClock.now());
        leave.setDecisionNote(note.trim());
        leave.setUpdatedBy(actor.getId());
        return toResponse(leave, actor);
    }

    private void requireDecidable(LeaveRequest leave, UserPrincipal actor) {
        if (leave.getUser().getId().equals(actor.getId())) {
            throw new AccessDeniedException("You can't approve or reject your own leave.");
        }
        if (!WAITING.contains(leave.getStatus())) {
            throw new BusinessConflictException("This request is already " + statusText(leave.getStatus()) + ".");
        }
        if (!canDecide(actor, leave)) {
            String who = leave.getStatus() == LeaveStatus.PENDING_FINAL ? "final" : "first";
            throw new AccessDeniedException("This request is waiting for the " + who + " approver"
                    + approver(leave.getStatus() == LeaveStatus.PENDING_FINAL ? ApprovalStep.FINAL : ApprovalStep.FIRST)
                    .map(u -> ", " + u.getName()).orElse("") + ".");
        }
    }

    /** C2, C3, C11: only the approver for the request's current step decides, never on their own leave. */
    private boolean canDecide(UserPrincipal actor, LeaveRequest leave) {
        if (actor == null || leave.getUser().getId().equals(actor.getId())) {
            return false;
        }
        return switch (leave.getStatus()) {
            case PENDING -> is(approver(ApprovalStep.FIRST), actor.getId());
            case PENDING_FINAL -> is(approver(ApprovalStep.FINAL), actor.getId());
            default -> false;
        };
    }

    @Override
    @Transactional
    public LeaveRequestResponse cancel(UUID id, UserPrincipal actor) {
        LeaveRequest leave = findRequest(id);
        if (leave.getStatus() == LeaveStatus.REJECTED || leave.getStatus() == LeaveStatus.CANCELLED) {
            throw new BusinessConflictException("This request is already " + statusText(leave.getStatus()) + ".");
        }
        if (!canCancel(actor, leave)) {
            boolean own = leave.getUser().getId().equals(actor.getId());
            String finalApprover = approver(ApprovalStep.FINAL).map(User::getName).orElse("the final approver");
            throw new AccessDeniedException(own
                    ? "This leave has had final approval, so it can't be cancelled. Ask " + finalApprover + " if your plans change."
                    : "Only the person who applied, or " + finalApprover + " after final approval, can cancel this request.");
        }
        leave.setStatus(LeaveStatus.CANCELLED);
        leave.setUpdatedBy(actor.getId());
        return toResponse(leave, actor);
    }

    /**
     * Section 9: the applicant can cancel while waiting at either step, and recorded sick leave; never after final
     * approval. After final approval only the final approver can cancel it (C9).
     */
    private boolean canCancel(UserPrincipal actor, LeaveRequest leave) {
        LeaveStatus status = leave.getStatus();
        if (leave.getUser().getId().equals(actor.getId())) {
            return WAITING.contains(status) || status == LeaveStatus.RECORDED;
        }
        return status == LeaveStatus.APPROVED && is(approver(ApprovalStep.FINAL), actor.getId());
    }

    @Override
    @Transactional(readOnly = true)
    public LeaveCountResponse countPendingForApprover(UserPrincipal actor) {
        ApprovalStep step = is(approver(ApprovalStep.FIRST), actor.getId()) ? ApprovalStep.FIRST
                : is(approver(ApprovalStep.FINAL), actor.getId()) ? ApprovalStep.FINAL
                : null;
        if (step == null) {
            return new LeaveCountResponse(0, null);
        }
        LeaveStatus waiting = step == ApprovalStep.FIRST ? LeaveStatus.PENDING : LeaveStatus.PENDING_FINAL;
        long count = leaveRequestRepository.findByStatusWithUsers(waiting).stream()
                .filter(r -> canDecide(actor, r))
                .count();
        return new LeaveCountResponse(count, step);
    }

    private static String statusText(LeaveStatus status) {
        return switch (status) {
            case PENDING -> "waiting for first approval";
            case PENDING_FINAL -> "waiting for final approval";
            default -> status.name().toLowerCase(Locale.ROOT);
        };
    }

    // ------------------------------------------------------------------ lists and calendar (Q17)

    @Override
    @Transactional(readOnly = true)
    public List<LeaveRequestResponse> getRequests(String scope, String status, Integer year, UserPrincipal actor) {
        int y = year != null ? year : leaveClock.today().getYear();
        String s = scope == null || scope.isBlank() ? "mine" : scope.trim().toLowerCase(Locale.ROOT);
        LeaveStatus statusFilter = parseStatus(status);

        List<LeaveRequest> requests = switch (s) {
            case "mine" -> forUsers(List.of(actor.getId()), y);
            case "team" -> actor.getRole() == Role.SUPER_ADMIN
                    ? forEveryone(y).stream().filter(r -> !r.getUser().getId().equals(actor.getId())).toList()
                    : forUsers(teamIds(actor), y);
            // C11, C12: for the two approvers, everything that has reached them or that they decided.
            case "approvals" -> forEveryone(y).stream()
                    .filter(r -> !r.getUser().getId().equals(actor.getId()))
                    .filter(r -> canDecide(actor, r)
                            || (r.getFirstApprover() != null && r.getFirstApprover().getId().equals(actor.getId()))
                            || (r.getApprover() != null && r.getApprover().getId().equals(actor.getId()))
                            || (r.getStatus() == LeaveStatus.PENDING_FINAL && is(approver(ApprovalStep.FINAL), actor.getId())))
                    .toList();
            case "all" -> {
                if (actor.getRole() != Role.SUPER_ADMIN) {
                    throw new AccessDeniedException("Only Super Admins can see everyone's leave.");
                }
                yield forEveryone(y);
            }
            default -> throw new IllegalArgumentException("scope must be mine, team, approvals or all.");
        };
        Comparator<LeaveRequest> order = statusFilter != null && WAITING.contains(statusFilter)
                ? Comparator.comparing(LeaveRequest::getCreatedAt)   // oldest waiting first
                : Comparator.comparing(LeaveRequest::getStartDate).reversed();
        return requests.stream()
                .filter(r -> statusFilter == null || r.getStatus() == statusFilter)
                .sorted(order)
                .map(r -> toResponse(r, actor))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<LeaveCalendarEntry> getCalendar(LocalDate from, LocalDate to, UserPrincipal actor) {
        if (from == null || to == null || to.isBefore(from)) {
            throw new IllegalArgumentException("Give a from and to date, with to on or after from.");
        }
        if (ChronoUnit.DAYS.between(from, to) > MAX_CALENDAR_DAYS) {
            throw new IllegalArgumentException("The calendar shows at most " + MAX_CALENDAR_DAYS + " days at a time.");
        }
        List<LeaveRequest> requests = actor.getRole() == Role.SUPER_ADMIN
                ? leaveRequestRepository.findForUsersBetween(true, List.of(UUID.randomUUID()), from, to)
                : leaveRequestRepository.findForUsersBetween(false, calendarIds(actor), from, to);
        return requests.stream()
                .filter(r -> HOLDS_DAYS.contains(r.getStatus()))
                .sorted(Comparator.comparing(LeaveRequest::getStartDate).thenComparing(r -> r.getUser().getName()))
                .map(r -> new LeaveCalendarEntry(r.getId(), r.getUser().getId(), r.getUser().getName(), r.getLeaveType(),
                        r.getStartDate(), r.getEndDate(), r.getPartOfDay(), r.getStatus()))
                .toList();
    }

    private List<LeaveRequest> forUsers(Collection<UUID> ids, int year) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return leaveRequestRepository.findForUsersBetween(false, ids, LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31));
    }

    private List<LeaveRequest> forEveryone(int year) {
        return leaveRequestRepository.findForUsersBetween(true, List.of(UUID.randomUUID()),
                LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31));
    }

    /** An Admin's team: the people whose manager they are. */
    private List<UUID> teamIds(UserPrincipal actor) {
        return userRepository.findAll().stream()
                .filter(u -> actor.getId().equals(u.getManagerId()))
                .map(User::getId)
                .toList();
    }

    /** Calendar: Admins see themselves and their team; Members see themselves, their teammates and their manager. */
    private List<UUID> calendarIds(UserPrincipal actor) {
        User me = findUser(actor.getId());
        Set<UUID> ids = new LinkedHashSet<>();
        ids.add(me.getId());
        if (actor.getRole() == Role.ADMIN) {
            ids.addAll(teamIds(actor));
        } else if (me.getManagerId() != null) {
            ids.add(me.getManagerId());
            userRepository.findAll().stream()
                    .filter(u -> me.getManagerId().equals(u.getManagerId()))
                    .forEach(u -> ids.add(u.getId()));
        }
        return new ArrayList<>(ids);
    }

    /** Whether the actor may see this person's requests and balance (Q17). */
    private boolean canSeeRequestsOf(UserPrincipal actor, User user) {
        return actor.getRole() == Role.SUPER_ADMIN
                || (actor.getRole() == Role.ADMIN && actor.getId().equals(user.getManagerId()))
                || is(approver(ApprovalStep.FIRST), actor.getId())
                || is(approver(ApprovalStep.FINAL), actor.getId());
    }

    // ------------------------------------------------------------------ report

    @Override
    @Transactional(readOnly = true)
    public List<LeaveReportRow> getReport(Integer year, UserPrincipal actor) {
        requireSuperAdmin(actor, "Only Super Admins can see the leave report.");
        int y = year != null ? year : leaveClock.today().getYear();
        Map<String, Integer> settings = settings();
        Map<UUID, List<LeaveRequest>> byUser = forEveryone(y).stream()
                .filter(r -> HOLDS_DAYS.contains(r.getStatus()))
                .collect(Collectors.groupingBy(r -> r.getUser().getId()));
        return userRepository.findByStatusOrderByNameAsc(UserStatus.ACTIVE).stream()
                .map(u -> {
                    Totals t = new Totals(byUser.getOrDefault(u.getId(), List.of()));
                    LeaveTypeBalance personal = limited(LeaveType.PERSONAL, entitlement(u, LeaveType.PERSONAL, y, settings), t);
                    LeaveTypeBalance annual = limited(LeaveType.ANNUAL, entitlement(u, LeaveType.ANNUAL, y, settings), t);
                    return new LeaveReportRow(u.getId(), u.getName(), u.getEmploymentType(), u.getStartDate(),
                            personal.entitlement(), personal.taken(), personal.pending(), personal.remaining(),
                            annualEligibleFrom(u, settings),
                            annual.entitlement(), annual.taken(), annual.pending(), annual.remaining(),
                            t.taken(LeaveType.SICK));
                })
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] exportReport(Integer year, String format, UserPrincipal actor) {
        List<LeaveReportRow> rows = getReport(year, actor);
        List<String> headers = List.of("Name", "Employment type", "Start date",
                "Personal entitlement", "Personal taken", "Personal pending", "Personal remaining",
                "Annual from", "Annual entitlement", "Annual taken", "Annual pending", "Annual remaining", "Sick days");
        List<List<String>> data = rows.stream().map(r -> List.of(
                r.name(), r.employmentType() != null ? r.employmentType().name() : "", str(r.startDate()),
                days(r.personalEntitlement()), days(r.personalTaken()), days(r.personalPending()), days(r.personalRemaining()),
                str(r.annualEligibleFrom()),
                days(r.annualEntitlement()), days(r.annualTaken()), days(r.annualPending()), days(r.annualRemaining()),
                days(r.sickTaken()))).toList();

        if ("csv".equalsIgnoreCase(format)) {
            StringBuilder sb = new StringBuilder("﻿");
            sb.append(String.join(",", headers)).append("\r\n");
            for (List<String> row : data) {
                sb.append(row.stream().map(LeaveServiceImpl::csv).collect(Collectors.joining(","))).append("\r\n");
            }
            return sb.toString().getBytes(StandardCharsets.UTF_8);
        }
        try {
            return ExcelHelper.createXlsx("Leave " + (year != null ? year : leaveClock.today().getYear()), headers, data);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String csv(String value) {
        String v = ExcelHelper.sanitizeFormula(value == null ? "" : value);
        return v.contains(",") || v.contains("\"") || v.contains("\n") ? "\"" + v.replace("\"", "\"\"") + "\"" : v;
    }

    // ------------------------------------------------------------------ settings and holidays

    @Override
    @Transactional(readOnly = true)
    public LeaveSettingsDto getSettings() {
        Map<String, Integer> s = settings();
        Optional<User> first = approver(ApprovalStep.FIRST);
        Optional<User> fin = approver(ApprovalStep.FINAL);
        return new LeaveSettingsDto(s.get(LeaveSetting.PERSONAL_DAYS), s.get(LeaveSetting.ANNUAL_DAYS),
                s.get(LeaveSetting.ANNUAL_WAIT_MONTHS_AFTER_PROBATION), s.get(LeaveSetting.NOTICE_WORKING_DAYS),
                s.get(LeaveSetting.SICK_BACKDATE_DAYS),
                first.map(User::getId).orElse(null), first.map(User::getName).orElse(null),
                fin.map(User::getId).orElse(null), fin.map(User::getName).orElse(null));
    }

    @Override
    @Transactional
    public LeaveSettingsDto updateSettings(LeaveSettingsDto in, UserPrincipal actor) {
        requireSuperAdmin(actor, "Only Super Admins can change leave settings.");
        Map<String, Integer> values = new LinkedHashMap<>();
        values.put(LeaveSetting.PERSONAL_DAYS, in.personalDays());
        values.put(LeaveSetting.ANNUAL_DAYS, in.annualDays());
        values.put(LeaveSetting.ANNUAL_WAIT_MONTHS_AFTER_PROBATION, in.annualWaitMonthsAfterProbation());
        values.put(LeaveSetting.NOTICE_WORKING_DAYS, in.noticeWorkingDays());
        values.put(LeaveSetting.SICK_BACKDATE_DAYS, in.sickBackdateDays());
        Map<String, String> fields = Map.of(
                LeaveSetting.PERSONAL_DAYS, "personalDays",
                LeaveSetting.ANNUAL_DAYS, "annualDays",
                LeaveSetting.ANNUAL_WAIT_MONTHS_AFTER_PROBATION, "annualWaitMonthsAfterProbation",
                LeaveSetting.NOTICE_WORKING_DAYS, "noticeWorkingDays",
                LeaveSetting.SICK_BACKDATE_DAYS, "sickBackdateDays");

        List<Map<String, String>> errors = new ArrayList<>();
        values.forEach((key, value) -> {
            if (value == null || value < 0 || value > MAX_SETTING) {
                errors.add(error(fields.get(key), "Enter a whole number from 0 to " + MAX_SETTING + "."));
            }
        });
        // Section 9: two different, active people. An empty choice means "use the default email".
        User firstApprover = in.firstApproverId() != null ? activeUser(in.firstApproverId(), "firstApproverId", errors) : null;
        User finalApprover = in.finalApproverId() != null ? activeUser(in.finalApproverId(), "finalApproverId", errors) : null;
        UUID effectiveFirst = firstApprover != null ? firstApprover.getId()
                : userRepository.findByEmailIgnoreCase(defaultFirstApproverEmail).map(User::getId).orElse(null);
        UUID effectiveFinal = finalApprover != null ? finalApprover.getId()
                : userRepository.findByEmailIgnoreCase(defaultFinalApproverEmail).map(User::getId).orElse(null);
        if (effectiveFirst != null && effectiveFirst.equals(effectiveFinal)) {
            errors.add(error("finalApproverId", "The first and final approver must be different people."));
        }
        if (!errors.isEmpty()) {
            throw new FieldValidationException(errors);
        }
        saveApprover(ApprovalStep.FIRST, firstApprover);
        saveApprover(ApprovalStep.FINAL, finalApprover);
        values.forEach((key, value) -> {
            LeaveSetting setting = leaveSettingRepository.findById(key)
                    .orElseGet(() -> LeaveSetting.builder().settingKey(key).build());
            setting.setSettingValue(value);
            leaveSettingRepository.save(setting);
        });
        return getSettings();
    }

    private User activeUser(UUID id, String field, List<Map<String, String>> errors) {
        User user = userRepository.findById(id).filter(u -> u.getStatus() == UserStatus.ACTIVE).orElse(null);
        if (user == null) {
            errors.add(error(field, "Choose an active user."));
        }
        return user;
    }

    private void saveApprover(ApprovalStep step, User user) {
        if (user == null) {
            leaveApproverRepository.deleteById(step);
        } else {
            LeaveApprover row = leaveApproverRepository.findById(step).orElseGet(() -> LeaveApprover.builder().step(step).build());
            row.setUser(user);
            leaveApproverRepository.save(row);
        }
    }

    private Map<String, Integer> settings() {
        Map<String, Integer> s = new HashMap<>(DEFAULT_SETTINGS);
        leaveSettingRepository.findAll().forEach(row -> s.put(row.getSettingKey(), row.getSettingValue()));
        return s;
    }

    @Override
    @Transactional(readOnly = true)
    public List<PublicHolidayResponse> getHolidays(Integer year) {
        int y = year != null ? year : leaveClock.today().getYear();
        return publicHolidayRepository.findByHolidayDateBetweenOrderByHolidayDateAsc(LocalDate.of(y, 1, 1), LocalDate.of(y, 12, 31))
                .stream().map(LeaveServiceImpl::toHolidayResponse).toList();
    }

    @Override
    @Transactional
    public PublicHolidayResponse createHoliday(PublicHolidayRequest request, UserPrincipal actor) {
        requireSuperAdmin(actor, "Only Super Admins can change public holidays.");
        validateHoliday(request);
        if (publicHolidayRepository.existsByHolidayDate(request.date())) {
            throw new FieldValidationException("date", DAY.format(request.date()) + " is already a public holiday.");
        }
        PublicHoliday saved = publicHolidayRepository.save(PublicHoliday.builder()
                .holidayDate(request.date()).name(request.name().trim()).build());
        return toHolidayResponse(saved);
    }

    @Override
    @Transactional
    public PublicHolidayResponse updateHoliday(UUID id, PublicHolidayRequest request, UserPrincipal actor) {
        requireSuperAdmin(actor, "Only Super Admins can change public holidays.");
        validateHoliday(request);
        PublicHoliday holiday = publicHolidayRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Public holiday not found with id: " + id));
        if (publicHolidayRepository.existsByHolidayDateAndIdNot(request.date(), id)) {
            throw new FieldValidationException("date", DAY.format(request.date()) + " is already a public holiday.");
        }
        holiday.setHolidayDate(request.date());
        holiday.setName(request.name().trim());
        return toHolidayResponse(holiday);
    }

    @Override
    @Transactional
    public void deleteHoliday(UUID id, UserPrincipal actor) {
        requireSuperAdmin(actor, "Only Super Admins can change public holidays.");
        PublicHoliday holiday = publicHolidayRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Public holiday not found with id: " + id));
        publicHolidayRepository.delete(holiday);
    }

    private static void validateHoliday(PublicHolidayRequest request) {
        List<Map<String, String>> errors = new ArrayList<>();
        if (request == null || request.date() == null) errors.add(error("date", "Choose the date."));
        if (request == null || trimToNull(request.name()) == null) errors.add(error("name", "Enter the holiday's name."));
        else if (request.name().trim().length() > 120) errors.add(error("name", "Keep the name under 120 characters."));
        if (!errors.isEmpty()) {
            throw new FieldValidationException(errors);
        }
    }

    // ------------------------------------------------------------------ helpers

    private LeaveRequestResponse toResponse(LeaveRequest r, UserPrincipal actor) {
        User first = r.getFirstApprover();
        User approver = r.getApprover();
        String waitingFor = switch (r.getStatus()) {
            case PENDING -> approver(ApprovalStep.FIRST).map(User::getName).orElse(null);
            case PENDING_FINAL -> approver(ApprovalStep.FINAL).map(User::getName).orElse(null);
            default -> null;
        };
        return new LeaveRequestResponse(r.getId(), r.getUser().getId(), r.getUser().getName(), r.getLeaveType(),
                r.getStartDate(), r.getEndDate(), r.getPartOfDay(), r.getWorkingDays(), r.getReason(), r.getStatus(),
                first != null ? first.getId() : null, first != null ? first.getName() : null,
                r.getFirstDecidedAt(), r.getFirstDecisionNote(),
                approver != null ? approver.getId() : null, approver != null ? approver.getName() : null,
                r.getDecidedAt(), r.getDecisionNote(), r.getAttachmentFileId(), r.getCreatedAt(),
                waitingFor, canCancel(actor, r), canDecide(actor, r));
    }

    private static PublicHolidayResponse toHolidayResponse(PublicHoliday h) {
        return new PublicHolidayResponse(h.getId(), h.getHolidayDate(), h.getName());
    }

    private User currentUser(UserPrincipal actor) {
        return findUser(actor.getId());
    }

    private User findUser(UUID id) {
        return userRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));
    }

    private LeaveRequest findRequest(UUID id) {
        return leaveRequestRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Leave request not found with id: " + id));
    }

    private static void requireSuperAdmin(UserPrincipal actor, String message) {
        if (actor == null || actor.getRole() != Role.SUPER_ADMIN) {
            throw new AccessDeniedException(message);
        }
    }

    private static LeaveStatus parseStatus(String status) {
        if (status == null || status.isBlank() || "ALL".equalsIgnoreCase(status)) {
            return null;
        }
        try {
            return LeaveStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Unknown status: " + status);
        }
    }

    private static PartOfDay partOfDay(LeaveApplyRequest request) {
        return request.partOfDay() != null ? request.partOfDay() : PartOfDay.FULL;
    }

    private static Map<String, String> error(String field, String message) {
        return Map.of("field", field, "message", message);
    }

    private static String trimToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static String label(LeaveType type) {
        return switch (type) {
            case PERSONAL -> "Personal Leave";
            case ANNUAL -> "Annual Leave";
            case SICK -> "Sick Leave";
        };
    }

    /** 2 for 2.0, 1.5 for 1.5. */
    private static String days(BigDecimal value) {
        return value == null ? "" : value.stripTrailingZeros().toPlainString();
    }

    private static String str(LocalDate date) {
        return date == null ? "" : date.toString();
    }
}
