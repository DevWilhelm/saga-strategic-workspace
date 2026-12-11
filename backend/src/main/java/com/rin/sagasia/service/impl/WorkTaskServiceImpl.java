package com.rin.sagasia.service.impl;

import com.rin.sagasia.dto.work.*;
import com.rin.sagasia.entity.User;
import com.rin.sagasia.entity.WorkProject;
import com.rin.sagasia.entity.WorkTask;
import com.rin.sagasia.enums.UserStatus;
import com.rin.sagasia.enums.WorkProjectStatus;
import com.rin.sagasia.enums.WorkTaskStatus;
import com.rin.sagasia.exception.FieldValidationException;
import com.rin.sagasia.exception.ResourceNotFoundException;
import com.rin.sagasia.repository.*;
import com.rin.sagasia.security.UserPrincipal;
import com.rin.sagasia.service.WorkTaskService;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

@Service
@RequiredArgsConstructor
public class WorkTaskServiceImpl implements WorkTaskService {

    private static final int PAGE_SIZE_MAX = 500;   // the board loads one filter's tasks at once

    private final WorkTaskRepository taskRepository;
    private final WorkProjectRepository projectRepository;
    private final UserRepository userRepository;
    private final DailyUpdateItemRepository itemRepository;
    private final WorkPlanSupport support;

    // ------------------------------------------------------------------ search (W15)

    @Override
    @Transactional(readOnly = true)
    public Page<WorkTaskResponse> search(String q, boolean mine, UUID assigneeId, UUID reviewerId, UUID projectId,
                                         List<WorkTaskStatus> statuses, String due, Boolean urgent,
                                         int page, int size, String sort, UserPrincipal actor) {
        LocalDate today = support.today();
        List<Specification<WorkTask>> specs = new ArrayList<>();
        if (StringUtils.hasText(q)) {
            String like = "%" + q.trim().toLowerCase(Locale.ROOT) + "%";
            specs.add((root, query, cb) -> cb.or(cb.like(cb.lower(root.get("title")), like),
                    cb.like(cb.lower(cb.coalesce(root.get("notes"), "")), like)));
        }
        UUID assignee = mine ? actor.getId() : assigneeId;
        if (assignee != null) specs.add((root, query, cb) -> cb.equal(root.get("assignee").get("id"), assignee));
        if (reviewerId != null) specs.add((root, query, cb) -> cb.equal(root.get("reviewer").get("id"), reviewerId));
        if (projectId != null) specs.add((root, query, cb) -> cb.equal(root.get("project").get("id"), projectId));
        if (statuses != null && !statuses.isEmpty()) specs.add((root, query, cb) -> root.get("status").in(statuses));
        if (Boolean.TRUE.equals(urgent)) specs.add((root, query, cb) -> cb.isTrue(root.get("urgent")));
        if (StringUtils.hasText(due)) {
            switch (due) {
                case "overdue" -> specs.add((root, query, cb) -> cb.and(cb.lessThan(root.get("dueDate"), today),
                        cb.notEqual(root.get("status"), WorkTaskStatus.DONE)));
                case "today" -> specs.add((root, query, cb) -> cb.equal(root.get("dueDate"), today));
                case "week" -> specs.add((root, query, cb) -> cb.between(root.get("dueDate"), today, today.plusDays(7)));
                case "none" -> specs.add((root, query, cb) -> cb.isNull(root.get("dueDate")));
                default -> throw new FieldValidationException("due", "Use overdue, today, week or none.");
            }
        }
        boolean byDue = sort == null || sort.isBlank() || "due".equals(sort);
        if (byDue) {
            // Tasks with a due date first (soonest first), urgent first within a day, then the rest by newest.
            specs.add((root, query, cb) -> {
                if (query.getResultType() != Long.class && query.getResultType() != long.class) {
                    Expression<Integer> noDate = cb.<Integer>selectCase().when(cb.isNull(root.get("dueDate")), 1).otherwise(0);
                    Expression<Integer> notUrgent = cb.<Integer>selectCase().when(cb.isTrue(root.get("urgent")), 0).otherwise(1);
                    query.orderBy(cb.asc(noDate), cb.asc(root.get("dueDate")), cb.asc(notUrgent), cb.desc(root.get("createdAt")));
                }
                return cb.conjunction();
            });
        }
        Sort order = switch (byDue ? "" : sort) {
            case "updated" -> Sort.by(Sort.Order.desc("updatedAt"));
            case "created" -> Sort.by(Sort.Order.desc("createdAt"));
            case "" -> Sort.unsorted();
            default -> throw new FieldValidationException("sort", "Use due, updated or created.");
        };
        int pageSize = Math.min(Math.max(size, 1), PAGE_SIZE_MAX);
        Specification<WorkTask> spec = specs.stream().reduce(Specification::and).orElse((root, query, cb) -> cb.conjunction());
        return taskRepository.findAll(spec, PageRequest.of(Math.max(page, 0), pageSize, order)).map(t -> toResponse(t, actor, today));
    }

    // ------------------------------------------------------------------ one task

    @Override
    @Transactional(readOnly = true)
    public WorkTaskDetailResponse get(UUID id, UserPrincipal actor) {
        WorkTask t = find(id);
        List<UpdateLineResult> mentions = itemRepository.findByTaskWithUpdate(id).stream().map(WorkPlanSupport::lineResult).toList();
        return new WorkTaskDetailResponse(toResponse(t, actor, support.today()), mentions);
    }

    @Override
    @Transactional
    public WorkTaskResponse create(WorkTaskRequest r, UserPrincipal actor) {
        WorkTask t = new WorkTask();
        t.setCreatedBy(userRepository.findById(actor.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found.")));
        apply(t, r, true);
        return toResponse(taskRepository.save(t), actor, support.today());
    }

    @Override
    @Transactional
    public WorkTaskResponse update(UUID id, WorkTaskRequest r, UserPrincipal actor) {
        WorkTask t = find(id);
        requireEdit(t, actor);
        apply(t, r, false);
        return toResponse(taskRepository.saveAndFlush(t), actor, support.today());
    }

    @Override
    @Transactional
    public WorkTaskResponse setStatus(UUID id, WorkTaskStatus status, UserPrincipal actor) {
        if (status == null) throw new FieldValidationException("status", "Choose a status.");
        WorkTask t = find(id);
        requireEdit(t, actor);
        changeStatus(t, status);
        return toResponse(taskRepository.saveAndFlush(t), actor, support.today());
    }

    @Override
    @Transactional
    public void delete(UUID id, UserPrincipal actor) {
        WorkTask t = find(id);
        if (!canDelete(t, actor)) {
            throw new AccessDeniedException("Only the person who created this task, or an Admin, can delete it.");
        }
        itemRepository.unlinkTask(id);   // update lines keep their text
        taskRepository.delete(t);
    }

    @Override
    @Transactional(readOnly = true)
    public TaskCountResponse count(UserPrincipal actor) {
        LocalDate today = support.today();
        return new TaskCountResponse(taskRepository.countOverdue(actor.getId(), today, WorkTaskStatus.DONE),
                taskRepository.countDueOn(actor.getId(), today, WorkTaskStatus.DONE),
                taskRepository.countOpen(actor.getId(), WorkTaskStatus.DONE));
    }

    // ------------------------------------------------------------------ rules (12.1)

    static boolean canEdit(WorkTask t, UserPrincipal actor) {
        UUID me = actor.getId();
        return WorkPlanSupport.isAdmin(actor) || me.equals(t.getCreatedBy().getId()) || me.equals(t.getAssignee().getId())
                || (t.getReviewer() != null && me.equals(t.getReviewer().getId()));
    }

    static boolean canDelete(WorkTask t, UserPrincipal actor) {
        return WorkPlanSupport.isAdmin(actor) || actor.getId().equals(t.getCreatedBy().getId());
    }

    /** Sets the status and keeps done_at in step. */
    static void changeStatus(WorkTask t, WorkTaskStatus status) {
        if (status == WorkTaskStatus.DONE && t.getStatus() != WorkTaskStatus.DONE) t.setDoneAt(Instant.now());
        if (status != WorkTaskStatus.DONE) t.setDoneAt(null);
        t.setStatus(status);
    }

    private void requireEdit(WorkTask t, UserPrincipal actor) {
        if (!canEdit(t, actor)) {
            throw new AccessDeniedException("Only the task's creator, assignee or reviewer, or an Admin, can change it.");
        }
    }

    private WorkTask find(UUID id) {
        return taskRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Task not found."));
    }

    private void apply(WorkTask t, WorkTaskRequest r, boolean creating) {
        if (r == null) throw new FieldValidationException("title", "Enter a title.");
        List<Map<String, String>> errors = new ArrayList<>();
        String title = r.title() == null ? "" : r.title().trim();
        if (title.isEmpty()) errors.add(error("title", "Enter a title."));
        else if (title.length() > 200) errors.add(error("title", "Keep the title under 200 characters."));
        String notes = r.notes() == null || r.notes().isBlank() ? null : r.notes().trim();
        if (notes != null && notes.length() > 5000) errors.add(error("notes", "Keep the notes under 5000 characters."));
        User assignee = r.assigneeId() == null ? null : activeUser(r.assigneeId());
        if (r.assigneeId() == null) errors.add(error("assigneeId", "Choose who does the task."));
        else if (assignee == null) errors.add(error("assigneeId", "Choose an active user."));
        User reviewer = null;
        if (r.reviewerId() != null) {
            reviewer = activeUser(r.reviewerId());
            if (reviewer == null) errors.add(error("reviewerId", "Choose an active user as the reviewer."));
            else if (r.reviewerId().equals(r.assigneeId())) errors.add(error("reviewerId", "Choose someone other than the assignee, or no reviewer."));
        }
        WorkProject project = null;
        if (r.projectId() != null) {
            project = projectRepository.findById(r.projectId()).orElse(null);
            boolean unchanged = !creating && t.getProject() != null && t.getProject().getId().equals(r.projectId());
            if (project == null) errors.add(error("projectId", "That project doesn't exist."));
            else if (project.getStatus() == WorkProjectStatus.CLOSED && !unchanged) errors.add(error("projectId", "This project is closed."));
        }
        if (!errors.isEmpty()) throw new FieldValidationException(errors);
        t.setTitle(title);
        t.setNotes(notes);
        t.setAssignee(assignee);
        t.setReviewer(reviewer);
        t.setProject(project);
        t.setDueDate(r.dueDate());
        if (r.urgent() != null) t.setUrgent(r.urgent());
        if (r.status() != null) changeStatus(t, r.status());
        else if (creating) t.setStatus(WorkTaskStatus.TODO);
    }

    private User activeUser(UUID id) {
        return userRepository.findById(id).filter(u -> u.getStatus() == UserStatus.ACTIVE).orElse(null);
    }

    static WorkTaskResponse toResponse(WorkTask t, UserPrincipal actor, LocalDate today) {
        boolean overdue = t.getDueDate() != null && t.getDueDate().isBefore(today) && t.getStatus() != WorkTaskStatus.DONE;
        return new WorkTaskResponse(t.getId(), t.getTitle(), t.getNotes(), WorkPlanSupport.project(t.getProject()),
                WorkPlanSupport.person(t.getAssignee()), WorkPlanSupport.person(t.getReviewer()),
                WorkPlanSupport.person(t.getCreatedBy()), t.getDueDate(), t.getStatus(), t.isUrgent(), t.getDoneAt(),
                t.getCreatedAt(), t.getUpdatedAt(), overdue, canEdit(t, actor), canDelete(t, actor));
    }

    private static Map<String, String> error(String field, String message) {
        return Map.of("field", field, "message", message);
    }
}
