package com.rin.sagasia.dto;

import com.rin.sagasia.enums.LostReason;
import com.rin.sagasia.enums.OpportunityStage;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

@Schema(description = "Request payload for moving an opportunity between stages")
public record ChangeStageRequest(
        @NotNull(message = "Choose a stage.")
        OpportunityStage stage,

        BigDecimal finalValue,

        LocalDate closedDate,

        LostReason lostReason,

        @Size(max = 2000, message = "Keep the note to 2000 characters or fewer.")
        String note
) {}

