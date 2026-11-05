package com.rin.sagasia.dto.dashboard;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Dashboard chart series datasets")
public record DashboardChartsResponse(
        List<RelationshipTemperatureMetric> relationshipTemperature,
        List<TierDistributionMetric> accountsByTier,
        List<DealSideDistributionMetric> dealSideDistribution
) {}

