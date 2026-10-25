package com.rin.sagasia.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.util.UUID;

@Schema(description = "Request payload for updating a follow-up")
public record UpdateFollowUpRequest(
        @Schema(description = "Contact UUID", example = "a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d")
        UUID contactId,

        @Schema(description = "Last contacted date", example = "2026-10-22")
        LocalDate lastContactedDate,

        @Schema(description = "Follow-up period in days", example = "7")
        Integer period,

        @Schema(description = "Due date for next follow up", example = "2026-10-29")
        LocalDate dueDate,

        @Schema(description = "Description or remark", example = "Term sheet signed, moving to DD")
        String descriptionRemark,

        @Schema(description = "Owner User UUID", example = "c1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d")
        UUID ownerId,

        @Schema(description = "Next action to take", example = "Initiate DD checklist")
        String action
) {}

