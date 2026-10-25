package com.rin.sagasia.dto;

import com.rin.sagasia.enums.CommonStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Request payload for creating a category")
public record CreateCategoryRequest(
        @Schema(description = "Category name", example = "Finance")
        @NotBlank(message = "Name is required")
        String name,

        @Schema(description = "Description of the category", example = "Financial institutions and services")
        String description,

        @Schema(description = "Category status", example = "ACTIVE", defaultValue = "ACTIVE")
        CommonStatus status
) {}

