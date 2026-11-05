package com.rin.sagasia.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Request payload for updating USD to THB exchange rate")
public record UpdateExchangeRateRequest(
        @NotNull(message = "Enter a rate from 1 to 1000.")
        @DecimalMin(value = "1.0", message = "Enter a rate from 1 to 1000.")
        @DecimalMax(value = "1000.0", message = "Enter a rate from 1 to 1000.")
        Double usdToThb
) {}

