package com.rin.sagasia.dto;

import com.rin.sagasia.enums.AccountStatus;
import com.rin.sagasia.enums.DealSide;
import com.rin.sagasia.enums.Tier;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Schema(description = "Account details response")
public record AccountResponse(
        @Schema(description = "Account UUID", example = "a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d")
        UUID id,

        @Schema(description = "Account name", example = "Acme Holdings Ltd")
        String name,

        @Schema(description = "Service (business line): id, name and whether it uses a deal side. "
                + "The name alone (id null) for old accounts saved before Services had ids.")
        BusinessLineOptionResponse businessLine,

        @Schema(description = "Country", example = "Singapore")
        String country,

        @Schema(description = "Website URL", example = "https://acmeholdings.com")
        String websiteUrl,

        @Schema(description = "Category UUID")
        UUID categoryId,

        @Schema(description = "Category name")
        String categoryName,

        @Schema(description = "Sub-category UUID")
        UUID subCategoryId,

        @Schema(description = "Sub-category name")
        String subCategoryName,

        @Schema(description = "Account tier", example = "TIER_1")
        Tier tier,

        @Schema(description = "Owner User UUID")
        UUID ownerId,

        @Schema(description = "Owner User name")
        String ownerName,

        @Schema(description = "Account status", example = "ACTIVE")
        AccountStatus status,

        @Schema(description = "Deal side", example = "BUY_SIDE")
        DealSide dealSide,

        @Schema(description = "Service UUID")
        UUID serviceId,

        @Schema(description = "Service name")
        String serviceName,

        @Schema(description = "Source reference", example = "REF-2026-001")
        String sourceRef,

        @Schema(description = "Contact mapping ID", example = "1002")
        Long contactMapping,

        @Schema(description = "Fund info", example = "Series B ($15M)")
        String fundInfo,

        @Schema(description = "Internal notes")
        String note,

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

        @Schema(description = "Entity creation timestamp")
        Instant createdAt,

        @Schema(description = "Entity last update timestamp")
        Instant updatedAt,

        @Schema(description = "Associated contact count", example = "2")
        Integer contactCount,

        @Schema(description = "Account note count", example = "1")
        Integer noteCount,

        @Schema(description = "Associated active deal count", example = "0")
        Integer dealCount,

        @Schema(description = "Earliest upcoming follow-up date", example = "2026-04-15")
        LocalDate nextFollowUpDate,

        @Schema(description = "Next scheduled action details")
        NextActionInfo nextAction,

        @Schema(description = "Service (business line) UUID")
        UUID businessLineId,

        @Schema(description = "Account stage: PRELIMINARY or INTERVIEWED", example = "INTERVIEWED")
        String stage
) {
    public AccountResponse(
            UUID id,
            String name,
            BusinessLineOptionResponse businessLine,
            String country,
            String websiteUrl,
            UUID categoryId,
            String categoryName,
            UUID subCategoryId,
            String subCategoryName,
            Tier tier,
            UUID ownerId,
            String ownerName,
            AccountStatus status,
            DealSide dealSide,
            UUID serviceId,
            String serviceName,
            String sourceRef,
            Long contactMapping,
            String fundInfo,
            String note,
            UUID createdBy,
            String createdByName,
            LocalDate createdDate,
            UUID updatedBy,
            String updatedByName,
            LocalDate updatedDate,
            Instant createdAt,
            Instant updatedAt
    ) {
        this(id, name, businessLine, country, websiteUrl, categoryId, categoryName, subCategoryId, subCategoryName,
                tier, ownerId, ownerName, status, dealSide, serviceId, serviceName, sourceRef, contactMapping,
                fundInfo, note, createdBy, createdByName, createdDate, updatedBy, updatedByName, updatedDate,
                createdAt, updatedAt, 0, 0, 0, null, null, null, null);
    }
}
