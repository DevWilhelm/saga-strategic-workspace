package com.rin.sagasia.dto;

import com.rin.sagasia.enums.CommonStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

import java.util.UUID;

@Schema(description = "Request payload for updating a sub-category")
public record UpdateSubCategoryRequest(
        @Schema(description = "Sub-category name", example = "Investment Banking Updated")
        @NotBlank(message = "Name is required")
        String name,

        @Schema(description = "Parent Category UUID (optional to reassign)", example = "a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d", nullable = true)
        UUID categoryId,

        @Schema(description = "Description of the sub-category", example = "Updated description")
        String description,

        @Schema(description = "Sub-category status", example = "ACTIVE")
        CommonStatus status
) {}

