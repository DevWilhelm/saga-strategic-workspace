package com.rin.sagasia.dto;

import com.rin.sagasia.enums.Currency;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Schema(description = "Request payload for updating an opportunity (excluding stage)")
public record UpdateOpportunityRequest(
        @Size(max = 200, message = "Keep the name to 200 characters or fewer.")
        String name,

        UUID serviceId,

        Currency currency,

        @DecimalMin(value = "0.01", message = "Enter an estimated value above zero.")
        BigDecimal estimatedValue,

        LocalDate expectedCloseDate,

        @Min(value = 0, message = "Enter a whole number from 0 to 100, or leave it empty.")
        @Max(value = 100, message = "Enter a whole number from 0 to 100, or leave it empty.")
        Integer probability,

        UUID ownerId,

        @Size(max = 2000, message = "Keep the note to 2000 characters or fewer.")
        String note
) {}

