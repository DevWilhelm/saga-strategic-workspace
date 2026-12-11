package com.rin.sagasia.dto.leave;

import java.time.LocalDate;

public record PublicHolidayRequest(LocalDate date, String name) {
}
