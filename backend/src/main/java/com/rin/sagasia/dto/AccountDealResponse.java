package com.rin.sagasia.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Account deal pipeline item")
public record AccountDealResponse(
        String id,
        String accountId,
        String name,
        String stage,
        Long value
) {}

