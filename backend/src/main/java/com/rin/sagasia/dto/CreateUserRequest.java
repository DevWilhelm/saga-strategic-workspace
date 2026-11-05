package com.rin.sagasia.dto;

import com.rin.sagasia.enums.Role;
import com.rin.sagasia.enums.UserStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

@Schema(description = "Request payload for creating a new user (Admin only)")
public record CreateUserRequest(
        @Schema(description = "Full name of the user", example = "Jane Doe")
        @NotBlank(message = "Name is required")
        String name,

        @Schema(description = "Optional user code", example = "USR-001", nullable = true)
        String code,

        @Schema(description = "Optional display name", example = "Jane", nullable = true)
        String displayName,

        @Schema(description = "Username handle", example = "jane.doe", nullable = true)
        String username,

        @Schema(description = "Unique corporate email address", example = "jane.doe@sagasia.com")
        @NotBlank(message = "Email is required")
        @Email(message = "Invalid email format")
        String email,

        @Schema(description = "Optional contact phone number", example = "+1987654321", nullable = true)
        String phone,

        @Schema(description = "Optional contact phone number (alias)", example = "+1987654321", nullable = true)
        String phoneNo,

        @Schema(description = "User password (minimum 6 characters)", example = "SecretPass123")
        @NotBlank(message = "Password is required")
        @Size(min = 6, message = "Password must be at least 6 characters")
        String password,

        @Schema(description = "User role", example = "ADMIN", defaultValue = "ADMIN")
        Role role,

        @Schema(description = "User account status", example = "ACTIVE", defaultValue = "ACTIVE")
        UserStatus status,

        @Schema(description = "Manager user UUID", example = "b2b3c4d5-e6f7-8a9b-0c1d-2e3f4a5b6c7d", nullable = true)
        UUID managerId,

        @Schema(description = "Assigned granular permissions", nullable = true)
        List<String> permissions
) {
    public CreateUserRequest(
            String name,
            String code,
            String displayName,
            String email,
            String phoneNo,
            String password,
            Role role,
            UserStatus status
    ) {
        this(name, code, displayName, null, email, phoneNo, phoneNo, password, role, status, null, null);
    }

    public String effectivePhone() {
        return phone != null && !phone.isBlank() ? phone : phoneNo;
    }

    public String effectiveUsername() {
        if (username != null && !username.isBlank()) return username;
        if (displayName != null && !displayName.isBlank()) return displayName;
        return null;
    }
}
