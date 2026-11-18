package com.rin.sagasia.dto;

import com.rin.sagasia.enums.CommonStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

@Schema(description = "Sub-category details response")
public record SubCategoryResponse(
        @Schema(description = "Sub-category UUID", example = "a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d")
        UUID id,

        @Schema(description = "Sub-category name", example = "Investment Banking")
        String name,

        @Schema(description = "Parent Category UUID", example = "c1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d")
        UUID categoryId,

        @Schema(description = "Parent Category name", example = "Finance")
        String categoryName,

        @Schema(description = "Description", example = "M&A, ECM and DCM advisory services")
        String description,

        @Schema(description = "Sub-category status", example = "ACTIVE")
        CommonStatus status,

        @Schema(description = "Creation timestamp")
        Instant createdAt,

        @Schema(description = "Last update timestamp")
        Instant updatedAt
) {}

