package com.rin.sagasia.controller;

import com.rin.sagasia.dto.CreateServiceRequest;
import com.rin.sagasia.dto.LookupOptionResponse;
import com.rin.sagasia.dto.ServiceResponse;
import com.rin.sagasia.dto.StatusUpdateRequest;
import com.rin.sagasia.dto.UpdateServiceRequest;
import com.rin.sagasia.enums.CommonStatus;
import com.rin.sagasia.service.ServiceEntityService;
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
@RequestMapping("/api/services")
@RequiredArgsConstructor
@Tag(name = "Service Management", description = "CRUD operations for CRM services")
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
public class ServiceController {

    private final ServiceEntityService serviceEntityService;

    @GetMapping("/options")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Get service options", description = "Returns active services for dropdowns.")
    public ResponseEntity<List<LookupOptionResponse>> getServiceOptions() {
        return ResponseEntity.ok(serviceEntityService.getServiceOptions());
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Update service status", description = "Activate or deactivate a service.")
    public ResponseEntity<ServiceResponse> updateServiceStatus(
            @PathVariable UUID id,
            @Valid @RequestBody StatusUpdateRequest request) {
        return ResponseEntity.ok(serviceEntityService.updateServiceStatus(id, request.status()));
    }

    @PostMapping
    @Operation(summary = "Create service", description = "Creates a new CRM service.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Service created successfully"),
            @ApiResponse(responseCode = "400", description = "Validation failed or duplicate name"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden")
    })
    public ResponseEntity<ServiceResponse> createService(@Valid @RequestBody CreateServiceRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(serviceEntityService.createService(request));
    }

    @GetMapping
    @Operation(summary = "List services", description = "Returns a paginated list of all services.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Services retrieved successfully"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden")
    })
    public ResponseEntity<Page<ServiceResponse>> getAllServices(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) CommonStatus status,
            @Parameter(description = "Pagination parameters")
            @PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(serviceEntityService.getAllServices(q, status, pageable));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get service by ID", description = "Retrieve a single service by UUID.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Service retrieved successfully"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden"),
            @ApiResponse(responseCode = "404", description = "Service not found")
    })
    public ResponseEntity<ServiceResponse> getServiceById(
            @Parameter(description = "Service UUID", required = true)
            @PathVariable UUID id) {
        return ResponseEntity.ok(serviceEntityService.getServiceById(id));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update service", description = "Update an existing service.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Service updated successfully"),
            @ApiResponse(responseCode = "400", description = "Validation failed"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden"),
            @ApiResponse(responseCode = "404", description = "Service not found")
    })
    public ResponseEntity<ServiceResponse> updateService(
            @Parameter(description = "Service UUID", required = true)
            @PathVariable UUID id,
            @Valid @RequestBody UpdateServiceRequest request) {
        return ResponseEntity.ok(serviceEntityService.updateService(id, request));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete service", description = "Permanently deletes a service by UUID.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "Service deleted successfully"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden"),
            @ApiResponse(responseCode = "404", description = "Service not found")
    })
    public ResponseEntity<Void> deleteService(
            @Parameter(description = "Service UUID", required = true)
            @PathVariable UUID id) {
        serviceEntityService.deleteService(id);
        return ResponseEntity.noContent().build();
    }
}

