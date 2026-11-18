package com.rin.sagasia.dto.dashboard;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Account workload and overdue action count per owner")
public record OwnerWorkloadResponse(
        String owner_id,
        String owner_name,
        long account_count,
        long overdue_count
) {}

