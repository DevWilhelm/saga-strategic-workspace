package com.rin.sagasia.dto.work;

import java.util.List;

/** A task and the update lines it appeared in, newest first. */
public record WorkTaskDetailResponse(WorkTaskResponse task, List<UpdateLineResult> mentions) {
}
