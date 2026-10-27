package com.rin.sagasia.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;

@Schema(description = "Account note response")
public record AccountNoteResponse(
        String id,
        String accountId,
        String authorName,
        LocalDate createdDate,
        String text
) {}

