package com.rin.sagasia.service.impl;

import com.rin.sagasia.config.LeaveClock;
import com.rin.sagasia.dto.work.*;
import com.rin.sagasia.entity.*;
import com.rin.sagasia.enums.*;
import com.rin.sagasia.repository.*;
import com.rin.sagasia.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.*;

/** Shared rules and mapping for the Work Plan module (SPEC.md, section 12). */
@Component
@RequiredArgsConstructor
class WorkPlanSupport {

    static final Set<LeaveStatus> ON_LEAVE = EnumSet.of(LeaveStatus.APPROVED, LeaveStatus.RECORDED);

    private final LeaveClock clock;
    private final PublicHolidayRepository holidayRepository;
    private final LeaveRequestRepository leaveRequestRepository;
    private final UserRepository userRepository;
    private final WorkCallMemberRepository callMemberRepository;

    LocalDate today() {
        return clock.today();
    }

    static boolean isAdmin(UserPrincipal actor) {
        return actor.getRole() == Role.ADMIN || actor.getRole() == Role.SUPER_ADMIN;
    }

    static boolean isSuperAdmin(UserPrincipal actor) {
        return actor.getRole() == Role.SUPER_ADMIN;
    }

    // ------------------------------------------------------------------ days and leave (W8)

    Map<LocalDate, String> holidays(LocalDate from, LocalDate to) {
        Map<LocalDate, String> out = new HashMap<>();
        holidayRepository.findByHolidayDateBetweenOrderByHolidayDateAsc(from, to).forEach(h -> out.put(h.getHolidayDate(), h.getName()));
        return out;
    }

    static boolean isWeekday(LocalDate d) {
        return d.getDayOfWeek() != DayOfWeek.SATURDAY && d.getDayOfWeek() != DayOfWeek.SUNDAY;
    }

    /** The nearest working day before or after the date (step -1 or 1), within 60 days. */
    LocalDate workingDayFrom(LocalDate date, int step) {
        LocalDate from = step < 0 ? date.minusDays(60) : date;
        LocalDate to = step < 0 ? date : date.plusDays(60);
        Map<LocalDate, String> off = holidays(from, to);
        LocalDate d = date.plusDays(step);
        for (int i = 0; i < 60; i++, d = d.plusDays(step)) {
            if (isWeekday(d) && !off.containsKey(d)) return d;
        }
        return null;
    }

    /** Approved or recorded leave per person and working day. userIds null = everyone. */
    Map<UUID, Map<LocalDate, LeaveNote>> leave(Collection<UUID> userIds, LocalDate from, LocalDate to) {
        boolean all = userIds == null;
        Collection<UUID> ids = all || userIds.isEmpty() ? List.of(UUID.randomUUID()) : userIds;
        Map<UUID, Map<LocalDate, LeaveNote>> out = new HashMap<>();
        if (!all && userIds.isEmpty()) return out;
        for (LeaveRequest r : leaveRequestRepository.findForUsersBetween(all, ids, from, to)) {
            if (!ON_LEAVE.contains(r.getStatus())) continue;
            LocalDate start = r.getStartDate().isBefore(from) ? from : r.getStartDate();
            LocalDate end = r.getEndDate().isAfter(to) ? to : r.getEndDate();
            for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) {
                if (isWeekday(d)) {
                    out.computeIfAbsent(r.getUser().getId(), k -> new HashMap<>())
                            .put(d, new LeaveNote(r.getLeaveType(), r.getPartOfDay()));
                }
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ daily call members (W12)

    record Member(User user, boolean included) {
    }

    /** Active users in call order: saved order first, then anyone new at the end (by name), included by default. */
    List<Member> callMembers() {
        Map<UUID, WorkCallMember> saved = new HashMap<>();
        callMemberRepository.findAll().forEach(m -> saved.put(m.getUserId(), m));
        List<User> active = userRepository.findByStatusOrderByNameAsc(UserStatus.ACTIVE);
        List<Member> known = new ArrayList<>();
        List<Member> fresh = new ArrayList<>();
        for (User u : active) {
            WorkCallMember m = saved.get(u.getId());
            if (m == null) fresh.add(new Member(u, true));
            else known.add(new Member(u, m.isIncluded()));
        }
        known.sort(Comparator.comparingInt(m -> saved.get(m.user().getId()).getPosition()));
        known.addAll(fresh);
        return known;
    }

    // ------------------------------------------------------------------ mapping

    static PersonRef person(User u) {
        return u == null ? null : new PersonRef(u.getId(), displayName(u));
    }

    static String displayName(User u) {
        return u.getDisplayName() != null && !u.getDisplayName().isBlank() ? u.getDisplayName() : u.getName();
    }

    static ProjectRef project(WorkProject p) {
        return p == null ? null : new ProjectRef(p.getId(), p.getName(), p.getCode(), p.getStatus());
    }

    static UpdateLine line(DailyUpdateItem i) {
        WorkTask t = i.getTask();
        return new UpdateLine(i.getId(), i.getText(), project(i.getProject()),
                t == null ? null : t.getId(), t == null ? null : t.getTitle(), t == null ? null : t.getStatus());
    }

    static DailyUpdateResponse update(DailyUpdate u) {
        if (u == null) return null;
        List<UpdateLine> done = new ArrayList<>();
        List<UpdateLine> next = new ArrayList<>();
        u.getItems().stream()
                .sorted(Comparator.comparing(DailyUpdateItem::getKind).thenComparingInt(DailyUpdateItem::getPosition))
                .forEach(i -> (i.getKind() == UpdateItemKind.DONE ? done : next).add(line(i)));
        return new DailyUpdateResponse(u.getId(), u.getWorkDate(), done, next, u.getBlockers(), u.isEdited(), u.isImported(),
                u.getUpdatedAt());
    }

    static UpdateLineResult lineResult(DailyUpdateItem i) {
        DailyUpdate u = i.getUpdate();
        WorkTask t = i.getTask();
        return new UpdateLineResult(i.getId(), u.getWorkDate(), person(u.getUser()), i.getKind(), i.getText(),
                project(i.getProject()), t == null ? null : t.getId(), t == null ? null : t.getTitle());
    }

    // ------------------------------------------------------------------ "AB: …" at the start of a line (W4)

    record Recognised(WorkProject project, String text) {
    }

    /**
     * If the line starts with an open project's code or name followed by ":" (e.g. "AB: deck review"), returns that
     * project and the line without the prefix; otherwise null.
     */
    static Recognised recognise(String text, Map<String, WorkProject> openByKey) {
        int colon = text.indexOf(':');
        if (colon <= 0 || colon > 60) return null;
        String key = text.substring(0, colon).replaceFirst("^[\\s\\-•*]+", "").trim().toLowerCase(Locale.ROOT);
        WorkProject p = openByKey.get(key);
        if (p == null) return null;
        String rest = text.substring(colon + 1).trim();
        return rest.isEmpty() ? null : new Recognised(p, rest);
    }

    /** Lower-case code and name → project, for projects that aren't closed. */
    static Map<String, WorkProject> openProjectKeys(List<WorkProject> projects) {
        Map<String, WorkProject> out = new HashMap<>();
        for (WorkProject p : projects) {
            if (p.getStatus() == WorkProjectStatus.CLOSED) continue;
            out.putIfAbsent(p.getCode().toLowerCase(Locale.ROOT), p);
            out.putIfAbsent(p.getName().toLowerCase(Locale.ROOT), p);
        }
        return out;
    }
}
