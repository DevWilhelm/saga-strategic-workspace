package com.rin.sagasia.dto.work;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record DailyUpdateResponse(UUID id, LocalDate date, List<UpdateLine> done, List<UpdateLine> next, String blockers,
                                  boolean edited, boolean imported, Instant updatedAt) {
}
