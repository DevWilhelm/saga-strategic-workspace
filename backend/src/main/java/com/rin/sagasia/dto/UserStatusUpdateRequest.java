package com.rin.sagasia.dto;

import com.rin.sagasia.enums.UserStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record UserStatusUpdateRequest(
        @NotNull(message = "status is required")
        @Schema(description = "User status", example = "ACTIVE")
        UserStatus status
) {}

