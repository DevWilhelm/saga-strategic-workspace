package com.rin.sagasia.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;

@Schema(description = "Account contact item")
public record AccountContactResponse(
        String id,
        String companyId,
        String name,
        String targetRole,
        String tier,
        String relationshipStatus,
        String nextStep,
        LocalDate nextFollowUpDate,
        String email,
        Boolean isClosed
) {}

