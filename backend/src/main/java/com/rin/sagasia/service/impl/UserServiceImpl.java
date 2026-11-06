package com.rin.sagasia.service.impl;

import com.rin.sagasia.dto.CreateUserRequest;
import com.rin.sagasia.dto.UpdateUserRequest;
import com.rin.sagasia.dto.UserOptionResponse;
import com.rin.sagasia.dto.UserResponse;
import com.rin.sagasia.entity.User;
import com.rin.sagasia.enums.Role;
import com.rin.sagasia.enums.UserStatus;
import com.rin.sagasia.exception.BusinessConflictException;
import com.rin.sagasia.exception.ResourceNotFoundException;
import com.rin.sagasia.repository.AccountRepository;
import com.rin.sagasia.repository.ContactRepository;
import com.rin.sagasia.repository.UserRepository;
import com.rin.sagasia.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final AccountRepository accountRepository;
    private final ContactRepository contactRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public UserResponse createUser(CreateUserRequest request) {
        if (userRepository.existsByEmail(request.email())) {
            throw new IllegalArgumentException("Email already in use: " + request.email());
        }

        User user = User.builder()
                .name(request.name().trim())
                .code(request.code())
                .displayName(request.displayName())
                .username(request.effectiveUsername())
                .email(request.email().trim())
                .phone(request.effectivePhone())
                .phoneNo(request.effectivePhone())
                .managerId(request.managerId())
                .password(passwordEncoder.encode(request.password()))
                .role(request.role() != null ? request.role() : Role.ADMIN)
                .status(request.status() != null ? request.status() : UserStatus.ACTIVE)
                .build();

        User saved = userRepository.save(user);
        return toUserResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<UserResponse> getAllUsers(Pageable pageable) {
        return userRepository.findAll(pageable).map(this::toUserResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<UserResponse> getAllUsers(String q, Role role, UserStatus status, UUID managerId, Pageable pageable) {
        List<User> all = userRepository.findAll();
        List<User> filtered = all.stream()
                .filter(u -> {
                    if (role != null && u.getRole() != role) return false;
                    if (status != null && u.getStatus() != status) return false;
                    if (managerId != null && !managerId.equals(u.getManagerId())) return false;
                    if (q != null && !q.isBlank()) {
                        String query = q.toLowerCase();
                        boolean nameMatch = u.getName() != null && u.getName().toLowerCase().contains(query);
                        boolean emailMatch = u.getEmail() != null && u.getEmail().toLowerCase().contains(query);
                        boolean usernameMatch = u.getUsername() != null && u.getUsername().toLowerCase().contains(query);
                        boolean codeMatch = u.getCode() != null && u.getCode().toLowerCase().contains(query);
                        return nameMatch || emailMatch || usernameMatch || codeMatch;
                    }
                    return true;
                })
                .toList();

        int start = (int) pageable.getOffset();
        int end = Math.min((start + pageable.getPageSize()), filtered.size());
        List<UserResponse> pageContent = (start <= end && start < filtered.size())
                ? filtered.subList(start, end).stream().map(this::toUserResponse).toList()
                : List.of();

        return new PageImpl<>(pageContent, pageable, filtered.size());
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserResponse> getAllUsers() {
        return userRepository.findAll().stream().map(this::toUserResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserOptionResponse> getUserOptions() {
        return userRepository.findByStatusOrderByNameAsc(UserStatus.ACTIVE)
                .stream()
                .map(u -> new UserOptionResponse(
                        u.getId().toString(),
                        u.getName(),
                        u.getCode() != null ? u.getCode() : (u.getName().length() >= 2 ? u.getName().substring(0, 2).toUpperCase() : u.getName().toUpperCase()),
                        u.getPhotoUrl()
                ))
                .toList();
    }

    @Override
    @Transactional
    public UserResponse updateUserStatus(UUID id, UserStatus status, UUID currentActorId) {
        if (id.equals(currentActorId) && status == UserStatus.INACTIVE) {
            throw new BusinessConflictException("You cannot deactivate your own active account.");
        }

        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));

        if (user.getRole() == Role.SUPER_ADMIN && status == UserStatus.INACTIVE) {
            throw new BusinessConflictException("The Super Admin account cannot be deactivated or demoted.");
        }

        user.setStatus(status);
        return toUserResponse(userRepository.save(user));
    }

    @Override
    @Transactional
    public void resetPassword(UUID id, String newPassword) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getUserById(UUID id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));
        return toUserResponse(user);
    }

    @Override
    @Transactional
    public UserResponse updateUser(UUID id, UpdateUserRequest request) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));

        user.setName(request.name().trim());
        user.setCode(request.code());
        if (request.displayName() != null) {
            user.setDisplayName(request.displayName());
        }
        if (request.effectiveUsername() != null) {
            user.setUsername(request.effectiveUsername());
        }
        if (request.email() != null && !request.email().isBlank()) {
            String newEmail = request.email().trim();
            if (!newEmail.equalsIgnoreCase(user.getEmail()) && userRepository.existsByEmail(newEmail)) {
                throw new BusinessConflictException("Email already in use: " + newEmail);
            }
            user.setEmail(newEmail);
        }
        if (request.effectivePhone() != null) {
            user.setPhone(request.effectivePhone());
            user.setPhoneNo(request.effectivePhone());
        }
        if (request.managerId() != null) {
            user.setManagerId(request.managerId());
        }

        if (user.getRole() == Role.SUPER_ADMIN) {
            if (request.role() != null && request.role() != Role.SUPER_ADMIN) {
                throw new BusinessConflictException("The Super Admin account cannot be demoted.");
            }
            if (request.status() != null && request.status() == UserStatus.INACTIVE) {
                throw new BusinessConflictException("The Super Admin account cannot be deactivated.");
            }
        }

        if (request.role() != null) {
            user.setRole(request.role());
        }

        if (request.status() != null) {
            user.setStatus(request.status());
        }

        if (request.password() != null && !request.password().isBlank()) {
            user.setPassword(passwordEncoder.encode(request.password()));
        }

        User updated = userRepository.save(user);
        return toUserResponse(updated);
    }

    @Override
    @Transactional
    public void deleteUser(UUID id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));
        if (user.getRole() == Role.SUPER_ADMIN) {
            throw new BusinessConflictException("The Super Admin account cannot be deleted.");
        }
        userRepository.delete(user);
    }

    private UserResponse toUserResponse(User user) {
        String username = user.getUsername() != null && !user.getUsername().isBlank()
                ? user.getUsername()
                : (user.getDisplayName() != null && !user.getDisplayName().isBlank()
                ? user.getDisplayName()
                : (user.getEmail() != null && user.getEmail().contains("@")
                ? user.getEmail().substring(0, user.getEmail().indexOf('@'))
                : user.getName().toLowerCase().replace(" ", ".")));

        String managerName = null;
        if (user.getManagerId() != null) {
            managerName = userRepository.findById(user.getManagerId())
                    .map(User::getName)
                    .orElse(null);
        }

        List<String> permissions = (user.getRole() == Role.MEMBER)
                ? List.of(
                "dashboard.view", "accounts.view", "account.create", "account.edit",
                "account.import", "account.template", "account.export", "contacts.view"
        )
                : List.of(
                "dashboard.view", "accounts.view", "account.create", "account.edit",
                "account.reassignOwner", "account.import", "account.template",
                "account.export", "contacts.view", "lookup.manage", "user.manage"
        );

        int accountCount = (int) accountRepository.countByOwnerId(user.getId());
        int contactCount = (int) contactRepository.countByOwnerId(user.getId());

        String createdDate = user.getCreatedAt() != null ? user.getCreatedAt().toString().substring(0, 10) : null;
        String updatedDate = user.getUpdatedAt() != null ? user.getUpdatedAt().toString().substring(0, 10) : null;

        String phone = user.getPhone() != null && !user.getPhone().isBlank() ? user.getPhone() : user.getPhoneNo();

        return new UserResponse(
                user.getId(),
                user.getName(),
                user.getCode(),
                user.getDisplayName(),
                username,
                user.getEmail(),
                phone,
                phone,
                user.getPhotoUrl(),
                user.getRole(),
                user.getStatus(),
                user.getManagerId(),
                managerName,
                permissions,
                List.of("ROLE_" + user.getRole().name()),
                accountCount,
                contactCount,
                createdDate,
                updatedDate
        );
    }
}
