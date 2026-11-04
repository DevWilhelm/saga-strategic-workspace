package com.rin.sagasia.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "User dropdown option")
public record UserOptionResponse(
        @Schema(description = "User ID", example = "usr-001")
        String id,

        @Schema(description = "User display name", example = "Sarah Jenkins")
        String name,

        @Schema(description = "User initials code", example = "SJ")
        String code,

        @Schema(description = "Profile photo URL")
        String photoUrl
) {}

