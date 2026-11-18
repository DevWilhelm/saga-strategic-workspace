package com.rin.sagasia.dto;

import com.rin.sagasia.enums.ContactStatus;
import com.rin.sagasia.enums.RelationshipStatus;
import com.rin.sagasia.enums.Tier;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

@Schema(description = "Request payload for updating a contact")
public record UpdateContactRequest(
        @Schema(description = "Contact full name", example = "John Smith")
        @NotBlank(message = "Name is required")
        String name,

        @Schema(description = "Company (Account) UUID", example = "a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d")
        UUID companyId,

        @Schema(description = "Target role", example = "Chief Executive Officer")
        String targetRole,

        @Schema(description = "Persona category", example = "Key Decision Maker")
        String personaCategory,

        @Schema(description = "Role keyword", example = "Fintech, Growth")
        String roleKeyword,

        @Schema(description = "Tier", example = "TIER_1")
        Tier tier,

        @Schema(description = "LinkedIn search name", example = "john-smith-ceo")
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

        @Schema(description = "Contact status", example = "ACTIVE")
        ContactStatus status,

        @Schema(description = "Next step", example = "Send proposal")
        String nextStep,

        @Schema(description = "Owner User UUID", example = "c1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d")
        UUID ownerId,

        @Schema(description = "Internal note", example = "Very receptive to offer")
        String note,

        @Schema(description = "Relationship status", example = "HOT")
        RelationshipStatus relationshipStatus,

        @Schema(description = "Is closed", example = "false")
        Boolean isClosed,

        @Schema(description = "Remark", example = "High priority prospect")
        String remark,

        @Schema(description = "Updated by User UUID", example = "c1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d")
        UUID updatedBy,

        @Schema(description = "Updated date", example = "2026-10-24")
        LocalDate updatedDate,

        @Schema(description = "Outreach stage; left unchanged when omitted", example = "INTERVIEWED", allowableValues = {"PRELIMINARY", "INTERVIEWED"})
        @Pattern(regexp = "(?i)PRELIMINARY|INTERVIEWED", message = "Stage must be PRELIMINARY or INTERVIEWED")
        String stage,

        @Schema(description = "Country where the contact is based", example = "Thailand")
        @Size(max = 100, message = "Country must be 100 characters or fewer")
        String country,

        @Schema(description = "Division or department", example = "Corporate Strategy & M&A")
        @Size(max = 150, message = "Department must be 150 characters or fewer")
        String department,

        @Schema(description = "Interview date", example = "2026-10-24")
        LocalDate interviewDate
) {
    /** The shape before stage, country, department and interview date were stored. */
    public UpdateContactRequest(
            String name,
            UUID companyId,
            String targetRole,
            String personaCategory,
            String roleKeyword,
            Tier tier,
            String linkedinSearchName,
            String linkedinProfileUrl,
            String email,
            String phone,
            String phoneNo,
            String targetAngle,
            ContactStatus status,
            String nextStep,
            UUID ownerId,
            String note,
            RelationshipStatus relationshipStatus,
            Boolean isClosed,
            String remark,
            UUID updatedBy,
            LocalDate updatedDate
    ) {
        this(name, companyId, targetRole, personaCategory, roleKeyword, tier, linkedinSearchName, linkedinProfileUrl, email, phone, phoneNo, targetAngle, status, nextStep, ownerId, note, relationshipStatus, isClosed, remark, updatedBy, updatedDate, null, null, null, null);
    }

    public UpdateContactRequest(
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
            UUID updatedBy,
            LocalDate updatedDate
    ) {
        this(name, companyId, targetRole, personaCategory, roleKeyword, tier, linkedinSearchName, linkedinProfileUrl, email, phoneNo, phoneNo, targetAngle, status, nextStep, ownerId, note, relationshipStatus, isClosed, remark, updatedBy, updatedDate, null, null, null, null);
    }

    public String getEffectivePhone() {
        return phone != null && !phone.isBlank() ? phone : phoneNo;
    }
}

