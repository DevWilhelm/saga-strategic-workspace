package com.rin.sagasia.dto;

import com.rin.sagasia.enums.AccountStatus;
import com.rin.sagasia.enums.DealSide;
import com.rin.sagasia.enums.Tier;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

import java.time.LocalDate;
import java.util.UUID;

@Schema(description = "Request payload for updating an account")
public record UpdateAccountRequest(
        @Schema(description = "Account / Company name", example = "Acme Holdings Group")
        @NotBlank(message = "Name is required")
        String name,

        @Schema(description = "Business line", example = "Fintech & Payments")
        String businessLine,

        @Schema(description = "Country", example = "Singapore")
        String country,

        @Schema(description = "Website URL", example = "https://acmegroup.com")
        String websiteUrl,

        @Schema(description = "Category UUID", example = "a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d")
        UUID categoryId,

        @Schema(description = "Sub-category UUID", example = "b1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d")
        UUID subCategoryId,

        @Schema(description = "Account Tier", example = "TIER_1")
        Tier tier,

        @Schema(description = "Account Owner (User) UUID", example = "c1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d")
        UUID ownerId,

        @Schema(description = "Account Status", example = "ACTIVE")
        AccountStatus status,

        @Schema(description = "Deal Side", example = "BUY_SIDE")
        DealSide dealSide,

        @Schema(description = "Service UUID", example = "d1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d")
        UUID serviceId,

        @Schema(description = "Source reference", example = "REF-2026-001")
        String sourceRef,

        @Schema(description = "Contact mapping ID", example = "1002")
        Long contactMapping,

        @Schema(description = "Fund info", example = "Series B ($20M)")
        String fundInfo,

        @Schema(description = "Internal notes", example = "Updated partner notes")
        String note,

        @Schema(description = "Updated by User UUID", example = "c1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d")
        UUID updatedBy,

        @Schema(description = "Updated date", example = "2026-10-24")
        LocalDate updatedDate,

        @Schema(description = "Service (business line) UUID. Preferred over the businessLine name.", example = "c1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d")
        UUID businessLineId,

        @Schema(description = "Account stage: PRELIMINARY or INTERVIEWED", example = "PRELIMINARY")
        String stage
) {
    /** The original fields, without businessLineId and stage (kept for existing callers). */
    public UpdateAccountRequest(String name, String businessLine, String country, String websiteUrl, UUID categoryId, UUID subCategoryId, Tier tier, UUID ownerId, AccountStatus status, DealSide dealSide, UUID serviceId, String sourceRef, Long contactMapping, String fundInfo, String note,
            UUID updatedBy, LocalDate updatedDate) {
        this(name, businessLine, country, websiteUrl, categoryId, subCategoryId, tier, ownerId, status, dealSide, serviceId, sourceRef, contactMapping, fundInfo, note, updatedBy, updatedDate, null, null);
    }
}

