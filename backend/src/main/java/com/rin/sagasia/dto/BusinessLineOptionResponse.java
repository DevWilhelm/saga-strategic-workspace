package com.rin.sagasia.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

@Schema(description = "Active business line option for dropdown selectors")
public record BusinessLineOptionResponse(
        @Schema(description = "Business line UUID")
        UUID id,

        @Schema(description = "Business line name")
        String name,

        @Schema(description = "Whether accounts in this business line require deal side")
        Boolean hasDealSide
) {}

