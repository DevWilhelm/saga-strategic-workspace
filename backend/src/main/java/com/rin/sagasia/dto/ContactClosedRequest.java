package com.rin.sagasia.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Close or reopen a contact")
public record ContactClosedRequest(
        @NotNull(message = "isClosed is required")
        @Schema(description = "true closes the contact, false reopens it", example = "true")
        Boolean isClosed
) {}
