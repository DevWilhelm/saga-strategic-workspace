package com.rin.sagasia.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Request payload to rename an uploaded file")
public record UpdateFileNameRequest(
        @Schema(description = "New file name", example = "Updated Research Vol 02.pdf")
        @NotBlank(message = "File name cannot be blank")
        String fileName
) {
}

