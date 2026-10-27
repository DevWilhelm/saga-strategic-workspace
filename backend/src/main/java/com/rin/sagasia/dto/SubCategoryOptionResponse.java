package com.rin.sagasia.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Sub-category dropdown option")
public record SubCategoryOptionResponse(
        @Schema(description = "Sub-category ID", example = "sub-001")
        String id,

        @Schema(description = "Parent Category ID", example = "cat-001")
        String categoryId,

        @Schema(description = "Sub-category name", example = "Hospitals")
        String name
) {}

