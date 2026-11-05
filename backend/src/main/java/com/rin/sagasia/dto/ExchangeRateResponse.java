package com.rin.sagasia.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;

@Schema(description = "Exchange rate settings response")
public record ExchangeRateResponse(
        double usdToThb,
        String updatedByName,
        LocalDate updatedDate
) {}

