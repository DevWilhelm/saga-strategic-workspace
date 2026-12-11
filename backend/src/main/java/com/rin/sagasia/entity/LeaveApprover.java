package com.rin.sagasia.entity;

import com.rin.sagasia.enums.ApprovalStep;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

/** Who approves leave at one step, as chosen on Leave Settings. */
@Entity
@Table(name = "leave_approvers")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LeaveApprover {

    @Id
    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    private ApprovalStep step;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
