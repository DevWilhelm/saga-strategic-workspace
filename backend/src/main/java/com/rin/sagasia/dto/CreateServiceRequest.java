package com.rin.sagasia.dto;

import com.rin.sagasia.enums.CommonStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Request payload for creating a service")
public record CreateServiceRequest(
        @Schema(description = "Service name", example = "Strategic Advisory")
        @NotBlank(message = "Name is required")
        String name,

        @Schema(description = "Service description", example = "Corporate finance and strategic advisory services")
        String description,

        @Schema(description = "Service status", example = "ACTIVE", defaultValue = "ACTIVE")
        CommonStatus status
) {}

