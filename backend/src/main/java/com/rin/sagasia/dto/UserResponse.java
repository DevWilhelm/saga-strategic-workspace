package com.rin.sagasia.dto;

import com.rin.sagasia.enums.Role;
import com.rin.sagasia.enums.UserStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;
import com.rin.sagasia.enums.EmploymentType;
import java.time.LocalDate;
import java.util.UUID;

@Schema(description = "User profile response")
public record UserResponse(
        @Schema(description = "Unique user identifier (UUID)", example = "a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d")
        UUID id,

        @Schema(description = "Full name of the user", example = "Administrator")
        String name,

        @Schema(description = "Optional user code", example = "USR-001")
        String code,

        @Schema(description = "Display name / alias", example = "Admin")
        String displayName,

        @Schema(description = "Username handle", example = "admin")
        String username,

        @Schema(description = "Unique email address", example = "admin@sagasia.com")
        String email,

        @Schema(description = "Contact phone number", example = "+65 8888 8888")
        String phone,

        @Schema(description = "Contact phone number (alias for phone)", example = "+65 8888 8888")
        String phoneNo,

        @Schema(description = "Profile photo URL", example = "/assets/avatar.png")
        String photoUrl,

        @Schema(description = "Assigned user role", example = "ADMIN")
        Role role,

        @Schema(description = "User account status", example = "ACTIVE")
        UserStatus status,

        @Schema(description = "Manager user UUID", example = "b2b3c4d5-e6f7-8a9b-0c1d-2e3f4a5b6c7d")
        UUID managerId,

        @Schema(description = "Manager display name", example = "Ploy S.")
        String managerName,

        @Schema(description = "Assigned granular permissions", example = "[\"dashboard.view\", \"accounts.view\"]")
        List<String> permissions,

        @Schema(description = "Granted Spring Security authorities", example = "[\"ROLE_ADMIN\"]")
        List<String> authorities,

        @Schema(description = "Number of accounts owned by the user", example = "5")
        Integer accountCount,

        @Schema(description = "Number of contacts owned by the user", example = "12")
        Integer contactCount,

        @Schema(description = "Date user was created (YYYY-MM-DD)", example = "2026-10-24")
        String createdDate,

        @Schema(description = "Date user was last updated (YYYY-MM-DD)", example = "2026-10-24")
        String updatedDate,
        @Schema(description = "EMPLOYEE or INTERN; empty until an admin sets it", nullable = true)
        EmploymentType employmentType,
        @Schema(description = "First working day", example = "2026-01-05", nullable = true)
        LocalDate startDate,
        @Schema(description = "Last day of probation; empty when there is none", example = "2026-04-04", nullable = true)
        LocalDate probationEndDate,
        @Schema(description = "false = Leave only (SPEC.md, section 10)", nullable = true)
        Boolean crmAccess
) {
    public UserResponse(
            UUID id,
            String name,
            String code,
            String displayName,
            String username,
            String email,
            String phone,
            String phoneNo,
            Role role,
            UserStatus status,
            UUID managerId,
            String managerName,
            List<String> permissions,
            List<String> authorities
    ) {
        this(id, name, code, displayName, username, email, phone, phoneNo, null, role, status, managerId, managerName, permissions, authorities, 0, 0, null, null, null, null, null, true);
    }
}
