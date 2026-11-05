package com.rin.sagasia.dto.dashboard;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Owner option for filter dropdown")
public record OwnerOptionResponse(
        String id,
        String name
) {}

