package com.rin.sagasia.dto.leave;

import java.time.LocalDate;
import java.util.UUID;

public record PublicHolidayResponse(UUID id, LocalDate date, String name) {
}
