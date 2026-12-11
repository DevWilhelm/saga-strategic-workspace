package com.rin.sagasia.dto.work;

import com.rin.sagasia.enums.WorkTaskStatus;

import java.util.UUID;

public record UpdateLine(UUID id, String text, ProjectRef project, UUID taskId, String taskTitle, WorkTaskStatus taskStatus) {
}
