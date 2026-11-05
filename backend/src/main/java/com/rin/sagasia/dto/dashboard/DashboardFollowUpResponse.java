package com.rin.sagasia.dto.dashboard;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Dashboard follow-up item")
public record DashboardFollowUpResponse(
        String id,
        String contact_id,
        String contact_name,
        String company_id,
        String company_name,
        String action,
        String due_date,
        String last_contacted_date,
        String owner_id,
        String status_category
) {}

