package com.rin.sagasia.dto;

import com.rin.sagasia.enums.CommonStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

@Schema(description = "Category details response")
public record CategoryResponse(
        @Schema(description = "Category UUID", example = "a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d")
        UUID id,

        @Schema(description = "Category name", example = "Finance")
        String name,

        @Schema(description = "Category description", example = "Financial institutions and services")
        String description,

        @Schema(description = "Category status", example = "ACTIVE")
        CommonStatus status,

        @Schema(description = "Creation timestamp")
        Instant createdAt,

        @Schema(description = "Last update timestamp")
        Instant updatedAt
) {}

