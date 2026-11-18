package com.rin.sagasia.dto.dashboard;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Priority outreach contact for executive attention")
public record PriorityContactResponse(
        String id,
        String name,
        String company_id,
        String tier,
        String relationship_status,
        String next_step,
        boolean is_closed,
        String title,
        String email,
        String company_name
) {}

