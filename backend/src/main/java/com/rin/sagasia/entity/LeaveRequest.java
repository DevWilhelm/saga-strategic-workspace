package com.rin.sagasia.entity;

import com.rin.sagasia.enums.LeaveStatus;
import com.rin.sagasia.enums.LeaveType;
import com.rin.sagasia.enums.PartOfDay;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** One leave request. Dates are inclusive and always within one calendar year. */
@Entity
@Table(name = "leave_requests", indexes = {
        @Index(name = "idx_leave_requests_user_start", columnList = "user_id, start_date"),
        @Index(name = "idx_leave_requests_status", columnList = "status")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LeaveRequest extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(name = "leave_type", nullable = false, length = 20)
    private LeaveType leaveType;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "part_of_day", nullable = false, length = 10)
    @Builder.Default
    private PartOfDay partOfDay = PartOfDay.FULL;

    /** Working days this request uses, worked out when it is saved (weekends and public holidays excluded). */
    @Column(name = "working_days", nullable = false, precision = 4, scale = 1)
    private BigDecimal workingDays;

    @Column(columnDefinition = "TEXT")
    private String reason;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private LeaveStatus status;

    /** First step (SPEC.md, section 9): who approved it, when, and their comment. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "first_approver_id")
    private User firstApprover;

    @Column(name = "first_decided_at")
    private Instant firstDecidedAt;

    @Column(name = "first_decision_note", columnDefinition = "TEXT")
    private String firstDecisionNote;

    /** The final decision: final approval, or a rejection at either step. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "approver_id")
    private User approver;

    @Column(name = "decided_at")
    private Instant decidedAt;

    @Column(name = "decision_note", columnDefinition = "TEXT")
    private String decisionNote;

    @Column(name = "attachment_file_id")
    private UUID attachmentFileId;

    @Column(name = "created_by")
    private UUID createdBy;

    @Column(name = "updated_by")
    private UUID updatedBy;
}
