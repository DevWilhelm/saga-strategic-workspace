package com.rin.sagasia.security;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rin.sagasia.config.AppProperties;
import com.rin.sagasia.entity.User;
import com.rin.sagasia.enums.UserStatus;
import com.rin.sagasia.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class BearerTokenService {

    private final AppProperties appProperties;
    private final ObjectMapper objectMapper;
    private final CustomUserDetailsService customUserDetailsService;
    private final UserRepository userRepository;

    /** HMAC-SHA256 keys shorter than this are easy to brute-force. */
    static final int MIN_SECRET_LENGTH = 32;

    @PostConstruct
    void requireStrongSecret() {
        String secret = appProperties.getSecurity().getToken().getSecret();
        if (secret == null || secret.isBlank() || secret.length() < MIN_SECRET_LENGTH) {
            throw new IllegalStateException("APP_SECURITY_TOKEN_SECRET must be set to a random value of at least "
                    + MIN_SECRET_LENGTH + " characters.");
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record TokenPayload(String sub, String email, String role, String type, long exp) {}

    public String generateToken(UserPrincipal userPrincipal) {
        return generateAccessToken(userPrincipal);
    }

    public String generateAccessToken(UserPrincipal userPrincipal) {
        long expirationSeconds = appProperties.getSecurity().getToken().getExpirationMinutes() * 60;
        return buildToken(userPrincipal, "access", expirationSeconds);
    }

    public String generateRefreshToken(UserPrincipal userPrincipal) {
        long expirationSeconds = appProperties.getSecurity().getToken().getRefreshExpirationDays() * 24 * 3600;
        return buildToken(userPrincipal, "refresh", expirationSeconds);
    }

    private String buildToken(UserPrincipal userPrincipal, String type, long expirationSeconds) {
        try {
            long exp = Instant.now().getEpochSecond() + expirationSeconds;

            Map<String, Object> payload = Map.of(
                    "sub", userPrincipal.getId().toString(),
                    "email", userPrincipal.getEmail(),
                    "role", userPrincipal.getRole().name(),
                    "type", type,
                    "exp", exp
            );

            String payloadJson = objectMapper.writeValueAsString(payload);
            String encodedPayload = Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(payloadJson.getBytes(StandardCharsets.UTF_8));
            String signature = sign(encodedPayload);

            return encodedPayload + "." + signature;
        } catch (Exception e) {
            throw new RuntimeException("Failed to generate token", e);
        }
    }

    public UserPrincipal authenticate(String token) {
        try {
            TokenPayload payload = parseAndVerifyToken(token);

            if ("refresh".equalsIgnoreCase(payload.type())) {
                throw new BadCredentialsException("Refresh token cannot be used as an access token");
            }

            return (UserPrincipal) customUserDetailsService.loadUserByUsername(payload.email());
        } catch (BadCredentialsException e) {
            throw e;
        } catch (Exception e) {
            throw new BadCredentialsException("Token authentication failed: " + e.getMessage(), e);
        }
    }

    public UserPrincipal validateRefreshToken(String token) {
        try {
            TokenPayload payload = parseAndVerifyToken(token);

            if (!"refresh".equalsIgnoreCase(payload.type())) {
                throw new BadCredentialsException("Invalid token: expected a refresh token");
            }

            User user = userRepository.findByEmail(payload.email())
                    .orElseThrow(() -> new BadCredentialsException("User not found for refresh token"));

            if (user.getStatus() != UserStatus.ACTIVE) {
                throw new BadCredentialsException("User account is inactive. Refresh token is denied.");
            }

            return UserPrincipal.fromUser(user);
        } catch (BadCredentialsException e) {
            throw e;
        } catch (Exception e) {
            throw new BadCredentialsException("Refresh token validation failed: " + e.getMessage(), e);
        }
    }

    private TokenPayload parseAndVerifyToken(String token) throws Exception {
        String[] parts = token.split("\\.");
        if (parts.length != 2) {
            throw new BadCredentialsException("Invalid token format");
        }

        String encodedPayload = parts[0];
        String signature = parts[1];

        String expectedSignature = sign(encodedPayload);
        // Use constant-time comparison to prevent timing-oracle attacks on the HMAC
        if (!MessageDigest.isEqual(
                expectedSignature.getBytes(StandardCharsets.UTF_8),
                signature.getBytes(StandardCharsets.UTF_8))) {
            throw new BadCredentialsException("Invalid token signature");
        }

        String payloadJson = new String(
                Base64.getUrlDecoder().decode(encodedPayload), StandardCharsets.UTF_8);
        TokenPayload payload = objectMapper.readValue(payloadJson, TokenPayload.class);

        if (Instant.now().getEpochSecond() > payload.exp()) {
            throw new BadCredentialsException("Token has expired");
        }

        return payload;
    }

    private String sign(String data) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        SecretKeySpec keySpec = new SecretKeySpec(
                appProperties.getSecurity().getToken().getSecret().getBytes(StandardCharsets.UTF_8),
                "HmacSHA256");
        mac.init(keySpec);
        byte[] rawHmac = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        return Base64.getUrlEncoder().withoutPadding().encodeToString(rawHmac);
    }
}
