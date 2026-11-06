package com.rin.sagasia.dto.dashboard;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Account distribution grouped by category/business-line")
public record CategoryDistributionResponse(
        String category,
        long count
) {}

