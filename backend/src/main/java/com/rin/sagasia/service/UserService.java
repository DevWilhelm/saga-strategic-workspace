package com.rin.sagasia.service;

import com.rin.sagasia.dto.ChangePasswordRequest;
import com.rin.sagasia.dto.CreateUserRequest;
import com.rin.sagasia.dto.PhotoResponse;
import com.rin.sagasia.dto.UpdateProfileRequest;
import com.rin.sagasia.dto.UpdateUserRequest;
import com.rin.sagasia.dto.UserOptionResponse;
import com.rin.sagasia.dto.UserResponse;
import com.rin.sagasia.enums.Role;
import com.rin.sagasia.enums.UserStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;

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

    UserResponse updateProfile(UUID userId, UpdateProfileRequest request);
    void changePassword(UUID userId, ChangePasswordRequest request);
    PhotoResponse updatePhoto(UUID userId, String photoUrl, MultipartFile file);
    void deletePhoto(UUID userId);
}
