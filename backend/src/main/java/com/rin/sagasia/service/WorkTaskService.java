package com.rin.sagasia.service;

import com.rin.sagasia.dto.work.*;
import com.rin.sagasia.enums.WorkTaskStatus;
import com.rin.sagasia.security.UserPrincipal;
import org.springframework.data.domain.Page;

import java.util.List;
import java.util.UUID;

/** Work Plan tasks (SPEC.md, 12.2 W7, W15–W16). */
public interface WorkTaskService {

    /** due: overdue, today, week or none. sort: due (default), updated, created. */
    Page<WorkTaskResponse> search(String q, boolean mine, UUID assigneeId, UUID reviewerId, UUID projectId,
                                  List<WorkTaskStatus> statuses, String due, Boolean urgent,
                                  int page, int size, String sort, UserPrincipal actor);

    WorkTaskDetailResponse get(UUID id, UserPrincipal actor);

    WorkTaskResponse create(WorkTaskRequest request, UserPrincipal actor);

    WorkTaskResponse update(UUID id, WorkTaskRequest request, UserPrincipal actor);

    WorkTaskResponse setStatus(UUID id, WorkTaskStatus status, UserPrincipal actor);

    void delete(UUID id, UserPrincipal actor);

    TaskCountResponse count(UserPrincipal actor);
}
