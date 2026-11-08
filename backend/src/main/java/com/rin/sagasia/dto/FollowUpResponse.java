package com.rin.sagasia.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Schema(description = "Follow-up details response")
public record FollowUpResponse(
        @Schema(description = "Follow-up UUID", example = "a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d")
        UUID id,

        @Schema(description = "Contact UUID")
        UUID contactId,

        @Schema(description = "Contact name")
        String contactName,

        @Schema(description = "Company UUID")
        UUID companyId,

        @Schema(description = "Company name")
        String companyName,

        @Schema(description = "Last contacted date")
        LocalDate lastContactedDate,

        @Schema(description = "Period in days")
        Integer period,

        @Schema(description = "Due date")
        LocalDate dueDate,

        @Schema(description = "Description or remark")
        String descriptionRemark,

        @Schema(description = "Owner User UUID")
        UUID ownerId,

        @Schema(description = "Owner User name")
        String ownerName,

        @Schema(description = "Action to take")
        String action,

        @Schema(description = "Follow-up relative state (overdue, today, week, upcoming, done)", example = "today")
        String state,

        @Schema(description = "Whether the follow-up has been completed")
        Boolean isDone,

        @Schema(description = "Completion date if marked done")
        LocalDate doneDate,

        @Schema(description = "Outcome / result note if completed")
        String resultNote,

        @Schema(description = "Contact owner UUID for permission evaluation")
        UUID contactOwnerId,

        @Schema(description = "Contact owner manager UUID for team permission evaluation")
        UUID contactOwnerManagerId,

        @Schema(description = "Creation timestamp")
        Instant createdAt,

        @Schema(description = "Last update timestamp")
        Instant updatedAt
) {
    public FollowUpResponse(
            UUID id,
            UUID contactId,
            String contactName,
            UUID companyId,
            String companyName,
            LocalDate lastContactedDate,
            Integer period,
            LocalDate dueDate,
            String descriptionRemark,
            UUID ownerId,
            String ownerName,
            String action,
            String state,
            Instant createdAt,
            Instant updatedAt
    ) {
        this(id, contactId, contactName, companyId, companyName, lastContactedDate, period, dueDate, descriptionRemark, ownerId, ownerName, action, state, false, null, null, ownerId, null, createdAt, updatedAt);
    }

    public FollowUpResponse(
            UUID id,
            UUID contactId,
            String contactName,
            LocalDate lastContactedDate,
            Integer period,
            LocalDate dueDate,
            String descriptionRemark,
            UUID ownerId,
            String ownerName,
            String action,
            Instant createdAt,
            Instant updatedAt
    ) {
        this(id, contactId, contactName, null, null, lastContactedDate, period, dueDate, descriptionRemark, ownerId, ownerName, action, "upcoming", false, null, null, ownerId, null, createdAt, updatedAt);
    }
}
