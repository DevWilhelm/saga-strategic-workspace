package com.rin.sagasia.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

@Schema(description = "Request payload for logging contact on a follow-up")
public record LogContactRequest(
        @Schema(description = "Date contacted (cannot be future)", example = "2026-10-27")
        @NotNull(message = "Date contacted is required")
        LocalDate contactedDate,

        @Schema(description = "Next due date (must be after contacted date)", example = "2026-11-15")
        @NotNull(message = "Next due date is required")
        LocalDate nextDueDate
) {}

