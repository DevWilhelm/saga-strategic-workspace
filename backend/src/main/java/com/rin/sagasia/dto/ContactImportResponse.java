package com.rin.sagasia.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Response payload for contact import")
public record ContactImportResponse(
        String mode,
        int totalProcessed,
        int createdCount,
        int skippedCount,
        int failedCount,
        int totalRows,
        int importedCount,
        List<ContactImportError> errors
) {
    public ContactImportResponse(String mode, int totalProcessed, int createdCount, int skippedCount, int failedCount, List<ContactImportError> errors) {
        this(mode, totalProcessed, createdCount, skippedCount, failedCount, totalProcessed, createdCount, errors);
    }
}
