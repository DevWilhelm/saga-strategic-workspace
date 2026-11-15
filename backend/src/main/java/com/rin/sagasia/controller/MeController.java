package com.rin.sagasia.controller;

import com.rin.sagasia.dto.ChangePasswordRequest;
import com.rin.sagasia.dto.PhotoResponse;
import com.rin.sagasia.dto.UpdateProfileRequest;
import com.rin.sagasia.dto.UserResponse;
import com.rin.sagasia.security.UserPrincipal;
import com.rin.sagasia.service.AuthService;
import com.rin.sagasia.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@RestController
@RequestMapping("/api/me")
@RequiredArgsConstructor
@Tag(name = "Self Profile", description = "Current authenticated user profile endpoints")
@SecurityRequirement(name = "bearerAuth")
public class MeController {

    private final AuthService authService;
    private final UserService userService;

    @GetMapping
    @Operation(summary = "Get current user profile", description = "Retrieve profile details of the currently authenticated user")
    public ResponseEntity<UserResponse> getMe(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        return ResponseEntity.ok(authService.me(userPrincipal));
    }

    @PutMapping
    @Operation(summary = "Update current user profile", description = "Self-service update for name, email, or phone")
    public ResponseEntity<UserResponse> updateMe(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody UpdateProfileRequest request) {
        return ResponseEntity.ok(userService.updateProfile(userPrincipal.getId(), request));
    }

    @PostMapping("/change-password")
    @Operation(summary = "Change password", description = "Self-service password update requiring current password validation")
    public ResponseEntity<Void> changePassword(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody ChangePasswordRequest request) {
        userService.changePassword(userPrincipal.getId(), request);
        return ResponseEntity.noContent().build();
    }

    @PostMapping(value = "/photo", consumes = {MediaType.MULTIPART_FORM_DATA_VALUE, MediaType.APPLICATION_JSON_VALUE})
    @Operation(summary = "Upload profile photo", description = "Upload profile photo URL or asset")
    public ResponseEntity<PhotoResponse> uploadPhoto(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestParam(value = "file", required = false) MultipartFile file,
            @RequestBody(required = false) Map<String, String> body) {
        String photoUrl = body != null ? body.get("photoUrl") : null;
        return ResponseEntity.ok(userService.updatePhoto(userPrincipal.getId(), photoUrl, file));
    }

    @DeleteMapping("/photo")
    @Operation(summary = "Delete profile photo")
    public ResponseEntity<Void> deletePhoto(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        userService.deletePhoto(userPrincipal.getId());
        return ResponseEntity.noContent().build();
    }
}
