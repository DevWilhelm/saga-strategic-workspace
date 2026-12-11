package com.rin.sagasia.dto.leave;

import com.rin.sagasia.enums.LeaveStatus;
import com.rin.sagasia.enums.LeaveType;
import com.rin.sagasia.enums.PartOfDay;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * A leave request as the signed-in person may see it; canCancel and canDecide are worked out for them.
 * first* fields hold the first approval; approver/decided/decisionNote hold the final approval or a rejection.
 * waitingForName names whoever must decide next (null once decided).
 */
public record LeaveRequestResponse(
        UUID id,
        UUID userId,
        String userName,
        LeaveType leaveType,
        LocalDate startDate,
        LocalDate endDate,
        PartOfDay partOfDay,
        BigDecimal workingDays,
        String reason,
        LeaveStatus status,
        UUID firstApproverId,
        String firstApproverName,
        Instant firstDecidedAt,
        String firstDecisionNote,
        UUID approverId,
        String approverName,
        Instant decidedAt,
        String decisionNote,
        UUID attachmentFileId,
        Instant createdAt,
        String waitingForName,
        boolean canCancel,
        boolean canDecide
) {
}
