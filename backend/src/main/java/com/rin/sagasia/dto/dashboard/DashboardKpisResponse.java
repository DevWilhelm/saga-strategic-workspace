package com.rin.sagasia.dto.dashboard;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Executive dashboard KPI counts")
public record DashboardKpisResponse(
        long totalAccounts,
        long peopleNamed,
        long meetings,
        long overdueCount
) {}

