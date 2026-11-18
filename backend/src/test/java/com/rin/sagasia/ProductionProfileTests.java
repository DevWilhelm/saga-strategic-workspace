package com.rin.sagasia;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rin.sagasia.dto.LoginRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The prod profile on top of the test profile ("test" is listed last, so its H2 database and
 * local storage win): what prod switches off stays off, and sign-in throttling counts the client
 * IP from the proxy's header rather than the proxy's own address.
 */
@SpringBootTest
@ActiveProfiles({"prod", "test"})
@TestPropertySource(properties = {
        "app.security.client-ip-header=do-connecting-ip",
        "app.security.login.max-failures-per-ip=3"
})
class ProductionProfileTests {

    private static final String IP_HEADER = "do-connecting-ip";

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper objectMapper;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void apiDocsAreOffInProduction() throws Exception {
        mockMvc.perform(get("/v3/api-docs")).andExpect(status().isNotFound());
    }

    @Test
    void healthCheckStaysOpen() throws Exception {
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    void failedSignInsAreCountedPerClientIpNotPerProxy() throws Exception {
        // Three failures from one client (different accounts, so the per-account limit isn't hit)...
        for (int i = 0; i < 3; i++) {
            mockMvc.perform(login("nobody" + i + "@example.com", "203.0.113.10"))
                    .andExpect(status().isUnauthorized());
        }
        // ...block that client,
        mockMvc.perform(login("nobody9@example.com", "203.0.113.10"))
                .andExpect(status().isTooManyRequests());
        // but not another client behind the same proxy.
        mockMvc.perform(login("nobody9@example.com", "198.51.100.20"))
                .andExpect(status().isUnauthorized());
    }

    private MockHttpServletRequestBuilder login(String identifier, String clientIp) throws Exception {
        return post("/api/auth/login")
                .header(IP_HEADER, clientIp)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new LoginRequest(identifier, "wrong-password")));
    }
}
