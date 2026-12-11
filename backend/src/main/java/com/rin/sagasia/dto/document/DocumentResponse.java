package com.rin.sagasia.dto.document;

import com.rin.sagasia.enums.DocumentFileType;
import com.rin.sagasia.enums.DocumentVisibility;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** canEdit: the signed-in person uploaded it or is a Super Admin. previewable: PDF or image (E7). */
public record DocumentResponse(
        UUID id,
        String title,
        String description,
        String project,
        List<String> tags,
        DocumentVisibility visibility,
        String fileName,
        String contentType,
        DocumentFileType fileType,
        long fileSize,
        UUID uploadedById,
        String uploadedByName,
        Instant createdAt,
        Instant updatedAt,
        Instant fileUpdatedAt,
        boolean canEdit,
        boolean previewable
) {
}
