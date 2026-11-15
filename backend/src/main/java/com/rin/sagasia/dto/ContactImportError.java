package com.rin.sagasia.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.Map;

@Schema(description = "Contact import row error")
public record ContactImportError(
        int row,
        String column,
        String message,
        Map<String, Object> data
) {}
