package com.rin.sagasia.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ResetPasswordRequest(
        @NotBlank(message = "newPassword is required")
        @Size(min = 6, message = "Password must be at least 6 characters")
        @Schema(description = "New password for user", example = "Password@123")
        String newPassword
) {}

