package com.rin.sagasia.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

@Schema(description = "Uploaded file response metadata")
public record FileResponse(
        @Schema(description = "Unique file UUID identifier", example = "a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d")
        UUID id,

        @Schema(description = "Original file name", example = "Research Vol 02.pdf")
        String fileName,

        @Schema(description = "URL to preview/view the file inline", example = "/api/files/a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d/view")
        String fileUrl,

        @Schema(description = "URL to download the file directly", example = "/api/files/a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d/download")
        String downloadUrl,

        @Schema(description = "File size in bytes", example = "26214400")
        Long fileSize,

        @Schema(description = "Human-readable formatted file size", example = "25.0 MB")
        String formattedSize,

        @Schema(description = "MIME content type", example = "application/pdf")
        String contentType,

        @Schema(description = "UUID of the user who uploaded the file", example = "b2b3c4d5-e6f7-8a9b-0c1d-2e3f4a5b6c7d")
        UUID userId,

        @Schema(description = "Display name / name of the uploader", example = "Azunyan Senpai")
        String uploadedBy,

        @Schema(description = "Corporate email of the uploader", example = "azunyan@sagasia.com")
        String uploadedByEmail,

        @Schema(description = "Photo/Avatar URL of the uploader", example = "/assets/avatar.png")
        String uploadedByAvatar,

        @Schema(description = "Associated Account UUID", example = "c1c2c3c4-e5f6-7a8b-9c0d-1e2f3a4b5c6d")
        UUID accountId,

        @Schema(description = "Associated Account name", example = "Acme Corp")
        String accountName,

        @Schema(description = "Associated Contact UUID", example = "d1d2d3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d")
        UUID contactId,

        @Schema(description = "Associated Contact name", example = "John Doe")
        String contactName,

        @Schema(description = "Timestamp when the file was uploaded")
        Instant createdAt,

        @Schema(description = "Timestamp when the file was last updated")
        Instant updatedAt
) {
}

