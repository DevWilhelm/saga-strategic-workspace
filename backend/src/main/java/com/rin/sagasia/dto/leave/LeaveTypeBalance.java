package com.rin.sagasia.dto.leave;

import com.rin.sagasia.enums.LeaveType;

import java.math.BigDecimal;

/** entitlement and remaining are null for Sick Leave, which has no limit. */
public record LeaveTypeBalance(
        LeaveType leaveType,
        BigDecimal entitlement,
        BigDecimal taken,
        BigDecimal pending,
        BigDecimal remaining
) {
}
