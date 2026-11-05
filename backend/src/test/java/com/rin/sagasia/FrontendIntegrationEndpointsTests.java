package com.rin.sagasia;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rin.sagasia.dto.*;
import com.rin.sagasia.enums.*;
import com.rin.sagasia.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.UUID;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@org.springframework.test.annotation.DirtiesContext
class FrontendIntegrationEndpointsTests {

    @Autowired
    private WebApplicationContext webApplicationContext;

    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private ContactRepository contactRepository;

    @Autowired
    private FollowUpRepository followUpRepository;

    @Autowired
    private AccountNoteRepository accountNoteRepository;

    @Autowired
    private UserRepository userRepository;

    @org.junit.jupiter.api.AfterEach
    void tearDown() {
        followUpRepository.deleteAll();
        contactRepository.deleteAll();
        accountNoteRepository.deleteAll();
        accountRepository.deleteAll();
    }

    private String token;

    @BeforeEach
    void setUp() throws Exception {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(springSecurity())
                .build();
        this.objectMapper.findAndRegisterModules();

        LoginRequest loginRequest = new LoginRequest("admin@test.com", "Test@123");
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequest)))
                .andExpect(status().isOk())
                .andReturn();
        this.token = objectMapper.readTree(result.getResponse().getContentAsString())
                .get("accessToken").asText();
    }

    @Test
    void testCorsAllowedForViteOrigin() throws Exception {
        mockMvc.perform(options("/api/auth/login")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));

        mockMvc.perform(options("/api/auth/login")
                        .header("Origin", "http://localhost:5173/")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173/"));
    }

    @Test
    void testLookupOptionsEndpoints() throws Exception {
        // 1. Categories options
        mockMvc.perform(get("/api/categories/options")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());

        // 2. SubCategories options
        mockMvc.perform(get("/api/sub-categories/options")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());

        // 3. Services options
        mockMvc.perform(get("/api/services/options")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());

        // 4. Users options
        mockMvc.perform(get("/api/users/options")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());

        // 5. Contacts options
        mockMvc.perform(get("/api/contacts/options")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    void testAccountLookupsAndSubEndpoints() throws Exception {
        // Account lookups
        mockMvc.perform(get("/api/accounts/lookups")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.businessLines").isArray())
                .andExpect(jsonPath("$.categories").isArray())
                .andExpect(jsonPath("$.subCategories").isArray())
                .andExpect(jsonPath("$.services").isArray())
                .andExpect(jsonPath("$.owners").isArray())
                .andExpect(jsonPath("$.tiers").isArray())
                .andExpect(jsonPath("$.dealSides").isArray())
                .andExpect(jsonPath("$.countries").isArray())
                .andExpect(jsonPath("$.statuses").isArray());

        // Create an account to test sub-resources
        CreateAccountRequest accountRequest = new CreateAccountRequest(
                "Test Account Lookups Corp",
                "Healthcare",
                "Thailand",
                "https://test.example.com",
                null,
                null,
                Tier.TIER_1,
                null,
                AccountStatus.ACTIVE,
                DealSide.BUY_SIDE,
                null,
                "Partner Conference",
                null,
                null,
                "Initial account note",
                null,
                null,
                null,
                null
        );

        MvcResult accResult = mockMvc.perform(post("/api/accounts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(accountRequest)))
                .andExpect(status().isCreated())
                .andReturn();

        String accIdStr = objectMapper.readTree(accResult.getResponse().getContentAsString()).get("id").asText();
        UUID accountId = UUID.fromString(accIdStr);

        // Account contacts
        mockMvc.perform(get("/api/accounts/" + accountId + "/contacts")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());

        // Account notes GET
        mockMvc.perform(get("/api/accounts/" + accountId + "/notes")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());

        // Account notes POST
        CreateAccountNoteRequest noteRequest = new CreateAccountNoteRequest("Meeting concluded with CFO approval.");
        mockMvc.perform(post("/api/accounts/" + accountId + "/notes")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(noteRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.accountId").value(accountId.toString()))
                .andExpect(jsonPath("$.text").value("Meeting concluded with CFO approval."));

        // Account notes GET again - should have 1 note
        mockMvc.perform(get("/api/accounts/" + accountId + "/notes")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        // Account deals
        mockMvc.perform(get("/api/accounts/" + accountId + "/deals")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    void testFollowUpCounts() throws Exception {
        mockMvc.perform(get("/api/follow-ups/counts")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overdue").isNumber())
                .andExpect(jsonPath("$.today").isNumber())
                .andExpect(jsonPath("$.week").isNumber())
                .andExpect(jsonPath("$.upcoming").isNumber())
                .andExpect(jsonPath("$.all").isNumber());

        mockMvc.perform(get("/api/follow-ups/counts?ownerId=me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.all").isNumber());
    }

    @Test
    void testStatusUpdateAndResetPassword() throws Exception {
        // Create user
        CreateUserRequest userReq = new CreateUserRequest(
                "Reset Target User",
                "RTU",
                "rtarget",
                "rtarget@test.com",
                "0811112222",
                "TempPass@123",
                Role.MEMBER,
                UserStatus.ACTIVE
        );

        MvcResult userResult = mockMvc.perform(post("/api/users")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(userReq)))
                .andExpect(status().isCreated())
                .andReturn();

        String userIdStr = objectMapper.readTree(userResult.getResponse().getContentAsString()).get("id").asText();
        UUID userId = UUID.fromString(userIdStr);

        // Quick status toggle
        UserStatusUpdateRequest statusReq = new UserStatusUpdateRequest(UserStatus.INACTIVE);
        mockMvc.perform(patch("/api/users/" + userId + "/status")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(statusReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INACTIVE"));

        // Reset password
        ResetPasswordRequest resetReq = new ResetPasswordRequest("NewSecretPass@123");
        mockMvc.perform(post("/api/users/" + userId + "/reset-password")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(resetReq)))
                .andExpect(status().isNoContent());

        // Try deactivating own self - expect 409 Conflict
        UserStatusUpdateRequest selfDeactivateReq = new UserStatusUpdateRequest(UserStatus.INACTIVE);
        String adminIdStr = objectMapper.readTree(
                mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                        .andReturn().getResponse().getContentAsString()
        ).get("id").asText();

        mockMvc.perform(patch("/api/users/" + adminIdStr + "/status")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(selfDeactivateReq)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("You cannot deactivate your own active account."));
    }

    @Test
    void testUserFormFieldsAndFilter() throws Exception {
        CreateUserRequest userReq = new CreateUserRequest(
                "Align Member User",
                "AMU",
                "align.member",
                "align.member",
                "align.member@test.com",
                "+65 9111 2222",
                "+65 9111 2222",
                "SecretPass@123",
                Role.MEMBER,
                UserStatus.ACTIVE,
                null,
                java.util.List.of("accounts.view")
        );

        MvcResult result = mockMvc.perform(post("/api/users")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(userReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value("align.member"))
                .andExpect(jsonPath("$.phone").value("+65 9111 2222"))
                .andExpect(jsonPath("$.phoneNo").value("+65 9111 2222"))
                .andExpect(jsonPath("$.accountCount").isNumber())
                .andExpect(jsonPath("$.contactCount").isNumber())
                .andReturn();

        String userId = objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asText();

        // Verify filtering by query and role
        mockMvc.perform(get("/api/users?q=align&role=MEMBER")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].username").value("align.member"));
    }

    @Test
    void testAccountFormDefaultsAndNextAction() throws Exception {
        // Create account without explicit status -> should default to ACTIVE
        CreateAccountRequest accountReq = new CreateAccountRequest(
                "Frontend Entity Align Corp",
                "Healthcare",
                "Singapore",
                "https://aligncorp.com",
                null,
                null,
                Tier.TIER_1,
                null,
                null, // null status
                DealSide.BUY_SIDE,
                null,
                "SOURCE-01",
                null,
                null,
                "Note for align",
                null,
                null,
                null,
                null
        );

        MvcResult accountResult = mockMvc.perform(post("/api/accounts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(accountReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.contactCount").value(0))
                .andExpect(jsonPath("$.noteCount").value(0))
                .andExpect(jsonPath("$.dealCount").value(0))
                .andReturn();

        String accountIdStr = objectMapper.readTree(accountResult.getResponse().getContentAsString()).get("id").asText();
        UUID accountId = UUID.fromString(accountIdStr);

        // Create contact for this account with phone alias
        CreateContactRequest contactReq = new CreateContactRequest(
                "Jane Align",
                accountId,
                "VP Partnerships",
                "Decision Maker",
                "Partnership",
                null, // tier null -> defaults to TIER_2
                null,
                null,
                "jane.align@aligncorp.com",
                "+65 8222 3333", // phone
                "+65 8222 3333", // phoneNo
                "Tech integration",
                null, // status null -> defaults to ACTIVE
                "Schedule review",
                null,
                "VIP Client",
                null, // relationshipStatus null -> defaults to WARM
                false,
                null,
                null,
                null,
                null,
                null
        );

        MvcResult contactResult = mockMvc.perform(post("/api/contacts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(contactReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.relationshipStatus").value("WARM"))
                .andExpect(jsonPath("$.tier").value("TIER_2"))
                .andExpect(jsonPath("$.phone").value("+65 8222 3333"))
                .andExpect(jsonPath("$.companyName").value("Frontend Entity Align Corp"))
                .andReturn();

        String contactIdStr = objectMapper.readTree(contactResult.getResponse().getContentAsString()).get("id").asText();
        UUID contactId = UUID.fromString(contactIdStr);

        // Create follow-up for this contact
        java.time.LocalDate futureDate = java.time.LocalDate.now().plusDays(3);
        CreateFollowUpRequest followUpReq = new CreateFollowUpRequest(
                contactId,
                java.time.LocalDate.now(),
                14,
                futureDate,
                "Follow up on partnership agreement",
                null,
                "Send updated term sheet"
        );

        MvcResult followUpResult = mockMvc.perform(post("/api/follow-ups")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(followUpReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.companyName").value("Frontend Entity Align Corp"))
                .andExpect(jsonPath("$.state").value("week"))
                .andReturn();

        String followUpIdStr = objectMapper.readTree(followUpResult.getResponse().getContentAsString()).get("id").asText();
        UUID followUpId = UUID.fromString(followUpIdStr);

        // Fetch account: verify contactCount, nextFollowUpDate, and nextAction
        mockMvc.perform(get("/api/accounts/" + accountId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contactCount").value(1))
                .andExpect(jsonPath("$.nextFollowUpDate").value(futureDate.toString()))
                .andExpect(jsonPath("$.nextAction.action").value("Send updated term sheet"))
                .andExpect(jsonPath("$.nextAction.contactName").value("Jane Align"))
                .andExpect(jsonPath("$.nextAction.dueDate").value(futureDate.toString()));

        // Test log-contact endpoint
        java.time.LocalDate contacted = java.time.LocalDate.now();
        java.time.LocalDate nextDue = contacted.plusDays(10);
        LogContactRequest logContactReq = new LogContactRequest(contacted, nextDue);

        mockMvc.perform(post("/api/follow-ups/" + followUpId + "/log-contact")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(logContactReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastContactedDate").value(contacted.toString()))
                .andExpect(jsonPath("$.dueDate").value(nextDue.toString()))
                .andExpect(jsonPath("$.state").value("upcoming"));

        // Validation test: nextDueDate <= contactedDate must fail
        LogContactRequest invalidLogReq = new LogContactRequest(contacted, contacted);
        mockMvc.perform(post("/api/follow-ups/" + followUpId + "/log-contact")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidLogReq)))
                .andExpect(status().isBadRequest());
    }
}
