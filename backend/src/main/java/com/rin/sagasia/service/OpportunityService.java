package com.rin.sagasia.service;

import com.rin.sagasia.dto.ChangeStageRequest;
import com.rin.sagasia.dto.CreateOpportunityRequest;
import com.rin.sagasia.dto.OpportunityResponse;
import com.rin.sagasia.dto.PipelineBoardResponse;
import com.rin.sagasia.dto.PipelineSummaryResponse;
import com.rin.sagasia.dto.StageHistoryResponse;
import com.rin.sagasia.dto.UpdateOpportunityRequest;
import com.rin.sagasia.enums.OpportunityStage;
import com.rin.sagasia.enums.PipelineKind;
import com.rin.sagasia.security.UserPrincipal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.UUID;

public interface OpportunityService {
    Page<OpportunityResponse> getOpportunities(
            PipelineKind pipeline,
            String q,
            OpportunityStage stage,
            String ownerId,
            UUID businessLineId,
            UUID serviceId,
            UUID accountId,
            UUID contactId,
            Integer closedWithinDays,
            Pageable pageable,
            UserPrincipal principal
    );

    PipelineBoardResponse getBoard(
            PipelineKind pipeline,
            String q,
            String ownerId,
            UUID businessLineId,
            UUID serviceId,
            UUID accountId,
            UUID contactId,
            Integer closedWithinDays,
            UserPrincipal principal
    );

    PipelineSummaryResponse getSummary(
            PipelineKind pipeline,
            String q,
            String ownerId,
            UUID businessLineId,
            UUID serviceId,
            UUID accountId,
            UUID contactId,
            Integer closedWithinDays,
            UserPrincipal principal
    );

    OpportunityResponse getOpportunityById(UUID id);

    OpportunityResponse createOpportunity(CreateOpportunityRequest request, UserPrincipal principal);

    OpportunityResponse updateOpportunity(UUID id, UpdateOpportunityRequest request, UserPrincipal principal);

    OpportunityResponse changeStage(UUID id, ChangeStageRequest request, UserPrincipal principal);

    List<StageHistoryResponse> getHistory(UUID id);

    void deleteOpportunity(UUID id, UserPrincipal principal);
}
