package com.rin.sagasia.dto.leave;

/** Approve (note optional) or reject (note required). */
public record LeaveDecisionRequest(String note) {
}
