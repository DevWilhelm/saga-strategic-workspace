package com.rin.sagasia.dto.leave;

import com.rin.sagasia.enums.ApprovalStep;

/**
 * Pending requests the signed-in person can decide (the badge on "Leave Approvals"), and which approval step
 * they handle: FIRST, FINAL, or null when they aren't a leave approver.
 */
public record LeaveCountResponse(long pending, ApprovalStep approverStep) {
}
