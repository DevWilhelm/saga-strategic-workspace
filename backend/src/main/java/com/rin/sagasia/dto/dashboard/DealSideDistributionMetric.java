package com.rin.sagasia.dto.dashboard;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Deal side distribution metric")
public record DealSideDistributionMetric(
        String dealSide,
        long count
) {}

