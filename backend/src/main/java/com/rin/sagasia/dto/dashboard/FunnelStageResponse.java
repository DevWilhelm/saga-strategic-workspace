package com.rin.sagasia.dto.dashboard;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Outreach funnel conversion stage")
public record FunnelStageResponse(
        String stage,
        String label,
        long count,
        int percentage
) {}

