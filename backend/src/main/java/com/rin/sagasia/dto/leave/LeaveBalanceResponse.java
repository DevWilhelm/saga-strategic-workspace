package com.rin.sagasia.dto.leave;

import com.rin.sagasia.enums.EmploymentType;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** profileComplete is false until an admin sets the employment type and start date. */
public record LeaveBalanceResponse(
        int year,
        UUID userId,
        String userName,
        EmploymentType employmentType,
        LocalDate startDate,
        LocalDate probationEndDate,
        boolean profileComplete,
        LocalDate annualEligibleFrom,
        List<LeaveTypeBalance> balances
) {
}
