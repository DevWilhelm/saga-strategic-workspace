package com.rin.sagasia.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Follow-up activity counts")
public record FollowUpCountsResponse(
        long overdue,
        long today,
        long week,
        long upcoming,
        long done,
        long all
) {
    public FollowUpCountsResponse(long overdue, long today, long week, long upcoming, long all) {
        this(overdue, today, week, upcoming, 0L, all);
    }
}

