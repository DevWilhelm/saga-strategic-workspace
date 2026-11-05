package com.rin.sagasia.dto.dashboard;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Dashboard filter dropdown choices")
public record DashboardFilterOptionsResponse(
        List<String> businessLines,
        List<OwnerOptionResponse> owners,
        List<String> tiers,
        List<String> dealSides,
        List<String> countries
) {}

