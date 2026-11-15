package com.rin.sagasia.controller;

import com.rin.sagasia.dto.CreateFollowUpRequest;
import com.rin.sagasia.dto.FollowUpCountsResponse;
import com.rin.sagasia.dto.FollowUpResponse;
import com.rin.sagasia.dto.LogContactRequest;
import com.rin.sagasia.dto.MarkFollowUpDoneRequest;
import com.rin.sagasia.dto.UpdateFollowUpRequest;
import com.rin.sagasia.security.UserPrincipal;
import com.rin.sagasia.service.FollowUpService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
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
@RequestMapping("/api/follow-ups")
@RequiredArgsConstructor
@Tag(name = "Follow-Up Management", description = "CRUD operations for contact follow-up activities and schedules")
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("hasAnyRole('MEMBER', 'ADMIN', 'SUPER_ADMIN')")
public class FollowUpController {

    private final FollowUpService followUpService;

    @GetMapping("/counts")
    @Operation(summary = "Get follow-up counts", description = "Returns follow-up counts by state (overdue, today, week, upcoming, all).")
    public ResponseEntity<FollowUpCountsResponse> getFollowUpCounts(
            @RequestParam(required = false) String ownerId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(followUpService.getFollowUpCounts(ownerId, principal));
    }

    @PostMapping
    @Operation(summary = "Create follow-up", description = "Creates a new follow-up activity record.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Follow-up created successfully"),
            @ApiResponse(responseCode = "400", description = "Validation failed"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden"),
            @ApiResponse(responseCode = "404", description = "Contact not found")
    })
    public ResponseEntity<FollowUpResponse> createFollowUp(@Valid @RequestBody CreateFollowUpRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(followUpService.createFollowUp(request));
    }

    @GetMapping
    @Operation(summary = "List follow-ups", description = "Returns a paginated list of all follow-up records.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Follow-ups retrieved successfully"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden")
    })
    public ResponseEntity<Page<FollowUpResponse>> getAllFollowUps(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String ownerId,
            @RequestParam(required = false) UUID contactId,
            @Parameter(description = "Pagination parameters")
            @PageableDefault(size = 20) Pageable pageable,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(followUpService.getAllFollowUps(q, state, ownerId, contactId, pageable, principal));
    }

    @PatchMapping("/{id}/done")
    @Operation(summary = "Mark follow-up done", description = "Marks a follow-up as done with result note and optional next follow-up.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Follow-up marked as done successfully"),
            @ApiResponse(responseCode = "400", description = "Validation failed"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden"),
            @ApiResponse(responseCode = "404", description = "Follow-up not found")
    })
    public ResponseEntity<FollowUpResponse> markFollowUpDone(
            @Parameter(description = "Follow-up UUID", required = true)
            @PathVariable UUID id,
            @Valid @RequestBody MarkFollowUpDoneRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(followUpService.markFollowUpDone(id, request, principal));
    }

    @PostMapping("/{id}/log-contact")
    @Operation(summary = "Log contact and schedule next due date for a follow-up")
    public ResponseEntity<FollowUpResponse> logContact(
            @PathVariable UUID id,
            @Valid @RequestBody LogContactRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(followUpService.logContact(id, request));
    }

    @GetMapping("/by-contact/{contactId}")
    @Operation(summary = "List follow-ups by contact", description = "Returns all follow-up records associated with a contact.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Follow-ups retrieved successfully"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden")
    })
    public ResponseEntity<List<FollowUpResponse>> getFollowUpsByContact(
            @Parameter(description = "Contact UUID", required = true)
            @PathVariable UUID contactId) {
        return ResponseEntity.ok(followUpService.getFollowUpsByContact(contactId));
    }

    @GetMapping("/by-owner/{ownerId}")
    @Operation(summary = "List follow-ups by owner", description = "Returns all follow-up records owned by a user.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Follow-ups retrieved successfully"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden")
    })
    public ResponseEntity<List<FollowUpResponse>> getFollowUpsByOwner(
            @Parameter(description = "Owner User UUID", required = true)
            @PathVariable UUID ownerId) {
        return ResponseEntity.ok(followUpService.getFollowUpsByOwner(ownerId));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get follow-up by ID", description = "Retrieve a single follow-up by UUID.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Follow-up retrieved successfully"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden"),
            @ApiResponse(responseCode = "404", description = "Follow-up not found")
    })
    public ResponseEntity<FollowUpResponse> getFollowUpById(
            @Parameter(description = "Follow-up UUID", required = true)
            @PathVariable UUID id) {
        return ResponseEntity.ok(followUpService.getFollowUpById(id));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update follow-up", description = "Update an existing follow-up record.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Follow-up updated successfully"),
            @ApiResponse(responseCode = "400", description = "Validation failed"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden"),
            @ApiResponse(responseCode = "404", description = "Follow-up not found")
    })
    public ResponseEntity<FollowUpResponse> updateFollowUp(
            @Parameter(description = "Follow-up UUID", required = true)
            @PathVariable UUID id,
            @Valid @RequestBody UpdateFollowUpRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(followUpService.updateFollowUp(id, request, principal));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete follow-up", description = "Permanently deletes a follow-up record. The owner, their manager (ADMIN), or SUPER_ADMIN may delete.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "Follow-up deleted successfully"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden"),
            @ApiResponse(responseCode = "404", description = "Follow-up not found")
    })
    public ResponseEntity<Void> deleteFollowUp(
            @Parameter(description = "Follow-up UUID", required = true)
            @PathVariable UUID id,
            @AuthenticationPrincipal UserPrincipal principal) {
        followUpService.deleteFollowUp(id, principal);
        return ResponseEntity.noContent().build();
    }
}

