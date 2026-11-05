package com.rin.sagasia.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Lookup dropdown option")
public record LookupOptionResponse(
        @Schema(description = "Item ID", example = "cat-001")
        String id,

        @Schema(description = "Item display name", example = "Healthcare")
        String name
) {}

