package com.rin.sagasia.dto.dashboard;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Stale contact needing outreach re-engagement")
public record StaleContactResponse(
        String id,
        String name,
        String company_id,
        String company_name,
        String last_contacted_date,
        long days_since_contact,
        String reason
) {}

