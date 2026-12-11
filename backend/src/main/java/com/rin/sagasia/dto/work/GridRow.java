package com.rin.sagasia.dto.work;

import java.util.List;

/** Cells only for the days that have an update or leave. */
public record GridRow(PersonRef person, List<GridCell> cells) {
}
