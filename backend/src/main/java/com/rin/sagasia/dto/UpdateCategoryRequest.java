package com.rin.sagasia.dto;

import com.rin.sagasia.enums.CommonStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Request payload for updating a category")
public record UpdateCategoryRequest(
        @Schema(description = "Category name", example = "Finance Updated")
        @NotBlank(message = "Name is required")
        String name,

        @Schema(description = "Description of the category", example = "Updated financial services description")
        String description,

        @Schema(description = "Category status", example = "ACTIVE")
        CommonStatus status
) {}

