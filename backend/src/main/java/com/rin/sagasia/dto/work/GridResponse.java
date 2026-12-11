package com.rin.sagasia.dto.work;

import java.time.LocalDate;
import java.util.List;

public record GridResponse(LocalDate from, LocalDate to, List<GridDay> days, List<GridRow> rows) {
}
