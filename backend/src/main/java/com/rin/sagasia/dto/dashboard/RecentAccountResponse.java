package com.rin.sagasia.dto.dashboard;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Recently updated account item")
public record RecentAccountResponse(
        String id,
        String name,
        String country,
        String tier,
        String deal_side,
        String owner_id,
        String owner_name,
        String category,
        String updated_at
) {}

