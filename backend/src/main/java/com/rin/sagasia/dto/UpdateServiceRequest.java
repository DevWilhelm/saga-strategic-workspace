package com.rin.sagasia.dto;

import com.rin.sagasia.enums.CommonStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Request payload for updating a service")
public record UpdateServiceRequest(
        @Schema(description = "Service name", example = "Strategic Advisory Updated")
        @NotBlank(message = "Name is required")
        String name,

        @Schema(description = "Service description", example = "Updated service description")
        String description,

        @Schema(description = "Service status", example = "ACTIVE")
        CommonStatus status
) {}

