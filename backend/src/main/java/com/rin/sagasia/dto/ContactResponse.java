package com.rin.sagasia.dto;

import com.rin.sagasia.enums.ContactStatus;
import com.rin.sagasia.enums.RelationshipStatus;
import com.rin.sagasia.enums.Tier;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Schema(description = "Contact details response")
public record ContactResponse(
        @Schema(description = "Contact UUID", example = "a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d")
        UUID id,

        @Schema(description = "Full name", example = "John Smith")
        String name,

        @Schema(description = "Company UUID")
        UUID companyId,

        @Schema(description = "Company name")
        String companyName,

        @Schema(description = "Target role", example = "Managing Director")
        String targetRole,

        @Schema(description = "Persona category", example = "Decision Maker")
        String personaCategory,

        @Schema(description = "Role keyword", example = "M&A, Strategy")
        String roleKeyword,

        @Schema(description = "Tier", example = "TIER_1")
        Tier tier,

        @Schema(description = "LinkedIn search name")
        String linkedinSearchName,

        @Schema(description = "LinkedIn profile URL")
        String linkedinProfileUrl,

        @Schema(description = "Email address")
        String email,

        @Schema(description = "Phone number")
        String phone,

        @Schema(description = "Phone number (alias)")
        String phoneNo,

        @Schema(description = "Target angle")
        String targetAngle,

        @Schema(description = "Contact status", example = "ACTIVE")
        ContactStatus status,

        @Schema(description = "Next step")
        String nextStep,

        @Schema(description = "Owner User UUID")
        UUID ownerId,

        @Schema(description = "Owner User name")
        String ownerName,

        @Schema(description = "Internal note")
        String note,

        @Schema(description = "Relationship status", example = "WARM")
        RelationshipStatus relationshipStatus,

        @Schema(description = "Is closed", example = "false")
        Boolean isClosed,

        @Schema(description = "Remark")
        String remark,

        @Schema(description = "Created by User UUID")
        UUID createdBy,

        @Schema(description = "Created by User name")
        String createdByName,

        @Schema(description = "Created date")
        LocalDate createdDate,

        @Schema(description = "Updated by User UUID")
        UUID updatedBy,

        @Schema(description = "Updated by User name")
        String updatedByName,

        @Schema(description = "Updated date")
        LocalDate updatedDate,

        @Schema(description = "Creation timestamp")
        Instant createdAt,

        @Schema(description = "Last update timestamp")
        Instant updatedAt,

        @Schema(description = "Earliest upcoming follow-up date", example = "2026-04-15")
        LocalDate nextFollowUpDate,

        @Schema(description = "Outreach stage", example = "PRELIMINARY")
        String stage,

        @Schema(description = "Country where the contact is based", example = "Thailand")
        String country,

        @Schema(description = "Division or department")
        String department,

        @Schema(description = "Interview date", example = "2026-10-24")
        LocalDate interviewDate,

        @Schema(description = "Owner's user code")
        String ownerCode,

        @Schema(description = "The owner's manager (their Admin), used for team permissions")
        UUID ownerManagerId,

        @Schema(description = "Number of follow-ups on this contact, done or open", example = "3")
        Long followUpCount,

        @Schema(description = "Most recent logged contact date across the contact's follow-ups", example = "2026-04-01")
        LocalDate lastContactedDate,

        @Schema(description = "Planned action of the next open follow-up (the one due on nextFollowUpDate)", example = "Send pricing sheet")
        String nextFollowUpAction
) {
    public ContactResponse(
            UUID id,
            String name,
            UUID companyId,
            String companyName,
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
            String ownerName,
            String note,
            RelationshipStatus relationshipStatus,
            Boolean isClosed,
            String remark,
            UUID createdBy,
            String createdByName,
            LocalDate createdDate,
            UUID updatedBy,
            String updatedByName,
            LocalDate updatedDate,
            Instant createdAt,
            Instant updatedAt
    ) {
        this(id, name, companyId, companyName, targetRole, personaCategory, roleKeyword, tier,
                linkedinSearchName, linkedinProfileUrl, email, phoneNo, phoneNo, targetAngle,
                status, nextStep, ownerId, ownerName, note, relationshipStatus, isClosed, remark,
                createdBy, createdByName, createdDate, updatedBy, updatedByName, updatedDate,
                createdAt, updatedAt, null, null, null, null, null, null, null, null, null, null);
    }
}
