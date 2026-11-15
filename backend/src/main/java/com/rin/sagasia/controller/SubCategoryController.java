package com.rin.sagasia.controller;

import com.rin.sagasia.dto.CreateSubCategoryRequest;
import com.rin.sagasia.dto.LookupOptionResponse;
import com.rin.sagasia.dto.StatusUpdateRequest;
import com.rin.sagasia.dto.SubCategoryResponse;
import com.rin.sagasia.dto.UpdateSubCategoryRequest;
import com.rin.sagasia.enums.CommonStatus;
import com.rin.sagasia.service.SubCategoryService;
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
@RequestMapping("/api/sub-categories")
@RequiredArgsConstructor
@Tag(name = "Sub-Category Management", description = "CRUD operations for CRM sub-categories")
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
public class SubCategoryController {

    private final SubCategoryService subCategoryService;

    @GetMapping("/options")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Get sub-category options", description = "Returns active sub-categories for dropdowns, optionally filtered by categoryId.")
    public ResponseEntity<List<LookupOptionResponse>> getSubCategoryOptions(
            @RequestParam(required = false) UUID categoryId) {
        return ResponseEntity.ok(subCategoryService.getSubCategoryOptions(categoryId));
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Update sub-category status", description = "Activate or deactivate a sub-category.")
    public ResponseEntity<SubCategoryResponse> updateSubCategoryStatus(
            @PathVariable UUID id,
            @Valid @RequestBody StatusUpdateRequest request) {
        return ResponseEntity.ok(subCategoryService.updateSubCategoryStatus(id, request.status()));
    }

    @PostMapping
    @Operation(summary = "Create sub-category", description = "Creates a new sub-category under a parent category.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Sub-category created successfully"),
            @ApiResponse(responseCode = "400", description = "Validation failed or duplicate name in category"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden"),
            @ApiResponse(responseCode = "404", description = "Parent category not found")
    })
    public ResponseEntity<SubCategoryResponse> createSubCategory(@Valid @RequestBody CreateSubCategoryRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(subCategoryService.createSubCategory(request));
    }

    @GetMapping
    @Operation(summary = "List sub-categories", description = "Returns a paginated list of sub-categories. Can optionally filter by categoryId.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Sub-categories retrieved successfully"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden")
    })
    public ResponseEntity<Page<SubCategoryResponse>> getAllSubCategories(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(required = false) CommonStatus status,
            @Parameter(description = "Pagination parameters")
            @PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(subCategoryService.getAllSubCategories(q, categoryId, status, pageable));
    }

    @GetMapping("/by-category/{categoryId}")
    @Operation(summary = "List sub-categories by category", description = "Returns all sub-categories belonging to a parent category.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Sub-categories retrieved successfully"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden")
    })
    public ResponseEntity<List<SubCategoryResponse>> getSubCategoriesByCategory(
            @Parameter(description = "Parent Category UUID", required = true)
            @PathVariable UUID categoryId) {
        return ResponseEntity.ok(subCategoryService.getSubCategoriesByCategory(categoryId));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get sub-category by ID", description = "Retrieve a single sub-category by UUID.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Sub-category retrieved successfully"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden"),
            @ApiResponse(responseCode = "404", description = "Sub-category not found")
    })
    public ResponseEntity<SubCategoryResponse> getSubCategoryById(
            @Parameter(description = "Sub-category UUID", required = true)
            @PathVariable UUID id) {
        return ResponseEntity.ok(subCategoryService.getSubCategoryById(id));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update sub-category", description = "Update an existing sub-category.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Sub-category updated successfully"),
            @ApiResponse(responseCode = "400", description = "Validation failed"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden"),
            @ApiResponse(responseCode = "404", description = "Sub-category or category not found")
    })
    public ResponseEntity<SubCategoryResponse> updateSubCategory(
            @Parameter(description = "Sub-category UUID", required = true)
            @PathVariable UUID id,
            @Valid @RequestBody UpdateSubCategoryRequest request) {
        return ResponseEntity.ok(subCategoryService.updateSubCategory(id, request));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete sub-category", description = "Permanently deletes a sub-category by UUID.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "Sub-category deleted successfully"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden"),
            @ApiResponse(responseCode = "404", description = "Sub-category not found")
    })
    public ResponseEntity<Void> deleteSubCategory(
            @Parameter(description = "Sub-category UUID", required = true)
            @PathVariable UUID id) {
        subCategoryService.deleteSubCategory(id);
        return ResponseEntity.noContent().build();
    }
}

