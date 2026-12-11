package com.rin.sagasia.dto.leave;

import com.rin.sagasia.enums.EmploymentType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** One person's leave for a year. Annual figures are zero for interns and people not yet eligible that year. */
public record LeaveReportRow(
        UUID userId,
        String name,
        EmploymentType employmentType,
        LocalDate startDate,
        BigDecimal personalEntitlement,
        BigDecimal personalTaken,
        BigDecimal personalPending,
        BigDecimal personalRemaining,
        LocalDate annualEligibleFrom,
        BigDecimal annualEntitlement,
        BigDecimal annualTaken,
        BigDecimal annualPending,
        BigDecimal annualRemaining,
        BigDecimal sickTaken
) {
}
