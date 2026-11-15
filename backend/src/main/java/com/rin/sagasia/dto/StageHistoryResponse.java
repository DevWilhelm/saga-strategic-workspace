package com.rin.sagasia.dto;

import com.rin.sagasia.enums.OpportunityStage;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

@Schema(description = "Stage change history item")
public record StageHistoryResponse(
        UUID id,
        OpportunityStage fromStage,
        OpportunityStage toStage,
        UUID changedBy,
        String changedByName,
        Instant changedDate,
        String note
) {}

