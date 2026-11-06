package com.rin.sagasia.dto;

import com.rin.sagasia.enums.OpportunityStage;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Single Kanban board stage column")
public record PipelineColumnResponse(
        OpportunityStage stage,
        long count,
        long valueThb,
        long weightedValueThb,
        List<OpportunityResponse> items
) {}

