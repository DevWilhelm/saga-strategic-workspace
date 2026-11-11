package com.rin.sagasia.dto;

import com.rin.sagasia.enums.CommonStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

@Schema(description = "Business line details")
public record BusinessLineResponse(
        @Schema(description = "Business line UUID")
        UUID id,

        @Schema(description = "Business line name")
        String name,

        @Schema(description = "Description")
        String description,

        @Schema(description = "Status (ACTIVE or INACTIVE)")
        CommonStatus status,

        @Schema(description = "Whether deal side is required")
        Boolean hasDealSide,

        @Schema(description = "Whether its deals live in the FA Pipeline")
        Boolean usesFaPipeline,

        @Schema(description = "Number of accounts linked to this business line")
        Long accountCount,

        @Schema(description = "Created by User ID")
        String createdBy,

        @Schema(description = "Created by User display name")
        String createdByName,

        @Schema(description = "Created date string (YYYY-MM-DD or ISO)")
        String createdDate,

        @Schema(description = "Updated by User ID")
        String updatedBy,

        @Schema(description = "Updated by User display name")
        String updatedByName,

        @Schema(description = "Updated date string (YYYY-MM-DD or ISO)")
        String updatedDate,

        @Schema(description = "Created timestamp")
        Instant createdAt,

        @Schema(description = "Updated timestamp")
        Instant updatedAt
) {
    public BusinessLineResponse(
            UUID id,
            String name,
            String description,
            CommonStatus status,
            Boolean hasDealSide,
            Long accountCount,
            String createdBy,
            String createdByName,
            String createdDate,
            String updatedBy,
            String updatedByName,
            String updatedDate,
            Instant createdAt,
            Instant updatedAt
    ) {
        this(id, name, description, status, hasDealSide, false, accountCount, createdBy, createdByName, createdDate, updatedBy, updatedByName, updatedDate, createdAt, updatedAt);
    }
}
