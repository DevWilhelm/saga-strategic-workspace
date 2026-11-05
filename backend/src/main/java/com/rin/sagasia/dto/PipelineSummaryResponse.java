package com.rin.sagasia.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.Map;

@Schema(description = "Pipeline summary metrics across open and closed deals")
public record PipelineSummaryResponse(
        long openCount,
        long pipelineValueThb,
        long weightedValueThb,
        Map<String, BigDecimal> openValueByCurrency,
        long wonCount,
        long lostCount,
        Double winRate,
        long wonValueThb,
        Double averageDealThb,
        Double averageCycleDays,
        long staleCount,
        double usdToThbRate,
        int closedWithinDays
) {}

