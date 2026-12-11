package com.rin.sagasia.dto.document;

/** Total space the Documents module uses (E10, Super Admins). */
public record DocumentStorageResponse(long documents, long totalBytes) {
}
