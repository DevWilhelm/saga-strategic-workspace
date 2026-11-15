package com.rin.sagasia.service;

import com.rin.sagasia.dto.LoginRequest;
import com.rin.sagasia.dto.LoginResponse;
import com.rin.sagasia.dto.RefreshTokenRequest;
import com.rin.sagasia.dto.UserResponse;
import com.rin.sagasia.security.UserPrincipal;

public interface AuthService {
    LoginResponse login(LoginRequest request);

    /** Login with failed-attempt throttling per account and per client IP. */
    LoginResponse login(LoginRequest request, String clientIp);
    LoginResponse refreshToken(RefreshTokenRequest request);
    UserResponse me(UserPrincipal userPrincipal);
}
