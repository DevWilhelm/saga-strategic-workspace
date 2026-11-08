package com.rin.sagasia.dto;

import com.rin.sagasia.enums.Currency;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Schema(description = "Request payload for creating a pipeline opportunity")
public record CreateOpportunityRequest(
        @NotNull(message = "Choose an interviewed contact.")
        UUID contactId,

        @Schema(description = "Business Line (Service sold) UUID", example = "a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d")
        UUID businessLineId,

        @Schema(description = "Service UUID (alternative/fallback for businessLineId)", example = "b1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d")
        UUID serviceId,

        @Size(max = 200, message = "Keep the name to 200 characters or fewer.")
        String name,

        @Schema(description = "Currency (defaults to USD)")
        Currency currency,

        @NotNull(message = "Enter an estimated value above zero.")
        @DecimalMin(value = "0.01", message = "Enter an estimated value above zero.")
        BigDecimal estimatedValue,

        @NotNull(message = "Choose an expected close date.")
        LocalDate expectedCloseDate,

        @Min(value = 0, message = "Enter a whole number from 0 to 100, or leave it empty.")
        @Max(value = 100, message = "Enter a whole number from 0 to 100, or leave it empty.")
        Integer probability,

        UUID ownerId,

        @Size(max = 2000, message = "Keep the note to 2000 characters or fewer.")
        String note,

        Boolean allowDuplicate
) {
    public CreateOpportunityRequest(
            UUID contactId,
            UUID serviceId,
            String name,
            Currency currency,
            BigDecimal estimatedValue,
            LocalDate expectedCloseDate,
            Integer probability,
            UUID ownerId,
            String note,
            Boolean allowDuplicate
    ) {
        this(contactId, null, serviceId, name, currency, estimatedValue, expectedCloseDate, probability, ownerId, note, allowDuplicate);
    }

    public CreateOpportunityRequest(
            UUID contactId,
            UUID businessLineId,
            String name,
            BigDecimal estimatedValue,
            LocalDate expectedCloseDate,
            Integer probability,
            UUID ownerId,
            String note,
            Boolean allowDuplicate
    ) {
        this(contactId, businessLineId, null, name, null, estimatedValue, expectedCloseDate, probability, ownerId, note, allowDuplicate);
    }

    public UUID resolvedBusinessLineId() {
        return businessLineId != null ? businessLineId : serviceId;
    }
}

