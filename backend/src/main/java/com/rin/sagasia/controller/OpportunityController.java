package com.rin.sagasia.controller;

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
import com.rin.sagasia.service.OpportunityService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/opportunities")
@RequiredArgsConstructor
@Tag(name = "Pipeline Deals (Opportunities)", description = "APIs for managing CRM transaction pipeline deals")
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("hasAnyRole('MEMBER', 'ADMIN', 'SUPER_ADMIN')")
public class OpportunityController {

    private final OpportunityService opportunityService;

    @GetMapping
    @Operation(summary = "List opportunities", description = "Retrieves a paginated list of pipeline deals with filtering and sorting.")
    public ResponseEntity<Page<OpportunityResponse>> getOpportunities(
            @RequestParam(required = false) PipelineKind pipeline,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) OpportunityStage stage,
            @RequestParam(required = false) String ownerId,
            @RequestParam(required = false) UUID businessLineId,
            @RequestParam(required = false) UUID serviceId,
            @RequestParam(required = false) UUID accountId,
            @RequestParam(required = false) UUID contactId,
            @RequestParam(required = false) Integer closedWithinDays,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String sort,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        Sort sortObj = Sort.unsorted();
        if (sort != null && !sort.isBlank()) {
            String[] parts = sort.split(",");
            String property = parts[0].trim();
            Sort.Direction direction = (parts.length > 1 && parts[1].trim().equalsIgnoreCase("desc"))
                    ? Sort.Direction.DESC
                    : Sort.Direction.ASC;
            sortObj = Sort.by(direction, property);
        }

        Pageable pageable = PageRequest.of(page, size, sortObj);
        return ResponseEntity.ok(opportunityService.getOpportunities(
                pipeline, q, stage, ownerId, businessLineId, serviceId, accountId, contactId, closedWithinDays, pageable, principal
        ));
    }

    @GetMapping("/board")
    @Operation(summary = "Get pipeline Kanban board", description = "Returns column breakdown and deals for the visual Pipeline board.")
    public ResponseEntity<PipelineBoardResponse> getBoard(
            @RequestParam(required = false) PipelineKind pipeline,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String ownerId,
            @RequestParam(required = false) UUID businessLineId,
            @RequestParam(required = false) UUID serviceId,
            @RequestParam(required = false) UUID accountId,
            @RequestParam(required = false) UUID contactId,
            @RequestParam(required = false) Integer closedWithinDays,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(opportunityService.getBoard(
                pipeline, q, ownerId, businessLineId, serviceId, accountId, contactId, closedWithinDays, principal
        ));
    }

    @GetMapping("/summary")
    @Operation(summary = "Get pipeline summary strip", description = "Calculates aggregate pipeline metrics, win rate, and total deal valuations.")
    public ResponseEntity<PipelineSummaryResponse> getSummary(
            @RequestParam(required = false) PipelineKind pipeline,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String ownerId,
            @RequestParam(required = false) UUID businessLineId,
            @RequestParam(required = false) UUID serviceId,
            @RequestParam(required = false) UUID accountId,
            @RequestParam(required = false) UUID contactId,
            @RequestParam(required = false) Integer closedWithinDays,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(opportunityService.getSummary(
                pipeline, q, ownerId, businessLineId, serviceId, accountId, contactId, closedWithinDays, principal
        ));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get opportunity by ID", description = "Retrieves details for a single pipeline deal by its UUID.")
    public ResponseEntity<OpportunityResponse> getOpportunityById(@PathVariable UUID id) {
        return ResponseEntity.ok(opportunityService.getOpportunityById(id));
    }

    @PostMapping
    @Operation(summary = "Create opportunity", description = "Creates a new deal for an interviewed contact and service.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Opportunity created"),
            @ApiResponse(responseCode = "400", description = "Validation error"),
            @ApiResponse(responseCode = "403", description = "Forbidden (not manager or non-admin assigning other owner)"),
            @ApiResponse(responseCode = "409", description = "Conflict: duplicate deal for account and service"),
            @ApiResponse(responseCode = "422", description = "Business rule: contact not interviewed, or contact/account inactive")
    })
    public ResponseEntity<OpportunityResponse> createOpportunity(
            @Valid @RequestBody CreateOpportunityRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(opportunityService.createOpportunity(request, principal));
    }

    @PatchMapping("/{id}")
    @Operation(summary = "Update opportunity details", description = "Updates deal metadata (except stage). Locked for Won/Lost deals except note.")
    public ResponseEntity<OpportunityResponse> updateOpportunity(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateOpportunityRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(opportunityService.updateOpportunity(id, request, principal));
    }

    @PostMapping("/{id}/stage")
    @Operation(summary = "Change opportunity stage", description = "Transitions deal stage with stage-specific rules (Won finalValue, Lost lostReason).")
    public ResponseEntity<OpportunityResponse> changeStage(
            @PathVariable UUID id,
            @Valid @RequestBody ChangeStageRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(opportunityService.changeStage(id, request, principal));
    }

    @GetMapping("/{id}/history")
    @Operation(summary = "Get stage change history", description = "Lists historical stage transitions for this deal.")
    public ResponseEntity<List<StageHistoryResponse>> getHistory(@PathVariable UUID id) {
        return ResponseEntity.ok(opportunityService.getHistory(id));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete opportunity", description = "Deletes a deal and its transition history.")
    public ResponseEntity<Void> deleteOpportunity(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        opportunityService.deleteOpportunity(id, principal);
        return ResponseEntity.noContent().build();
    }
}
