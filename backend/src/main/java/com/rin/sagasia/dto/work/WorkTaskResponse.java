package com.rin.sagasia.dto.work;

import com.rin.sagasia.enums.WorkTaskStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record WorkTaskResponse(UUID id, String title, String notes, ProjectRef project, PersonRef assignee,
                               PersonRef reviewer, PersonRef createdBy, LocalDate dueDate, WorkTaskStatus status,
                               boolean urgent, Instant doneAt, Instant createdAt, Instant updatedAt,
                               boolean overdue, boolean canEdit, boolean canDelete) {
}
