package com.rin.sagasia.dto.work;

import com.rin.sagasia.enums.WorkProjectStatus;
import com.rin.sagasia.enums.WorkTaskStatus;

import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

/** accountId and accountName are left out (null) for leave-only users. */
public record WorkProjectResponse(UUID id, String name, String code, String clientName, UUID accountId, String accountName,
                                  WorkProjectStatus status, PersonRef lead, String description,
                                  Map<WorkTaskStatus, Long> taskCounts, long openTasks, long overdueTasks,
                                  LocalDate lastActivity, boolean canEdit) {
}
