package com.rin.sagasia.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record CreateAccountNoteRequest(
        @NotBlank(message = "text is required")
        @Schema(description = "Note text content", example = "Client CFO confirmed approval.")
        String text
) {}

