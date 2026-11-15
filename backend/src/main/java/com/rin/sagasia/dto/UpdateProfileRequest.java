package com.rin.sagasia.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateProfileRequest(
        @NotBlank(message = "Name is required")
        @Size(max = 100, message = "Name must not exceed 100 characters")
        @Schema(description = "User's full name", example = "John Doe")
        String name,

        @Email(message = "Invalid email format")
        @Schema(description = "User's email address", example = "john@example.com")
        String email,

        @Schema(description = "Phone number", example = "+1234567890")
        String phone,

        @Schema(description = "Alternative phone key", example = "+1234567890")
        String phoneNo
) {
    public String effectivePhone() {
        return phone != null && !phone.isBlank() ? phone : phoneNo;
    }
}
