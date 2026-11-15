package com.rin.sagasia.controller;

import com.rin.sagasia.dto.BusinessLineOptionResponse;
import com.rin.sagasia.dto.BusinessLineResponse;
import com.rin.sagasia.dto.CreateBusinessLineRequest;
import com.rin.sagasia.dto.PaginatedBusinessLinesResponse;
import com.rin.sagasia.dto.StatusUpdateRequest;
import com.rin.sagasia.dto.UpdateBusinessLineRequest;
import com.rin.sagasia.security.UserPrincipal;
import com.rin.sagasia.service.BusinessLineService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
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

@RestController
@RequestMapping("/api/business-lines")
@RequiredArgsConstructor
@Tag(name = "Business Line Management", description = "CRUD and active lookups for master business lines")
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
public class BusinessLineController {

    private final BusinessLineService businessLineService;

    @GetMapping
    @Operation(summary = "List business lines", description = "Returns a paginated list of business lines with search, status, and deal-side filters.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Business lines retrieved successfully"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden - Requires ADMIN or SUPER_ADMIN role")
    })
    public ResponseEntity<PaginatedBusinessLinesResponse> getBusinessLines(
            @Parameter(description = "Search query matching name or description")
            @RequestParam(required = false) String q,
            @Parameter(description = "Status filter (ACTIVE or INACTIVE)")
            @RequestParam(required = false) String status,
            @Parameter(description = "Deal-side filter (true, false, ENABLED, DISABLED)")
            @RequestParam(required = false) String hasDealSide,
            @Parameter(description = "Page number (0-indexed)")
            @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Page size")
            @RequestParam(defaultValue = "10") int size,
            @Parameter(description = "Sort expression (e.g. name,asc, updatedDate,desc, accountCount,desc)")
            @RequestParam(defaultValue = "name,asc") String sort
    ) {
        return ResponseEntity.ok(businessLineService.getBusinessLines(q, status, hasDealSide, page, size, sort));
    }

    @GetMapping("/options")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Get active business line options", description = "Returns active business lines for dropdown selectors. Accessible by all authenticated roles.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Active options retrieved successfully"),
            @ApiResponse(responseCode = "401", description = "Unauthorized")
    })
    public ResponseEntity<List<BusinessLineOptionResponse>> getBusinessLineOptions() {
        return ResponseEntity.ok(businessLineService.getBusinessLineOptions());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get business line by ID", description = "Returns business line detail with linked account count.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Business line retrieved successfully"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden"),
            @ApiResponse(responseCode = "404", description = "Business line not found")
    })
    public ResponseEntity<BusinessLineResponse> getBusinessLineById(
            @Parameter(description = "Business line UUID or identifier", required = true)
            @PathVariable String id
    ) {
        return ResponseEntity.ok(businessLineService.getBusinessLineById(id));
    }

    @PostMapping
    @Operation(summary = "Create business line", description = "Creates a new business line master entity.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Business line created successfully"),
            @ApiResponse(responseCode = "400", description = "Validation failed"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden"),
            @ApiResponse(responseCode = "409", description = "Duplicate name conflict")
    })
    public ResponseEntity<BusinessLineResponse> createBusinessLine(
            @Valid @RequestBody CreateBusinessLineRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(businessLineService.createBusinessLine(request, principal));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update business line", description = "Updates an existing business line. If deal-side is disabled on lines with active accounts, confirmation is required.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Business line updated successfully"),
            @ApiResponse(responseCode = "400", description = "Validation failed"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden"),
            @ApiResponse(responseCode = "404", description = "Business line not found"),
            @ApiResponse(responseCode = "409", description = "Conflict (duplicate name or deal-side disabling requires confirmation)")
    })
    public ResponseEntity<BusinessLineResponse> updateBusinessLine(
            @Parameter(description = "Business line UUID or identifier", required = true)
            @PathVariable String id,
            @Valid @RequestBody UpdateBusinessLineRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(businessLineService.updateBusinessLine(id, request, principal));
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Toggle business line status", description = "Toggles or updates the status of a business line between ACTIVE and INACTIVE.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Status updated successfully"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden"),
            @ApiResponse(responseCode = "404", description = "Business line not found")
    })
    public ResponseEntity<BusinessLineResponse> updateBusinessLineStatus(
            @Parameter(description = "Business line UUID or identifier", required = true)
            @PathVariable String id,
            @RequestBody(required = false) StatusUpdateRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(businessLineService.updateBusinessLineStatus(
                id,
                request != null ? request.status() : null,
                principal
        ));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete business line", description = "Deletes an inactive business line with no linked accounts or deals.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "Business line deleted successfully"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden"),
            @ApiResponse(responseCode = "404", description = "Business line not found"),
            @ApiResponse(responseCode = "409", description = "Conflict - Active, in use, or used by FA Pipeline")
    })
    public ResponseEntity<Void> deleteBusinessLine(
            @Parameter(description = "Business line UUID or identifier", required = true)
            @PathVariable String id
    ) {
        businessLineService.deleteBusinessLine(id);
        return ResponseEntity.noContent().build();
    }
}

