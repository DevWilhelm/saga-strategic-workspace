package com.rin.sagasia.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Request payload to refresh an expired access token")
public record RefreshTokenRequest(
        @Schema(description = "Stateless HMAC-SHA256 signed refresh token", example = "eyJzdWIiOiIxMjM...6NmQw...")
        @NotBlank(message = "Refresh token is required")
        String refreshToken
) {}

