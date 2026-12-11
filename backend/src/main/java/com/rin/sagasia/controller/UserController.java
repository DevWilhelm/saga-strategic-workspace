package com.rin.sagasia.controller;

import com.rin.sagasia.dto.*;
import com.rin.sagasia.enums.Role;
import com.rin.sagasia.enums.UserStatus;
import com.rin.sagasia.exception.BusinessConflictException;
import com.rin.sagasia.security.UserPrincipal;
import com.rin.sagasia.service.UserService;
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
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
@Tag(name = "User Management", description = "Admin CRUD operations for CRM user accounts")
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
public class UserController {

    private final UserService userService;

    @GetMapping("/options")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Get user options", description = "Returns active users for dropdowns.")
    public ResponseEntity<List<UserOptionResponse>> getUserOptions(
            @RequestParam(defaultValue = "false") boolean includeLeaveOnly) {
        return ResponseEntity.ok(userService.getUserOptions(includeLeaveOnly));
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Update user status", description = "Activate or deactivate a user.")
    public ResponseEntity<UserResponse> updateUserStatus(
            @PathVariable UUID id,
            @Valid @RequestBody UserStatusUpdateRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(userService.updateUserStatus(id, request.status(), principal));
    }

    @PostMapping("/{id}/reset-password")
    @Operation(summary = "Reset user password", description = "Reset password for a user.")
    public ResponseEntity<Void> resetPassword(
            @PathVariable UUID id,
            @Valid @RequestBody ResetPasswordRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        userService.resetPassword(id, request.newPassword(), principal);
        return ResponseEntity.noContent().build();
    }

    @PostMapping
    @Operation(summary = "Create user", description = "Creates a new CRM user with encoded password. Admin role required.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "User created successfully"),
            @ApiResponse(responseCode = "400", description = "Validation failed or email already registered"),
            @ApiResponse(responseCode = "401", description = "Unauthorized - Missing or invalid Bearer token"),
            @ApiResponse(responseCode = "403", description = "Forbidden - Requires ADMIN role")
    })
    public ResponseEntity<UserResponse> createUser(
            @Valid @RequestBody CreateUserRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        UserResponse response = userService.createUser(request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    @Operation(summary = "List users", description = "Returns a paginated list of all CRM users. Supports sorting and paging parameters.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Paginated list of users retrieved successfully"),
            @ApiResponse(responseCode = "401", description = "Unauthorized - Missing or invalid Bearer token"),
            @ApiResponse(responseCode = "403", description = "Forbidden - Requires ADMIN role")
    })
    public ResponseEntity<Page<UserResponse>> getAllUsers(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Role role,
            @RequestParam(required = false) UserStatus status,
            @RequestParam(required = false) UUID managerId,
            @RequestParam(required = false) Boolean crmAccess,
            @Parameter(description = "Pagination parameters (e.g. page=0, size=20, sort=createdAt,desc)")
            @PageableDefault(size = 20) Pageable pageable,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(userService.getAllUsers(q, role, status, managerId, crmAccess, pageable, principal));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get user by ID", description = "Retrieve single user profile by their UUID.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "User retrieved successfully"),
            @ApiResponse(responseCode = "401", description = "Unauthorized - Missing or invalid Bearer token"),
            @ApiResponse(responseCode = "403", description = "Forbidden - Requires ADMIN role"),
            @ApiResponse(responseCode = "404", description = "User not found with the given UUID")
    })
    public ResponseEntity<UserResponse> getUserById(
            @Parameter(description = "UUID of the user", required = true)
            @PathVariable UUID id) {
        return ResponseEntity.ok(userService.getUserById(id));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update user", description = "Update an existing user's name, display name, phone, status, role, or optionally reset password.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "User updated successfully"),
            @ApiResponse(responseCode = "400", description = "Validation failed on update request body"),
            @ApiResponse(responseCode = "401", description = "Unauthorized - Missing or invalid Bearer token"),
            @ApiResponse(responseCode = "403", description = "Forbidden - Requires ADMIN role"),
            @ApiResponse(responseCode = "404", description = "User not found with the given UUID")
    })
    public ResponseEntity<UserResponse> updateUser(
            @Parameter(description = "UUID of the user to update", required = true)
            @PathVariable UUID id,
            @Valid @RequestBody UpdateUserRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(userService.updateUser(id, request, principal));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete user", description = "Permanently deletes a CRM user by UUID. Cannot delete yourself or the Super Admin.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "User deleted successfully"),
            @ApiResponse(responseCode = "401", description = "Unauthorized - Missing or invalid Bearer token"),
            @ApiResponse(responseCode = "403", description = "Forbidden - Requires ADMIN role"),
            @ApiResponse(responseCode = "404", description = "User not found with the given UUID")
    })
    public ResponseEntity<Void> deleteUser(
            @Parameter(description = "UUID of the user to delete", required = true)
            @PathVariable UUID id,
            @AuthenticationPrincipal UserPrincipal principal) {
        if (principal != null && id.equals(principal.getId())) {
            throw new BusinessConflictException("You cannot delete your own account.");
        }
        userService.deleteUser(id, principal);
        return ResponseEntity.noContent().build();
    }
}
