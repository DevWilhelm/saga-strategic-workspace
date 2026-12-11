package com.rin.sagasia.service.impl;

import com.rin.sagasia.dto.work.*;
import com.rin.sagasia.entity.*;
import com.rin.sagasia.enums.*;
import com.rin.sagasia.exception.FieldValidationException;
import com.rin.sagasia.exception.ResourceNotFoundException;
import com.rin.sagasia.repository.*;
import com.rin.sagasia.security.UserPrincipal;
import com.rin.sagasia.service.DailyUpdateService;
import com.rin.sagasia.util.XlsxWorkbook;
import jakarta.persistence.criteria.Join;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DailyUpdateServiceImpl implements DailyUpdateService {

    static final int LINE_MAX = 1000;
    static final int LINES_MAX = 40;
    static final int BLOCKERS_MAX = 2000;
    static final int PLAN_AHEAD_DAYS = 14;
    static final int GRID_DAYS_MAX = 62;
    private static final LocalDate EARLIEST = LocalDate.of(2020, 1, 1);
    private static final DateTimeFormatter DAY_LABEL = DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.ENGLISH);

    private final DailyUpdateRepository updateRepository;
    private final DailyUpdateItemRepository itemRepository;
    private final WorkProjectRepository projectRepository;
    private final WorkTaskRepository taskRepository;
    private final WorkCallMemberRepository callMemberRepository;
    private final UserRepository userRepository;
    private final WorkPlanSupport support;

    // ------------------------------------------------------------------ My Day (W3–W6)

    @Override
    @Transactional(readOnly = true)
    public MyDayResponse myDay(LocalDate date, UserPrincipal actor) {
        LocalDate day = date != null ? date : support.today();
        String holiday = support.holidays(day, day).get(day);
        LeaveNote leave = support.leave(List.of(actor.getId()), day, day).getOrDefault(actor.getId(), Map.of()).get(day);
        DailyUpdate update = updateRepository.findByUserIdAndWorkDate(actor.getId(), day).orElse(null);
        DailyUpdate previous = updateRepository.findFirstByUserIdAndWorkDateLessThanOrderByWorkDateDesc(actor.getId(), day).orElse(null);
        return new MyDayResponse(day, WorkPlanSupport.isWeekday(day) && holiday == null, holiday, leave,
                WorkPlanSupport.update(update), WorkPlanSupport.update(previous));
    }

    @Override
    @Transactional
    public MyDayResponse saveMine(LocalDate date, DailyUpdateRequest r, UserPrincipal actor) {
        LocalDate today = support.today();
        if (date == null) throw new FieldValidationException("date", "Choose a date.");
        if (date.isAfter(today.plusDays(PLAN_AHEAD_DAYS))) {
            throw new FieldValidationException("date", "You can plan up to " + PLAN_AHEAD_DAYS + " days ahead.");
        }
        if (date.isBefore(EARLIEST)) throw new FieldValidationException("date", "Choose a date from 2020 on.");
        DailyUpdateRequest req = r != null ? r : new DailyUpdateRequest(List.of(), List.of(), null);

        DailyUpdate existing = updateRepository.findByUserIdAndWorkDate(actor.getId(), date).orElse(null);
        Set<UUID> earlierProjects = new HashSet<>();
        Set<UUID> earlierDoneTasks = new HashSet<>();
        if (existing != null) {
            for (DailyUpdateItem i : existing.getItems()) {
                if (i.getProject() != null) earlierProjects.add(i.getProject().getId());
                if (i.getKind() == UpdateItemKind.DONE && i.getTask() != null) earlierDoneTasks.add(i.getTask().getId());
            }
        }

        List<WorkProject> projects = projectRepository.findAll();
        Map<UUID, WorkProject> projectsById = projects.stream().collect(Collectors.toMap(WorkProject::getId, Function.identity()));
        Map<String, WorkProject> openKeys = WorkPlanSupport.openProjectKeys(projects);
        List<Map<String, String>> errors = new ArrayList<>();
        List<DailyUpdateItem> items = new ArrayList<>();
        lines(req.done(), UpdateItemKind.DONE, "done", projectsById, openKeys, earlierProjects, items, errors);
        lines(req.next(), UpdateItemKind.NEXT, "next", projectsById, openKeys, earlierProjects, items, errors);
        String blockers = req.blockers() == null || req.blockers().isBlank() ? null : req.blockers().trim();
        if (blockers != null && blockers.length() > BLOCKERS_MAX) {
            errors.add(error("blockers", "Keep blockers under " + BLOCKERS_MAX + " characters."));
        }
        if (!errors.isEmpty()) throw new FieldValidationException(errors);

        if (items.isEmpty() && blockers == null) {
            if (existing != null) {
                updateRepository.delete(existing);   // an emptied update is removed
                updateRepository.flush();
            }
            return myDay(date, actor);
        }

        DailyUpdate update = existing;
        if (update == null) {
            update = DailyUpdate.builder()
                    .user(userRepository.findById(actor.getId()).orElseThrow(() -> new ResourceNotFoundException("User not found.")))
                    .workDate(date)
                    .build();
        } else if (today.isAfter(date)) {
            update.setEdited(true);   // W10: changed after its day
        }
        update.setBlockers(blockers);
        update.getItems().clear();
        for (DailyUpdateItem i : items) {
            i.setUpdate(update);
            update.getItems().add(i);
        }
        updateRepository.saveAndFlush(update);

        // W6: a task line newly ticked as done moves the task on, if this person may change it.
        for (DailyUpdateItem i : items) {
            WorkTask t = i.getTask();
            if (i.getKind() != UpdateItemKind.DONE || t == null || earlierDoneTasks.contains(t.getId())) continue;
            if (t.getStatus() == WorkTaskStatus.DONE || t.getStatus() == WorkTaskStatus.IN_REVIEW) continue;
            if (!WorkTaskServiceImpl.canEdit(t, actor)) continue;
            boolean needsReview = t.getReviewer() != null && !t.getReviewer().getId().equals(actor.getId());
            WorkTaskServiceImpl.changeStatus(t, needsReview ? WorkTaskStatus.IN_REVIEW : WorkTaskStatus.DONE);
            taskRepository.save(t);
        }
        return myDay(date, actor);
    }

    private void lines(List<UpdateLineInput> input, UpdateItemKind kind, String field, Map<UUID, WorkProject> projectsById,
                       Map<String, WorkProject> openKeys, Set<UUID> earlierProjects, List<DailyUpdateItem> out,
                       List<Map<String, String>> errors) {
        if (input == null) return;
        int position = 0;
        for (UpdateLineInput in : input) {
            if (in == null || in.text() == null || in.text().isBlank()) continue;
            String text = in.text().trim();
            WorkProject project = null;
            if (in.projectId() != null) {
                project = projectsById.get(in.projectId());
                if (project == null) {
                    errors.add(error(field, "A project on this list doesn't exist any more."));
                    continue;
                }
                if (project.getStatus() == WorkProjectStatus.CLOSED && !earlierProjects.contains(project.getId())) {
                    errors.add(error(field, project.getName() + " is closed. Choose another project."));
                    continue;
                }
            } else {
                WorkPlanSupport.Recognised found = WorkPlanSupport.recognise(text, openKeys);
                if (found != null) {
                    project = found.project();
                    text = found.text();
                }
            }
            if (text.length() > LINE_MAX) {
                errors.add(error(field, "Keep each line under " + LINE_MAX + " characters."));
                continue;
            }
            WorkTask task = null;
            if (in.taskId() != null) {
                task = taskRepository.findById(in.taskId()).orElse(null);
                if (task == null) {
                    errors.add(error(field, "A task on this list doesn't exist any more."));
                    continue;
                }
                if (project == null) project = task.getProject();
            }
            if (position >= LINES_MAX) {
                errors.add(error(field, "Use at most " + LINES_MAX + " lines."));
                return;
            }
            out.add(DailyUpdateItem.builder().kind(kind).text(text).project(project).task(task).position(position++).build());
        }
    }

    // ------------------------------------------------------------------ Daily Call (W11)

    @Override
    @Transactional(readOnly = true)
    public DailyCallResponse day(LocalDate date, UserPrincipal actor) {
        LocalDate day = date != null ? date : support.today();
        List<WorkPlanSupport.Member> members = support.callMembers().stream().filter(WorkPlanSupport.Member::included).toList();
        Map<UUID, DailyUpdate> updates = new HashMap<>();
        updateRepository.findBetweenWithItems(day, day).forEach(u -> updates.put(u.getUser().getId(), u));
        Map<UUID, Map<LocalDate, LeaveNote>> leave = support.leave(members.stream().map(m -> m.user().getId()).toList(), day, day);
        List<CallPerson> people = new ArrayList<>();
        for (WorkPlanSupport.Member m : members) {
            UUID id = m.user().getId();
            DailyUpdate u = updates.get(id);
            LeaveNote l = leave.getOrDefault(id, Map.of()).get(day);
            String status = u != null ? "UPDATED" : l != null ? "ON_LEAVE" : "NOT_UPDATED";
            people.add(new CallPerson(WorkPlanSupport.person(m.user()), status, l, WorkPlanSupport.update(u)));
        }
        String holiday = support.holidays(day, day).get(day);
        return new DailyCallResponse(day, WorkPlanSupport.isWeekday(day) && holiday == null, holiday, people,
                support.workingDayFrom(day, -1), support.workingDayFrom(day, 1));
    }

    // ------------------------------------------------------------------ week grid and export (W11, W18)

    @Override
    @Transactional(readOnly = true)
    public GridResponse grid(LocalDate from, LocalDate to, UserPrincipal actor) {
        if (from == null || to == null) throw new FieldValidationException("from", "Choose a start and end date.");
        if (to.isBefore(from)) throw new FieldValidationException("to", "The end date is before the start date.");
        if (from.plusDays(GRID_DAYS_MAX - 1).isBefore(to)) {
            throw new FieldValidationException("to", "Choose at most " + GRID_DAYS_MAX + " days.");
        }
        Map<LocalDate, String> holidays = support.holidays(from, to);
        List<GridDay> days = new ArrayList<>();
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            if (WorkPlanSupport.isWeekday(d)) days.add(new GridDay(d, holidays.get(d)));
        }
        List<DailyUpdate> updates = updateRepository.findBetweenWithItems(from, to);
        Map<UUID, Map<LocalDate, DailyUpdate>> byPerson = new HashMap<>();
        Map<UUID, User> authors = new HashMap<>();
        for (DailyUpdate u : updates) {
            byPerson.computeIfAbsent(u.getUser().getId(), k -> new HashMap<>()).put(u.getWorkDate(), u);
            authors.put(u.getUser().getId(), u.getUser());
        }
        // The call's people in call order, then anyone else who wrote an update in the range (e.g. imported history).
        List<User> people = new ArrayList<>();
        Set<UUID> seen = new HashSet<>();
        for (WorkPlanSupport.Member m : support.callMembers()) {
            if (m.included() && seen.add(m.user().getId())) people.add(m.user());
        }
        authors.values().stream().filter(u -> !seen.contains(u.getId()))
                .sorted(Comparator.comparing(u -> WorkPlanSupport.displayName(u).toLowerCase(Locale.ROOT)))
                .forEach(people::add);
        Map<UUID, Map<LocalDate, LeaveNote>> leave = support.leave(people.stream().map(User::getId).toList(), from, to);
        List<GridRow> rows = new ArrayList<>();
        for (User p : people) {
            List<GridCell> cells = new ArrayList<>();
            for (GridDay gd : days) {
                DailyUpdate u = byPerson.getOrDefault(p.getId(), Map.of()).get(gd.date());
                LeaveNote l = leave.getOrDefault(p.getId(), Map.of()).get(gd.date());
                if (u == null && l == null) continue;
                DailyUpdateResponse r = WorkPlanSupport.update(u);
                cells.add(new GridCell(gd.date(), r == null ? List.of() : r.done(), r == null ? List.of() : r.next(),
                        r == null ? null : r.blockers(), l));
            }
            rows.add(new GridRow(WorkPlanSupport.person(p), cells));
        }
        return new GridResponse(from, to, days, rows);
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] exportGrid(LocalDate from, LocalDate to, UserPrincipal actor) {
        GridResponse g = grid(from, to, actor);
        List<List<String>> rows = new ArrayList<>();
        List<String> merges = new ArrayList<>();
        List<String> top = new ArrayList<>(List.of("Team Members"));
        List<String> second = new ArrayList<>(List.of(""));
        merges.add("A1:A2");
        List<Integer> widths = new ArrayList<>(List.of(22));
        int col = 1;
        for (GridDay d : g.days()) {
            top.add(DAY_LABEL.format(d.date()) + (d.holidayName() != null ? " (" + d.holidayName() + ")" : ""));
            top.add("");
            second.add("Completed Tasks");
            second.add("Current and Upcoming Tasks");
            merges.add(com.rin.sagasia.util.ExcelHelper.getColumnLetter(col) + "1:"
                    + com.rin.sagasia.util.ExcelHelper.getColumnLetter(col + 1) + "1");
            widths.add(40);
            widths.add(40);
            col += 2;
        }
        rows.add(top);
        rows.add(second);
        for (GridRow r : g.rows()) {
            Map<LocalDate, GridCell> cells = r.cells().stream().collect(Collectors.toMap(GridCell::date, Function.identity()));
            List<String> row = new ArrayList<>(List.of(r.person().name()));
            for (GridDay d : g.days()) {
                GridCell c = cells.get(d.date());
                if (c == null) {
                    row.add("");
                    row.add("");
                    continue;
                }
                List<String> done = c.done().stream().map(DailyUpdateServiceImpl::exportLine).collect(Collectors.toCollection(ArrayList::new));
                List<String> next = c.next().stream().map(DailyUpdateServiceImpl::exportLine).collect(Collectors.toCollection(ArrayList::new));
                if (c.leave() != null) done.add(0, leaveLabel(c.leave()));
                if (c.blockers() != null) next.add("Blockers: " + c.blockers());
                row.add(String.join("\n", done));
                row.add(String.join("\n", next));
            }
            rows.add(row);
        }
        try {
            return XlsxWorkbook.write("Work Plan " + from + " to " + to, rows, 2, merges, widths);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String exportLine(UpdateLine l) {
        return "• " + (l.project() != null ? l.project().code() + ": " : "") + l.text();
    }

    static String leaveLabel(LeaveNote l) {
        String type = switch (l.type()) {
            case PERSONAL -> "Personal Leave";
            case ANNUAL -> "Annual Leave";
            case SICK -> "Sick Leave";
        };
        String part = switch (l.part()) {
            case MORNING -> " (morning)";
            case AFTERNOON -> " (afternoon)";
            case FULL -> "";
        };
        return "On leave: " + type + part;
    }

    // ------------------------------------------------------------------ search (W15) and delete (W10)

    @Override
    @Transactional(readOnly = true)
    public Page<UpdateLineResult> search(String q, UUID userId, UUID projectId, LocalDate from, LocalDate to,
                                         int page, int size, UserPrincipal actor) {
        List<Specification<DailyUpdateItem>> specs = new ArrayList<>();
        if (StringUtils.hasText(q)) {
            String like = "%" + q.trim().toLowerCase(Locale.ROOT) + "%";
            specs.add((root, query, cb) -> {
                Join<DailyUpdateItem, DailyUpdate> u = root.join("update");
                Join<DailyUpdate, User> person = u.join("user");
                return cb.or(cb.like(cb.lower(root.get("text")), like), cb.like(cb.lower(person.get("name")), like));
            });
        }
        if (userId != null) specs.add((root, query, cb) -> cb.equal(root.get("update").get("user").get("id"), userId));
        if (projectId != null) specs.add((root, query, cb) -> cb.equal(root.get("project").get("id"), projectId));
        if (from != null) specs.add((root, query, cb) -> cb.greaterThanOrEqualTo(root.get("update").get("workDate"), from));
        if (to != null) specs.add((root, query, cb) -> cb.lessThanOrEqualTo(root.get("update").get("workDate"), to));
        Specification<DailyUpdateItem> spec = specs.stream().reduce(Specification::and).orElse((root, query, cb) -> cb.conjunction());
        Sort sort = Sort.by(Sort.Order.desc("update.workDate"), Sort.Order.asc("kind"), Sort.Order.asc("position"));
        return itemRepository.findAll(spec, PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), sort))
                .map(WorkPlanSupport::lineResult);
    }

    @Override
    @Transactional
    public void delete(UUID id, UserPrincipal actor) {
        if (!WorkPlanSupport.isSuperAdmin(actor)) throw new AccessDeniedException("Only Super Admins can delete an update.");
        DailyUpdate u = updateRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Update not found."));
        updateRepository.delete(u);
    }

    // ------------------------------------------------------------------ call order (W12)

    @Override
    @Transactional(readOnly = true)
    public List<PersonRef> people() {
        return userRepository.findByStatusOrderByNameAsc(UserStatus.ACTIVE).stream().map(WorkPlanSupport::person)
                .sorted(Comparator.comparing(p -> p.name().toLowerCase(Locale.ROOT))).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<CallMemberResponse> callMembers(UserPrincipal actor) {
        requireSuper(actor);
        return support.callMembers().stream()
                .map(m -> new CallMemberResponse(m.user().getId(), WorkPlanSupport.displayName(m.user()), m.included(), m.user().hasCrmAccess()))
                .toList();
    }

    @Override
    @Transactional
    public List<CallMemberResponse> saveCallMembers(List<CallMemberInput> members, UserPrincipal actor) {
        requireSuper(actor);
        if (members == null) throw new FieldValidationException("members", "Send the list of people.");
        Set<UUID> active = userRepository.findByStatusOrderByNameAsc(UserStatus.ACTIVE).stream().map(User::getId).collect(Collectors.toSet());
        Set<UUID> seen = new HashSet<>();
        List<WorkCallMember> rows = new ArrayList<>();
        for (CallMemberInput m : members) {
            if (m == null || m.userId() == null || !active.contains(m.userId())) {
                throw new FieldValidationException("members", "The list has someone who isn't an active user.");
            }
            if (!seen.add(m.userId())) throw new FieldValidationException("members", "Someone is on the list twice.");
            rows.add(WorkCallMember.builder().userId(m.userId()).position(rows.size()).included(m.included()).build());
        }
        callMemberRepository.deleteAllInBatch();
        callMemberRepository.saveAll(rows);
        callMemberRepository.flush();
        return callMembers(actor);
    }

    private static void requireSuper(UserPrincipal actor) {
        if (!WorkPlanSupport.isSuperAdmin(actor)) throw new AccessDeniedException("Only Super Admins can change the daily call.");
    }

    private static Map<String, String> error(String field, String message) {
        return Map.of("field", field, "message", message);
    }
}
