package com.rin.sagasia.service;

import com.rin.sagasia.dto.work.WorkProjectRequest;
import com.rin.sagasia.dto.work.WorkProjectResponse;
import com.rin.sagasia.security.UserPrincipal;

import java.util.List;
import java.util.UUID;

/** Work Plan projects (SPEC.md, 12.2 W13–W14). */
public interface WorkProjectService {

    List<WorkProjectResponse> list(UserPrincipal actor);

    WorkProjectResponse get(UUID id, UserPrincipal actor);

    WorkProjectResponse create(WorkProjectRequest request, UserPrincipal actor);

    WorkProjectResponse update(UUID id, WorkProjectRequest request, UserPrincipal actor);
}
