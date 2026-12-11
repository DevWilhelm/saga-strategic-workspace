package com.rin.sagasia.dto.work;

public record ImportResultResponse(int updatesCreated, int lines, int skippedExisting, int skippedUnmapped) {
}
