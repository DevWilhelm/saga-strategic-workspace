package com.rin.sagasia.controller;

import com.rin.sagasia.dto.UserResponse;
import com.rin.sagasia.entity.User;
import com.rin.sagasia.exception.BusinessConflictException;
import com.rin.sagasia.exception.ResourceNotFoundException;
import com.rin.sagasia.repository.UserRepository;
import com.rin.sagasia.security.UserPrincipal;
import com.rin.sagasia.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/me")
@RequiredArgsConstructor
@Tag(name = "Self Profile", description = "Current authenticated user profile endpoints")
@SecurityRequirement(name = "bearerAuth")
public class MeController {

    private final AuthService authService;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @GetMapping
    @Operation(summary = "Get current user profile", description = "Retrieve profile details of the currently authenticated user")
    public ResponseEntity<UserResponse> getMe(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        return ResponseEntity.ok(authService.me(userPrincipal));
    }

    @PutMapping
    @Operation(summary = "Update current user profile", description = "Self-service update for name, email, or phone")
    public ResponseEntity<UserResponse> updateMe(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestBody Map<String, String> body) {
        User user = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userPrincipal.getId()));

        if (body.containsKey("name") && body.get("name") != null && !body.get("name").isBlank()) {
            user.setName(body.get("name").trim());
        }
        if (body.containsKey("email") && body.get("email") != null && !body.get("email").isBlank()) {
            String newEmail = body.get("email").trim();
            if (!newEmail.contains("@")) {
                throw new IllegalArgumentException("Invalid email format");
            }
            if (!newEmail.equalsIgnoreCase(user.getEmail()) && userRepository.existsByEmail(newEmail)) {
                throw new BusinessConflictException("Email already in use: " + newEmail);
            }
            user.setEmail(newEmail);
        }
        if (body.containsKey("phone")) {
            user.setPhoneNo(body.get("phone"));
        } else if (body.containsKey("phoneNo")) {
            user.setPhoneNo(body.get("phoneNo"));
        }

        userRepository.save(user);
        return ResponseEntity.ok(authService.me(userPrincipal));
    }

    @PostMapping("/change-password")
    @Operation(summary = "Change password", description = "Self-service password update requiring current password validation")
    public ResponseEntity<Void> changePassword(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestBody Map<String, String> body) {
        String currentPassword = body.get("currentPassword");
        String newPassword = body.get("newPassword");

        if (currentPassword == null || newPassword == null || newPassword.length() < 6) {
            throw new IllegalArgumentException("Password must be at least 6 characters");
        }

        User user = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userPrincipal.getId()));

        if (!passwordEncoder.matches(currentPassword, user.getPassword())) {
            throw new BadCredentialsException("Incorrect current password");
        }

        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/photo")
    @Operation(summary = "Upload profile photo", description = "Upload profile photo URL or asset")
    public ResponseEntity<Map<String, String>> uploadPhoto(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestBody(required = false) Map<String, String> body) {
        String url = body != null && body.containsKey("photoUrl") ? body.get("photoUrl") : "/assets/avatar-placeholder.png";
        return ResponseEntity.ok(Map.of("photoUrl", url));
    }

    @DeleteMapping("/photo")
    @Operation(summary = "Delete profile photo")
    public ResponseEntity<Void> deletePhoto(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        return ResponseEntity.noContent().build();
    }
}

