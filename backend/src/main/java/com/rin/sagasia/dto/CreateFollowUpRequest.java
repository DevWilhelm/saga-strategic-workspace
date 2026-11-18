package com.rin.sagasia.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.UUID;

@Schema(description = "Request payload for creating a follow-up")
public record CreateFollowUpRequest(
        @Schema(description = "Contact UUID", example = "a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d")
        UUID contactId,

        @Schema(description = "Last contacted date", example = "2026-10-20")
        LocalDate lastContactedDate,

        @Schema(description = "Follow-up period in days (optional)", example = "14", nullable = true)
        Integer period,

        @Schema(description = "Due date for next follow up", example = "2026-11-03")
        LocalDate dueDate,

        @Schema(description = "Description or remark", example = "Discuss term sheet feedback")
        String descriptionRemark,

        @Schema(description = "Owner User UUID", example = "c1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d")
        UUID ownerId,

        @Schema(description = "Next action to take", example = "Schedule zoom call")
        String action
) {
    public CreateFollowUpRequest withContactId(UUID contactId) {
        return new CreateFollowUpRequest(
                contactId,
                this.lastContactedDate,
                this.period,
                this.dueDate,
                this.descriptionRemark,
                this.ownerId,
                this.action
        );
    }
}

