package com.rin.sagasia.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;

@Schema(description = "Next scheduled action details")
public record NextActionInfo(
        @Schema(description = "Action description", example = "Follow-up meeting")
        String action,

        @Schema(description = "Action due date", example = "2026-03-31")
        LocalDate dueDate,

        @Schema(description = "Primary contact full name", example = "John Doe")
        String contactName
) {}

