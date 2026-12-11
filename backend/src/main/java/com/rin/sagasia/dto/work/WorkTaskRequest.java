package com.rin.sagasia.dto.work;

import com.rin.sagasia.enums.WorkTaskStatus;

import java.time.LocalDate;
import java.util.UUID;

/** Create, or replace all fields of, a task. status and urgent may be left out (To do, not urgent). */
public record WorkTaskRequest(String title, String notes, UUID projectId, UUID assigneeId, UUID reviewerId,
                              LocalDate dueDate, WorkTaskStatus status, Boolean urgent) {
}
