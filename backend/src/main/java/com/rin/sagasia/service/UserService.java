package com.rin.sagasia.service;

import com.rin.sagasia.dto.CreateUserRequest;
import com.rin.sagasia.dto.UpdateUserRequest;
import com.rin.sagasia.dto.UserOptionResponse;
import com.rin.sagasia.dto.UserResponse;
import com.rin.sagasia.enums.Role;
import com.rin.sagasia.enums.UserStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.UUID;

public interface UserService {
    UserResponse createUser(CreateUserRequest request);
    Page<UserResponse> getAllUsers(Pageable pageable);
    Page<UserResponse> getAllUsers(String q, Role role, UserStatus status, UUID managerId, Pageable pageable);
    List<UserResponse> getAllUsers();
    List<UserOptionResponse> getUserOptions();
    UserResponse getUserById(UUID id);
    UserResponse updateUser(UUID id, UpdateUserRequest request);
    UserResponse updateUserStatus(UUID id, UserStatus status, UUID currentActorId);
    void resetPassword(UUID id, String newPassword);
    void deleteUser(UUID id);
}

