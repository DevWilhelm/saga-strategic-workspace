package com.rin.sagasia.dto;

import com.rin.sagasia.enums.ContactStatus;
import com.rin.sagasia.enums.RelationshipStatus;
import com.rin.sagasia.enums.Tier;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

import java.time.LocalDate;
import java.util.UUID;

@Schema(description = "Request payload for creating a contact")
public record CreateContactRequest(
        @Schema(description = "Contact full name", example = "John Smith")
        @NotBlank(message = "Name is required")
        String name,

        @Schema(description = "Company (Account) UUID", example = "a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d")
        UUID companyId,

        @Schema(description = "Target role", example = "Managing Director")
        String targetRole,

        @Schema(description = "Persona category", example = "Decision Maker")
        String personaCategory,

        @Schema(description = "Role keyword", example = "M&A, Strategy")
        String roleKeyword,

        @Schema(description = "Tier", example = "TIER_1")
        Tier tier,

        @Schema(description = "LinkedIn search name", example = "john-smith-finance")
        String linkedinSearchName,

        @Schema(description = "LinkedIn profile URL", example = "https://linkedin.com/in/johnsmith")
        String linkedinProfileUrl,

        @Schema(description = "Email address", example = "john.smith@company.com")
        String email,

        @Schema(description = "Phone number", example = "+6591234567")
        String phone,

        @Schema(description = "Phone number (alias)", example = "+6591234567")
        String phoneNo,

        @Schema(description = "Target angle", example = "Cross-border tech acquisition")
        String targetAngle,

        @Schema(description = "Contact status", example = "ACTIVE", defaultValue = "ACTIVE")
        ContactStatus status,

        @Schema(description = "Next step", example = "Introductory call on Monday")
        String nextStep,

        @Schema(description = "Owner User UUID", example = "c1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d")
        UUID ownerId,

        @Schema(description = "Internal note", example = "Introduced via conference")
        String note,

        @Schema(description = "Relationship status", example = "WARM")
        RelationshipStatus relationshipStatus,

        @Schema(description = "Is closed", example = "false", defaultValue = "false")
        Boolean isClosed,

        @Schema(description = "Remark", example = "Follow up next week")
        String remark,

        @Schema(description = "Created by User UUID", example = "c1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d")
        UUID createdBy,

        @Schema(description = "Created date", example = "2026-10-24")
        LocalDate createdDate,

        @Schema(description = "Updated by User UUID", example = "c1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d")
        UUID updatedBy,

        @Schema(description = "Updated date", example = "2026-10-24")
        LocalDate updatedDate
) {
    public CreateContactRequest(
            String name,
            UUID companyId,
            String targetRole,
            String personaCategory,
            String roleKeyword,
            Tier tier,
            String linkedinSearchName,
            String linkedinProfileUrl,
            String email,
            String phoneNo,
            String targetAngle,
            ContactStatus status,
            String nextStep,
            UUID ownerId,
            String note,
            RelationshipStatus relationshipStatus,
            Boolean isClosed,
            String remark,
            UUID createdBy,
            LocalDate createdDate,
            UUID updatedBy,
            LocalDate updatedDate
    ) {
        this(name, companyId, targetRole, personaCategory, roleKeyword, tier, linkedinSearchName, linkedinProfileUrl, email, phoneNo, phoneNo, targetAngle, status, nextStep, ownerId, note, relationshipStatus, isClosed, remark, createdBy, createdDate, updatedBy, updatedDate);
    }

    public String getEffectivePhone() {
        return phone != null && !phone.isBlank() ? phone : phoneNo;
    }
}

