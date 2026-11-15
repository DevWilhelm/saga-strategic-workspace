package com.rin.sagasia.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "Paginated list response for business lines")
public record PaginatedBusinessLinesResponse(
        @Schema(description = "List of business lines")
        List<BusinessLineResponse> content,

        @Schema(description = "Page number (0-indexed)")
        int page,

        @Schema(description = "Page size")
        int size,

        @Schema(description = "Total number of elements across all pages")
        long totalElements,

        @Schema(description = "Total number of pages")
        int totalPages
) {
    public int getNumber() {
        return page;
    }
}

