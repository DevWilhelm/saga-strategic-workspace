package com.rin.sagasia.service;

import com.rin.sagasia.dto.CreateFollowUpRequest;
import com.rin.sagasia.dto.FollowUpCountsResponse;
import com.rin.sagasia.dto.FollowUpResponse;
import com.rin.sagasia.dto.LogContactRequest;
import com.rin.sagasia.dto.MarkFollowUpDoneRequest;
import com.rin.sagasia.dto.UpdateFollowUpRequest;
import com.rin.sagasia.security.UserPrincipal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.UUID;

public interface FollowUpService {
    FollowUpResponse createFollowUp(CreateFollowUpRequest request);
    Page<FollowUpResponse> getAllFollowUps(Pageable pageable);
    Page<FollowUpResponse> getAllFollowUps(String q, String state, String ownerId, Pageable pageable, UserPrincipal principal);
    Page<FollowUpResponse> getAllFollowUps(String q, String state, String ownerId, UUID contactId, Pageable pageable, UserPrincipal principal);
    List<FollowUpResponse> getFollowUpsByContact(UUID contactId);
    List<FollowUpResponse> getFollowUpsByOwner(UUID ownerId);
    FollowUpCountsResponse getFollowUpCounts(String ownerId, UserPrincipal principal);
    FollowUpResponse getFollowUpById(UUID id);
    FollowUpResponse updateFollowUp(UUID id, UpdateFollowUpRequest request);
    FollowUpResponse updateFollowUp(UUID id, UpdateFollowUpRequest request, UserPrincipal principal);
    FollowUpResponse logContact(UUID id, LogContactRequest request);
    FollowUpResponse markFollowUpDone(UUID id, MarkFollowUpDoneRequest request, UserPrincipal principal);
    void deleteFollowUp(UUID id, UserPrincipal principal);
}
