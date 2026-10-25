package com.rin.sagasia.dto;

import com.rin.sagasia.enums.CommonStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

@Schema(description = "Request payload for creating a sub-category")
public record CreateSubCategoryRequest(
        @Schema(description = "Sub-category name", example = "Investment Banking")
        @NotBlank(message = "Name is required")
        String name,

        @Schema(description = "Parent Category UUID", example = "a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d")
        @NotNull(message = "Category ID is required")
        UUID categoryId,

        @Schema(description = "Description of the sub-category", example = "M&A, ECM and DCM advisory services")
        String description,

        @Schema(description = "Sub-category status", example = "ACTIVE", defaultValue = "ACTIVE")
        CommonStatus status
) {}

