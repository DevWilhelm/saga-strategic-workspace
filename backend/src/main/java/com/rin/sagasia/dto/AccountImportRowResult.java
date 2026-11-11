package com.rin.sagasia.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;
import java.util.UUID;

@Schema(description = "Result of processing a single account import row")
public record AccountImportRowResult(
        int rowNumber,
        String status,
        UUID accountId,
        List<FieldValidationError> errors
) {}
