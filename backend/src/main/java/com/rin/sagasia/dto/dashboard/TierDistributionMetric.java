package com.rin.sagasia.dto.dashboard;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Account distribution by tier metric")
public record TierDistributionMetric(
        String tier,
        long count
) {}

