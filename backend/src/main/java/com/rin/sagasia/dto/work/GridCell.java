package com.rin.sagasia.dto.work;

import java.time.LocalDate;
import java.util.List;

public record GridCell(LocalDate date, List<UpdateLine> done, List<UpdateLine> next, String blockers, LeaveNote leave) {
}
