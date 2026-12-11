package com.rin.sagasia.enums;

/**
 * Personal and Annual Leave: PENDING waits for the first approver, PENDING_FINAL for the final approver
 * (SPEC.md, section 9). SICK leave needs no approval and starts as RECORDED.
 * Approved and recorded leave is never deleted, only CANCELLED.
 */
public enum LeaveStatus {
    PENDING,
    PENDING_FINAL,
    APPROVED,
    REJECTED,
    CANCELLED,
    RECORDED
}
