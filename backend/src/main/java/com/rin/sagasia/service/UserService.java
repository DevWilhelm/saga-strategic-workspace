package com.rin.sagasia.service;

import com.rin.sagasia.dto.CreateUserRequest;
import com.rin.sagasia.dto.UpdateUserRequest;
import com.rin.sagasia.dto.UserOptionResponse;
import com.rin.sagasia.dto.UserResponse;
import com.rin.sagasia.enums.Role;
import com.rin.sagasia.enums.UserStatus;
import com.rin.sagasia.security.UserPrincipal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.UUID;

public interface UserService {
    UserResponse createUser(CreateUserRequest request, UserPrincipal actor);
    Page<UserResponse> getAllUsers(Pageable pageable);
    Page<UserResponse> getAllUsers(String q, Role role, UserStatus status, UUID managerId, Boolean crmAccess, Pageable pageable, UserPrincipal actor);
    List<UserResponse> getAllUsers();
    /** Active users. Leave-only users are left out unless includeLeaveOnly (CRM owner lists vs. leave approver pickers). */
    List<UserOptionResponse> getUserOptions(boolean includeLeaveOnly);
    UserResponse getUserById(UUID id);
    UserResponse updateUser(UUID id, UpdateUserRequest request, UserPrincipal actor);
    UserResponse updateUserStatus(UUID id, UserStatus status, UserPrincipal actor);
    void resetPassword(UUID id, String newPassword, UserPrincipal actor);
    void deleteUser(UUID id, UserPrincipal actor);
}

