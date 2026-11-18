package com.rin.sagasia;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rin.sagasia.dto.LoginRequest;
import com.rin.sagasia.dto.RefreshTokenRequest;
import com.rin.sagasia.entity.User;
import com.rin.sagasia.enums.Role;
import com.rin.sagasia.enums.UserStatus;
import com.rin.sagasia.repository.UserRepository;
import com.rin.sagasia.security.BearerTokenService;
import com.rin.sagasia.security.UserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class AuthControllerIntegrationTests {

    @Autowired
    private WebApplicationContext webApplicationContext;

    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private BearerTokenService bearerTokenService;

    private static String accessToken;
    private static String refreshToken;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(springSecurity())
                .build();
    }

    @Test
    @Order(1)
    void shouldLoginAdminUserByEmail() throws Exception {
        LoginRequest request = new LoginRequest("admin@test.com", "Test@123");

        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.accessToken").exists())
                .andExpect(jsonPath("$.refreshToken").exists())
                .andExpect(jsonPath("$.user.email").value("admin@test.com"))
                // The seeded bootstrap account is the Super Admin.
                .andExpect(jsonPath("$.user.role").value("SUPER_ADMIN"))
                .andReturn();

        String responseBody = result.getResponse().getContentAsString();
        accessToken = objectMapper.readTree(responseBody).get("accessToken").asText();
        refreshToken = objectMapper.readTree(responseBody).get("refreshToken").asText();
    }

    @Test
    @Order(2)
    void shouldLoginAdminUserByName() throws Exception {
        // identifier = name (no '@'), should resolve to the same admin account
        LoginRequest request = new LoginRequest("Administrator", "Test@123");

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.accessToken").exists())
                .andExpect(jsonPath("$.refreshToken").exists())
                .andExpect(jsonPath("$.user.name").value("Administrator"));
    }

    @Test
    @Order(3)
    void shouldGetCurrentUser() throws Exception {
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("admin@test.com"))
                .andExpect(jsonPath("$.name").value("Administrator"));
    }

    @Test
    @Order(4)
    void shouldFailWithoutToken() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Order(5)
    void shouldFailLoginWithWrongPassword() throws Exception {
        LoginRequest request = new LoginRequest("admin@test.com", "WrongPassword");

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized())
                // A readable message, not Spring's "Bad credentials".
                .andExpect(jsonPath("$.message").value("Incorrect email, username or password."));
    }

    @Test
    @Order(6)
    void shouldRejectPublicRegister() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Order(7)
    void shouldRefreshTokenSuccessfullyForActiveUser() throws Exception {
        RefreshTokenRequest request = new RefreshTokenRequest(refreshToken);

        MvcResult result = mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.accessToken").exists())
                .andExpect(jsonPath("$.refreshToken").exists())
                .andExpect(jsonPath("$.user.email").value("admin@test.com"))
                .andReturn();

        String newAccessToken = objectMapper.readTree(result.getResponse().getContentAsString())
                .get("accessToken").asText();

        // Verify the new access token can access protected endpoints
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + newAccessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("admin@test.com"));
    }

    @Test
    @Order(8)
    void shouldFailRefreshTokenWhenUserIsInactive() throws Exception {
        // Create an inactive user
        User inactiveUser = User.builder()
                .name("Inactive User")
                .displayName("Inactive")
                .email("inactive@test.com")
                .password(passwordEncoder.encode("Password@123"))
                .role(Role.ADMIN)
                .status(UserStatus.INACTIVE)
                .build();
        userRepository.save(inactiveUser);

        // Generate a refresh token for the inactive user
        String inactiveRefreshToken = bearerTokenService.generateRefreshToken(UserPrincipal.fromUser(inactiveUser));

        RefreshTokenRequest request = new RefreshTokenRequest(inactiveRefreshToken);

        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("User account is inactive. Refresh token is denied."));
    }

    @Test
    @Order(9)
    void shouldFailRefreshWithInvalidToken() throws Exception {
        RefreshTokenRequest request = new RefreshTokenRequest("invalid.token.signature");

        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Order(10)
    void shouldFailRefreshWhenPassingAccessTokenInsteadOfRefreshToken() throws Exception {
        // Passing an access token to the refresh endpoint should be rejected
        RefreshTokenRequest request = new RefreshTokenRequest(accessToken);

        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid token: expected a refresh token"));
    }

    @Test
    @Order(11)
    void shouldRejectRefreshTokenUsedDirectlyAsBearerToken() throws Exception {
        // Attempting to access protected API using refresh token directly as Bearer authorization
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + refreshToken))
                .andExpect(status().isUnauthorized());
    }
}
