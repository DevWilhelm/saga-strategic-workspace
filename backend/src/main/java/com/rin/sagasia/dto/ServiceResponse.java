package com.rin.sagasia.dto;

import com.rin.sagasia.enums.CommonStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

@Schema(description = "Service details response")
public record ServiceResponse(
        @Schema(description = "Service UUID", example = "a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d")
        UUID id,

        @Schema(description = "Service name", example = "Strategic Advisory")
        String name,

        @Schema(description = "Service description", example = "Corporate finance and strategic advisory services")
        String description,

        @Schema(description = "Service status", example = "ACTIVE")
        CommonStatus status,

        @Schema(description = "Creation timestamp")
        Instant createdAt,

        @Schema(description = "Last update timestamp")
        Instant updatedAt
) {}

