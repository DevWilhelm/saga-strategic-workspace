package com.rin.sagasia.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Pipeline summary metrics across open and closed deals in USD")
public record PipelineSummaryResponse(
        long openCount,
        long pipelineValue,
        long weightedValue,
        long wonCount,
        long lostCount,
        Double winRate,
        long wonValue,
        Double averageDeal,
        Double averageCycleDays,
        long staleCount,
        int closedWithinDays,
        long unpricedCount,
        double openProjectValue
) {
    public PipelineSummaryResponse(
            long openCount,
            long pipelineValue,
            long weightedValue,
            long wonCount,
            long lostCount,
            Double winRate,
            long wonValue,
            Double averageDeal,
            Double averageCycleDays,
            long staleCount,
            int closedWithinDays
    ) {
        this(openCount, pipelineValue, weightedValue, wonCount, lostCount, winRate, wonValue, averageDeal, averageCycleDays, staleCount, closedWithinDays, 0L, 0.0);
    }
}
