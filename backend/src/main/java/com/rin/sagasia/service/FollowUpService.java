package com.rin.sagasia.service;

import com.rin.sagasia.dto.CreateFollowUpRequest;
import com.rin.sagasia.dto.FollowUpResponse;
import com.rin.sagasia.dto.UpdateFollowUpRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.UUID;

public interface FollowUpService {
    FollowUpResponse createFollowUp(CreateFollowUpRequest request);
    Page<FollowUpResponse> getAllFollowUps(Pageable pageable);
    List<FollowUpResponse> getFollowUpsByContact(UUID contactId);
    List<FollowUpResponse> getFollowUpsByOwner(UUID ownerId);
    FollowUpResponse getFollowUpById(UUID id);
    FollowUpResponse updateFollowUp(UUID id, UpdateFollowUpRequest request);
    void deleteFollowUp(UUID id);
}

