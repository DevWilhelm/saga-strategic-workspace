package com.rin.sagasia.dto.work;

import com.rin.sagasia.enums.UpdateItemKind;

import java.time.LocalDate;
import java.util.UUID;

/** One update line with its day and author: search results, project timeline, task mentions. */
public record UpdateLineResult(UUID id, LocalDate date, PersonRef person, UpdateItemKind kind, String text,
                               ProjectRef project, UUID taskId, String taskTitle) {
}
