package com.rin.sagasia.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.Map;

@Schema(description = "Account lookups response for forms and filter dropdowns")
public record AccountLookupsResponse(
        List<String> businessLines,
        List<LookupOptionResponse> categories,
        List<SubCategoryOptionResponse> subCategories,
        List<LookupOptionResponse> services,
        List<Map<String, Object>> owners,
        List<String> tiers,
        List<String> dealSides,
        List<String> countries,
        List<String> statuses
) {}

