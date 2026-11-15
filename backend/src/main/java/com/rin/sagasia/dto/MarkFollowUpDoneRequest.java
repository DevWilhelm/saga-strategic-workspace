package com.rin.sagasia.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

@Schema(description = "Request payload for marking a follow-up as done")
public record MarkFollowUpDoneRequest(
        @Schema(description = "Outcome or result note from the completed interaction", example = "Term sheet agreed in principle.")
        @NotBlank(message = "Outcome result note is required when marking follow-up as done")
        @Size(max = 2000, message = "Result note must not exceed 2000 characters")
        String resultNote,

        @Schema(description = "Optional next follow-up details to schedule upon completion")
        @Valid
        ScheduleNextRequest scheduleNext
) {
    @Schema(description = "Schedule next follow-up details")
    public record ScheduleNextRequest(
            @Schema(description = "Due date for next follow up", example = "2026-11-15")
            @NotNull(message = "Next follow-up due date is required")
            LocalDate dueDate,

            @Schema(description = "Action for next follow up", example = "Send revised DD checklist")
            @NotBlank(message = "Next follow-up action is required")
            @Size(max = 200, message = "Action must not exceed 200 characters")
            String action,

            @Schema(description = "Cadence period in days", example = "7")
            Integer period,

            @Schema(description = "Description or remark", example = "Include legal feedback")
            @Size(max = 1000, message = "Description/remark must not exceed 1000 characters")
            String descriptionRemark,

            @Schema(description = "Assigned owner User UUID", example = "c1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d")
            UUID ownerId
    ) {}
}

