package com.rin.sagasia.entity;

import com.rin.sagasia.enums.WorkTaskStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** A Work Plan task (SPEC.md, 12.2 W7). */
@Entity
@Table(name = "work_tasks", indexes = {
        @Index(name = "idx_work_tasks_assignee", columnList = "assignee_id"),
        @Index(name = "idx_work_tasks_project", columnList = "project_id"),
        @Index(name = "idx_work_tasks_status", columnList = "status"),
        @Index(name = "idx_work_tasks_due_date", columnList = "due_date")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WorkTask extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "project_id")
    private WorkProject project;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assignee_id", nullable = false)
    private User assignee;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewer_id")
    private User reviewer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by", nullable = false)
    private User createdBy;

    @Column(name = "due_date")
    private LocalDate dueDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    @Builder.Default
    private WorkTaskStatus status = WorkTaskStatus.TODO;

    @Column(nullable = false)
    @Builder.Default
    private boolean urgent = false;

    @Column(name = "done_at")
    private Instant doneAt;
}
