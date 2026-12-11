package com.rin.sagasia.service.impl;

import com.rin.sagasia.dto.LoginRequest;
import com.rin.sagasia.dto.LoginResponse;
import com.rin.sagasia.dto.RefreshTokenRequest;
import com.rin.sagasia.dto.UserResponse;
import com.rin.sagasia.entity.User;
import com.rin.sagasia.enums.Role;
import com.rin.sagasia.enums.UserStatus;
import com.rin.sagasia.repository.UserRepository;
import com.rin.sagasia.security.BearerTokenService;
import com.rin.sagasia.security.LoginAttemptService;
import com.rin.sagasia.security.UserPrincipal;
import com.rin.sagasia.service.AuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final AuthenticationManager authenticationManager;
    private final BearerTokenService bearerTokenService;
    private final UserRepository userRepository;
    private final LoginAttemptService loginAttemptService;

    @Override
    public LoginResponse login(LoginRequest request) {
        return login(request, null);
    }

    @Override
    public LoginResponse login(LoginRequest request, String clientIp) {
        String identifier = request.identifier() != null ? request.identifier().trim() : "";
        loginAttemptService.checkAllowed(identifier, clientIp);
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(identifier, request.password()));
        } catch (AuthenticationException ex) {
            loginAttemptService.recordFailure(identifier, clientIp);
            // One message for every failure: Spring's own ("Bad credentials", "User is disabled") reads
            // poorly on the sign-in page, and "disabled" would reveal that an account exists
            // before the password is checked.
            throw new BadCredentialsException("Incorrect email, username or password.", ex);
        }
        loginAttemptService.recordSuccess(identifier);

        UserPrincipal userPrincipal = (UserPrincipal) authentication.getPrincipal();
        String accessToken = bearerTokenService.generateAccessToken(userPrincipal);
        String refreshToken = bearerTokenService.generateRefreshToken(userPrincipal);
        User user = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new RuntimeException("User not found"));

        return new LoginResponse("Bearer", accessToken, refreshToken, toUserResponse(user));
    }

    @Override
    public LoginResponse refreshToken(RefreshTokenRequest request) {
        UserPrincipal userPrincipal = bearerTokenService.validateRefreshToken(request.refreshToken());
        User user = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new BadCredentialsException("User not found"));

        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new BadCredentialsException("User account is inactive. Refresh token is denied.");
        }

        String newAccessToken = bearerTokenService.generateAccessToken(userPrincipal);
        String newRefreshToken = bearerTokenService.generateRefreshToken(userPrincipal);

        return new LoginResponse("Bearer", newAccessToken, newRefreshToken, toUserResponse(user));
    }

    @Override
    public UserResponse me(UserPrincipal userPrincipal) {
        User user = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new RuntimeException("User not found"));
        return toUserResponse(user);
    }

    private UserResponse toUserResponse(User user) {
        String username = user.getDisplayName() != null && !user.getDisplayName().isBlank()
                ? user.getDisplayName()
                : (user.getEmail() != null && user.getEmail().contains("@")
                ? user.getEmail().substring(0, user.getEmail().indexOf('@'))
                : user.getName().toLowerCase().replace(" ", "."));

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

        String createdDate = user.getCreatedAt() != null ? user.getCreatedAt().toString().substring(0, 10) : null;
        String updatedDate = user.getUpdatedAt() != null ? user.getUpdatedAt().toString().substring(0, 10) : null;

        return new UserResponse(
                user.getId(),
                user.getName(),
                user.getCode(),
                user.getDisplayName(),
                username,
                user.getEmail(),
                user.getPhoneNo(),
                user.getPhoneNo(),
                user.getPhotoUrl(),
                user.getRole(),
                user.getStatus(),
                user.getManagerId(),
                managerName,
                permissions,
                List.of("ROLE_" + user.getRole().name()),
                0,
                0,
                createdDate,
                updatedDate,
                user.getEmploymentType(),
                user.getStartDate(),
                user.getProbationEndDate(),
                user.hasCrmAccess()
        );
    }
}
