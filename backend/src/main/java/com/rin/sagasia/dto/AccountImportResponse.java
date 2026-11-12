package com.rin.sagasia.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Response payload for account import")
public record AccountImportResponse(
        int total,
        int created,
        int skipped,
        int failed,
        List<AccountImportRowResult> results
) {}
