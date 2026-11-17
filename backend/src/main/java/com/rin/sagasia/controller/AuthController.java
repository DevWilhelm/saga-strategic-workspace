package com.rin.sagasia.controller;

import com.rin.sagasia.dto.LoginRequest;
import com.rin.sagasia.dto.LoginResponse;
import com.rin.sagasia.dto.RefreshTokenRequest;
import com.rin.sagasia.dto.UserResponse;
import com.rin.sagasia.security.ClientIpResolver;
import com.rin.sagasia.security.UserPrincipal;
import com.rin.sagasia.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "Authentication", description = "Authentication and profile management endpoints")
public class AuthController {

    private final AuthService authService;
    private final ClientIpResolver clientIpResolver;

    @PostMapping("/login")
    @Operation(
            summary = "User login",
            description = "Authenticate using either a **name** or **email address** together with a password. " +
                    "The `identifier` field accepts both — if it contains `@` it is treated as an email (any letter case), otherwise it is matched against the user's name or username, which must belong to exactly one user. " +
                    "Returns an HMAC-SHA256 signed access token and refresh token on success."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Successfully authenticated"),
            @ApiResponse(responseCode = "400", description = "Validation failed — identifier or password is blank"),
            @ApiResponse(responseCode = "401", description = "Invalid credentials (name/email not found or wrong password)"),
            @ApiResponse(responseCode = "429", description = "Too many failed attempts for this account or IP; see Retry-After")
    })
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        return ResponseEntity.ok(authService.login(request, clientIpResolver.resolve(http)));
    }

    @PostMapping("/refresh")
    @Operation(
            summary = "Refresh access token",
            description = "Exchange a valid, non-expired refresh token for a new access token and new refresh token. " +
                    "Refresh token exchange is permitted only for active users (`status == ACTIVE`)."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Access token refreshed successfully"),
            @ApiResponse(responseCode = "400", description = "Validation failed — refresh token is blank"),
            @ApiResponse(responseCode = "401", description = "Unauthorized — Invalid/expired refresh token or user is inactive")
    })
    public ResponseEntity<LoginResponse> refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return ResponseEntity.ok(authService.refreshToken(request));
    }

    @GetMapping("/me")
    @Operation(summary = "Get current user profile", description = "Retrieve profile details of the currently authenticated user")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Profile details retrieved successfully"),
            @ApiResponse(responseCode = "401", description = "Unauthorized - Missing or invalid Bearer token")
    })
    public ResponseEntity<UserResponse> me(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        return ResponseEntity.ok(authService.me(userPrincipal));
    }
}
