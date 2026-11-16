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

    @Autowired
    private org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;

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
                "Financial / M&A",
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
                "Financial / M&A",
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

    @Test
    void testExportAccountsCsv() throws Exception {
        mockMvc.perform(get("/api/accounts/export")
                        .header("Authorization", "Bearer " + token)
                        .param("format", "csv"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", org.hamcrest.Matchers.containsString("text/csv")))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("attachment; filename=\"accounts-")));
    }

    @Test
    void testExportAccountsXlsx() throws Exception {
        MvcResult res = mockMvc.perform(get("/api/accounts/export")
                        .header("Authorization", "Bearer " + token)
                        .param("format", "xlsx"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", org.hamcrest.Matchers.containsString("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("attachment; filename=\"accounts-")))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString(".xlsx\"")))
                .andReturn();
        byte[] bytes = res.getResponse().getContentAsByteArray();
        org.junit.jupiter.api.Assertions.assertTrue(bytes.length > 0);
        org.junit.jupiter.api.Assertions.assertEquals(0x50, bytes[0]);
        org.junit.jupiter.api.Assertions.assertEquals(0x4B, bytes[1]);
    }

    @Test
    void testImportAccountsFileMultipart() throws Exception {
        java.util.List<String> headers = java.util.List.of("Name", "Service", "Category", "Tier", "Country");
        java.util.List<java.util.List<String>> rows = java.util.List.of(
                java.util.List.of("Multipart Account " + System.currentTimeMillis(), "Advisory", "General", "Tier 1", "Singapore")
        );
        byte[] xlsxBytes = com.rin.sagasia.util.ExcelHelper.createXlsx("Accounts", headers, rows);

        org.springframework.mock.web.MockMultipartFile file = new org.springframework.mock.web.MockMultipartFile(
                "file",
                "accounts_test.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                xlsxBytes
        );

        mockMvc.perform(multipart("/api/accounts/import")
                        .file(file)
                        .param("mode", "COMMIT")
                        .param("duplicatePolicy", "SKIP")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.created").value(1));
    }

    @Test
    void testExportContactsXlsxAndCsv() throws Exception {
        // XLSX
        MvcResult resXlsx = mockMvc.perform(get("/api/contacts/export")
                        .header("Authorization", "Bearer " + token)
                        .param("format", "xlsx"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", org.hamcrest.Matchers.containsString("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("attachment; filename=\"contacts-")))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString(".xlsx\"")))
                .andReturn();
        byte[] bytes = resXlsx.getResponse().getContentAsByteArray();
        org.junit.jupiter.api.Assertions.assertTrue(bytes.length > 0);
        org.junit.jupiter.api.Assertions.assertEquals(0x50, bytes[0]);
        org.junit.jupiter.api.Assertions.assertEquals(0x4B, bytes[1]);

        // CSV
        mockMvc.perform(get("/api/contacts/export")
                        .header("Authorization", "Bearer " + token)
                        .param("format", "csv"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", org.hamcrest.Matchers.containsString("text/csv")))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("attachment; filename=\"contacts-")))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString(".csv\"")));
    }

    @Test
    void testImportContactsFileMultipart() throws Exception {
        CreateAccountRequest accReq = new CreateAccountRequest(
                "Multipart Company Test " + System.currentTimeMillis(), null, "Singapore", null, null, null, Tier.TIER_1, null, AccountStatus.ACTIVE, null, null, null, null, null, null, null, null, null, null
        );
        MvcResult accRes = mockMvc.perform(post("/api/accounts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(accReq)))
                .andExpect(status().isCreated())
                .andReturn();
        String companyName = objectMapper.readTree(accRes.getResponse().getContentAsString()).get("name").asText();

        java.util.List<String> headers = java.util.List.of("Name", "Company", "Target role", "Tier", "Email");
        java.util.List<java.util.List<String>> rows = java.util.List.of(
                java.util.List.of("File Contact Person", companyName, "Director", "Tier 1", "file.contact." + System.currentTimeMillis() + "@test.com")
        );
        byte[] xlsxBytes = com.rin.sagasia.util.ExcelHelper.createXlsx("Contacts", headers, rows);

        org.springframework.mock.web.MockMultipartFile file = new org.springframework.mock.web.MockMultipartFile(
                "file",
                "contacts_test.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                xlsxBytes
        );

        mockMvc.perform(multipart("/api/contacts/import")
                        .file(file)
                        .param("mode", "COMMIT")
                        .param("duplicatePolicy", "SKIP")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalProcessed").value(1))
                .andExpect(jsonPath("$.createdCount").value(1));
    }

    @Test
    void testImportAccountsValidationAndCommit() throws Exception {
        AccountImportRowPayload row = new AccountImportRowPayload(
                2,
                "Imported Test Account " + System.currentTimeMillis(),
                "Advisory",
                null,
                null,
                null,
                null,
                Tier.TIER_1,
                null,
                null,
                "Singapore",
                "https://test.com",
                "Summit",
                "Import note",
                AccountStatus.ACTIVE
        );

        // 1. VALIDATE mode
        AccountImportPayload valPayload = new AccountImportPayload("VALIDATE", "SKIP", java.util.List.of(row));
        mockMvc.perform(post("/api/accounts/import")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(valPayload)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.created").value(0))
                .andExpect(jsonPath("$.results[0].status").value("VALID"));

        // 2. COMMIT mode
        AccountImportPayload commitPayload = new AccountImportPayload("COMMIT", "SKIP", java.util.List.of(row));
        mockMvc.perform(post("/api/accounts/import")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(commitPayload)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.created").value(1))
                .andExpect(jsonPath("$.results[0].status").value("CREATED"));

        // 3. Duplicate SKIP check
        mockMvc.perform(post("/api/accounts/import")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(commitPayload)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.skipped").value(1))
                .andExpect(jsonPath("$.created").value(0))
                .andExpect(jsonPath("$.results[0].status").value("SKIPPED"));
    }

    @Test
    void testImportContactsCommitAndSkipDuplicates() throws Exception {
        CreateAccountRequest accReq = new CreateAccountRequest(
                "Company For Contact Import", null, "Thailand", null, null, null, Tier.TIER_1, null, AccountStatus.ACTIVE, null, null, null, null, null, null, null, null, null, null
        );
        MvcResult accRes = mockMvc.perform(post("/api/accounts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(accReq)))
                .andExpect(status().isCreated())
                .andReturn();
        UUID companyId = UUID.fromString(objectMapper.readTree(accRes.getResponse().getContentAsString()).get("id").asText());

        CreateContactRequest contactReq = new CreateContactRequest(
                "Imported Contact Person", companyId, "VP", null, null, Tier.TIER_1, null, null, "imported.person@company.com", null, null, null, AccountStatus.ACTIVE.name().equals("ACTIVE") ? ContactStatus.ACTIVE : ContactStatus.INACTIVE, null, null, null, null, null, null, null, null, null, null
        );

        // 1. Commit
        ContactImportPayload importPayload = new ContactImportPayload("COMMIT", "SKIP", java.util.List.of(contactReq));
        mockMvc.perform(post("/api/contacts/import")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(importPayload)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalProcessed").value(1))
                .andExpect(jsonPath("$.createdCount").value(1))
                .andExpect(jsonPath("$.skippedCount").value(0));

        // 2. Duplicate skip
        mockMvc.perform(post("/api/contacts/import")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(importPayload)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.createdCount").value(0))
                .andExpect(jsonPath("$.skippedCount").value(1));
    }

    @Test
    void testAccountDeleteRuleBlockedWithContacts() throws Exception {
        CreateAccountRequest accReq = new CreateAccountRequest(
                "Delete Guard Test Account", null, "Singapore", null, null, null, Tier.TIER_2, null, AccountStatus.ACTIVE, null, null, null, null, null, null, null, null, null, null
        );
        MvcResult accRes = mockMvc.perform(post("/api/accounts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(accReq)))
                .andExpect(status().isCreated())
                .andReturn();
        UUID accId = UUID.fromString(objectMapper.readTree(accRes.getResponse().getContentAsString()).get("id").asText());

        CreateContactRequest contactReq = new CreateContactRequest(
                "Guard Contact", accId, "Manager", null, null, Tier.TIER_2, null, null, "guard@contact.com", null, null, null, ContactStatus.ACTIVE, null, null, null, null, null, null, null, null, null, null
        );
        MvcResult contactRes = mockMvc.perform(post("/api/contacts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(contactReq)))
                .andExpect(status().isCreated())
                .andReturn();
        UUID contactId = UUID.fromString(objectMapper.readTree(contactRes.getResponse().getContentAsString()).get("id").asText());

        // Deleting account while contact exists must fail with 409 Conflict
        mockMvc.perform(delete("/api/accounts/" + accId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isConflict());

        // Delete contact first
        mockMvc.perform(delete("/api/contacts/" + contactId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        // Now deleting account succeeds
        mockMvc.perform(delete("/api/accounts/" + accId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());
    }

    @Test
    void testContactDeleteRuleBlockedWithOpenFollowUps() throws Exception {
        CreateAccountRequest accReq = new CreateAccountRequest(
                "Contact Guard Test Account", null, "Thailand", null, null, null, Tier.TIER_3, null, AccountStatus.ACTIVE, null, null, null, null, null, null, null, null, null, null
        );
        MvcResult accRes = mockMvc.perform(post("/api/accounts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(accReq)))
                .andExpect(status().isCreated())
                .andReturn();
        UUID accId = UUID.fromString(objectMapper.readTree(accRes.getResponse().getContentAsString()).get("id").asText());

        CreateContactRequest contactReq = new CreateContactRequest(
                "Contact With FollowUp", accId, "Lead", null, null, Tier.TIER_3, null, null, "lead@guard.com", null, null, null, ContactStatus.ACTIVE, null, null, null, null, null, null, null, null, null, null
        );
        MvcResult contactRes = mockMvc.perform(post("/api/contacts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(contactReq)))
                .andExpect(status().isCreated())
                .andReturn();
        UUID contactId = UUID.fromString(objectMapper.readTree(contactRes.getResponse().getContentAsString()).get("id").asText());

        CreateFollowUpRequest followUpReq = new CreateFollowUpRequest(
                contactId, java.time.LocalDate.now(), 7, java.time.LocalDate.now().plusDays(7), "Open task", null, "Pending action"
        );
        MvcResult followUpRes = mockMvc.perform(post("/api/follow-ups")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(followUpReq)))
                .andExpect(status().isCreated())
                .andReturn();
        UUID followUpId = UUID.fromString(objectMapper.readTree(followUpRes.getResponse().getContentAsString()).get("id").asText());

        // Deleting contact while open follow-up exists must fail with 409 Conflict
        mockMvc.perform(delete("/api/contacts/" + contactId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isConflict());

        // Delete followUp first
        mockMvc.perform(delete("/api/follow-ups/" + followUpId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        // Now deleting contact succeeds
        mockMvc.perform(delete("/api/contacts/" + contactId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        // Clean up account
        mockMvc.perform(delete("/api/accounts/" + accId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());
    }

    @Test
    void testFollowUpDeletePermissions() throws Exception {
        // Create Member A and Member B
        com.rin.sagasia.entity.User userA = userRepository.findByEmail("memberA@test.com").orElseGet(() ->
                userRepository.save(com.rin.sagasia.entity.User.builder()
                        .name("Member A")
                        .email("memberA@test.com")
                        .password(passwordEncoder.encode("Pass@123"))
                        .role(Role.MEMBER)
                        .status(UserStatus.ACTIVE)
                        .build()));

        com.rin.sagasia.entity.User userB = userRepository.findByEmail("memberB@test.com").orElseGet(() ->
                userRepository.save(com.rin.sagasia.entity.User.builder()
                        .name("Member B")
                        .email("memberB@test.com")
                        .password(passwordEncoder.encode("Pass@123"))
                        .role(Role.MEMBER)
                        .status(UserStatus.ACTIVE)
                        .build()));

        MvcResult loginA = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("memberA@test.com", "Pass@123"))))
                .andExpect(status().isOk())
                .andReturn();
        String tokenA = objectMapper.readTree(loginA.getResponse().getContentAsString()).get("accessToken").asText();

        MvcResult loginB = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("memberB@test.com", "Pass@123"))))
                .andExpect(status().isOk())
                .andReturn();
        String tokenB = objectMapper.readTree(loginB.getResponse().getContentAsString()).get("accessToken").asText();

        // Admin creates contact
        CreateAccountRequest accReq = new CreateAccountRequest(
                "Perm Test Account", null, "Singapore", null, null, null, Tier.TIER_1, null, AccountStatus.ACTIVE, null, null, null, null, null, null, null, null, null, null
        );
        MvcResult accRes = mockMvc.perform(post("/api/accounts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(accReq)))
                .andExpect(status().isCreated())
                .andReturn();
        UUID accId = UUID.fromString(objectMapper.readTree(accRes.getResponse().getContentAsString()).get("id").asText());

        CreateContactRequest contactReq = new CreateContactRequest(
                "Perm Contact", accId, "VP", null, null, Tier.TIER_1, null, null, "perm@contact.com", null, null, null, ContactStatus.ACTIVE, null, null, null, null, null, null, null, null, null, null
        );
        MvcResult contactRes = mockMvc.perform(post("/api/contacts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(contactReq)))
                .andExpect(status().isCreated())
                .andReturn();
        UUID contactId = UUID.fromString(objectMapper.readTree(contactRes.getResponse().getContentAsString()).get("id").asText());

        // Admin creates follow-up assigned to Member A
        CreateFollowUpRequest fuReq = new CreateFollowUpRequest(
                contactId, java.time.LocalDate.now(), 7, java.time.LocalDate.now().plusDays(7), "Task for A", userA.getId(), "Action A"
        );
        MvcResult fuRes = mockMvc.perform(post("/api/follow-ups")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(fuReq)))
                .andExpect(status().isCreated())
                .andReturn();
        UUID fuId = UUID.fromString(objectMapper.readTree(fuRes.getResponse().getContentAsString()).get("id").asText());

        // Member B attempts to delete Member A's follow-up -> 403 Forbidden
        mockMvc.perform(delete("/api/follow-ups/" + fuId)
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isForbidden());

        // Member A deletes own follow-up -> 204 No Content
        mockMvc.perform(delete("/api/follow-ups/" + fuId)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isNoContent());

        // Clean up
        mockMvc.perform(delete("/api/contacts/" + contactId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/accounts/" + accId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());
    }

    @Test
    void testAccountDeletePermissions() throws Exception {
        com.rin.sagasia.entity.User userA = userRepository.findByEmail("memberA@test.com").orElseGet(() ->
                userRepository.save(com.rin.sagasia.entity.User.builder()
                        .name("Member A")
                        .email("memberA@test.com")
                        .password(passwordEncoder.encode("Pass@123"))
                        .role(Role.MEMBER)
                        .status(UserStatus.ACTIVE)
                        .build()));

        com.rin.sagasia.entity.User userB = userRepository.findByEmail("memberB@test.com").orElseGet(() ->
                userRepository.save(com.rin.sagasia.entity.User.builder()
                        .name("Member B")
                        .email("memberB@test.com")
                        .password(passwordEncoder.encode("Pass@123"))
                        .role(Role.MEMBER)
                        .status(UserStatus.ACTIVE)
                        .build()));

        MvcResult loginA = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("memberA@test.com", "Pass@123"))))
                .andExpect(status().isOk())
                .andReturn();
        String tokenA = objectMapper.readTree(loginA.getResponse().getContentAsString()).get("accessToken").asText();

        MvcResult loginB = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("memberB@test.com", "Pass@123"))))
                .andExpect(status().isOk())
                .andReturn();
        String tokenB = objectMapper.readTree(loginB.getResponse().getContentAsString()).get("accessToken").asText();

        // 1. Account owned by Member A
        CreateAccountRequest accReqA = new CreateAccountRequest(
                "Account Owned By A " + System.currentTimeMillis(), null, "Thailand", null, null, null, Tier.TIER_1, userA.getId(), AccountStatus.ACTIVE, null, null, null, null, null, null, null, null, null, null
        );
        MvcResult accResA = mockMvc.perform(post("/api/accounts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(accReqA)))
                .andExpect(status().isCreated())
                .andReturn();
        UUID accIdA = UUID.fromString(objectMapper.readTree(accResA.getResponse().getContentAsString()).get("id").asText());

        // Member B (non-owner) tries to delete Member A's account -> 403 Forbidden
        mockMvc.perform(delete("/api/accounts/" + accIdA)
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isForbidden());

        // Member A owns it but Members can't delete accounts (account.delete is Admin only) -> 403
        mockMvc.perform(delete("/api/accounts/" + accIdA)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isForbidden());

        // 2. Admin can delete an account owned by Member B
        CreateAccountRequest accReqB = new CreateAccountRequest(
                "Account Owned By B " + System.currentTimeMillis(), null, "Thailand", null, null, null, Tier.TIER_1, userB.getId(), AccountStatus.ACTIVE, null, null, null, null, null, null, null, null, null, null
        );
        MvcResult accResB = mockMvc.perform(post("/api/accounts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(accReqB)))
                .andExpect(status().isCreated())
                .andReturn();
        UUID accIdB = UUID.fromString(objectMapper.readTree(accResB.getResponse().getContentAsString()).get("id").asText());

        // Admin deletes it -> 204 No Content
        mockMvc.perform(delete("/api/accounts/" + accIdB)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());
    }

    @Test
    void testContactDeletePermissions() throws Exception {
        com.rin.sagasia.entity.User userA = userRepository.findByEmail("memberA@test.com").orElseGet(() ->
                userRepository.save(com.rin.sagasia.entity.User.builder()
                        .name("Member A")
                        .email("memberA@test.com")
                        .password(passwordEncoder.encode("Pass@123"))
                        .role(Role.MEMBER)
                        .status(UserStatus.ACTIVE)
                        .build()));

        com.rin.sagasia.entity.User userB = userRepository.findByEmail("memberB@test.com").orElseGet(() ->
                userRepository.save(com.rin.sagasia.entity.User.builder()
                        .name("Member B")
                        .email("memberB@test.com")
                        .password(passwordEncoder.encode("Pass@123"))
                        .role(Role.MEMBER)
                        .status(UserStatus.ACTIVE)
                        .build()));

        MvcResult loginA = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("memberA@test.com", "Pass@123"))))
                .andExpect(status().isOk())
                .andReturn();
        String tokenA = objectMapper.readTree(loginA.getResponse().getContentAsString()).get("accessToken").asText();

        MvcResult loginB = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("memberB@test.com", "Pass@123"))))
                .andExpect(status().isOk())
                .andReturn();
        String tokenB = objectMapper.readTree(loginB.getResponse().getContentAsString()).get("accessToken").asText();

        CreateAccountRequest accReq = new CreateAccountRequest(
                "Contact Perm Parent " + System.currentTimeMillis(), null, "Thailand", null, null, null, Tier.TIER_1, null, AccountStatus.ACTIVE, null, null, null, null, null, null, null, null, null, null
        );
        MvcResult accRes = mockMvc.perform(post("/api/accounts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(accReq)))
                .andExpect(status().isCreated())
                .andReturn();
        UUID accId = UUID.fromString(objectMapper.readTree(accRes.getResponse().getContentAsString()).get("id").asText());

        // Contact owned by Member A
        CreateContactRequest contactReqA = new CreateContactRequest(
                "Contact For A", accId, "VP", null, null, Tier.TIER_1, null, null, "contactA." + System.currentTimeMillis() + "@test.com", null, null, null, ContactStatus.ACTIVE, null, userA.getId(), null, null, null, null, null, null, null, null
        );
        MvcResult contactResA = mockMvc.perform(post("/api/contacts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(contactReqA)))
                .andExpect(status().isCreated())
                .andReturn();
        UUID contactIdA = UUID.fromString(objectMapper.readTree(contactResA.getResponse().getContentAsString()).get("id").asText());

        // Member B (non-owner) tries to delete Member A's contact -> 403 Forbidden
        mockMvc.perform(delete("/api/contacts/" + contactIdA)
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isForbidden());

        // Member A owns it but Members can't delete contacts (contact.delete) -> 403
        mockMvc.perform(delete("/api/contacts/" + contactIdA)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isForbidden());

        // Contact owned by Member B
        CreateContactRequest contactReqB = new CreateContactRequest(
                "Contact For B", accId, "VP", null, null, Tier.TIER_1, null, null, "contactB." + System.currentTimeMillis() + "@test.com", null, null, null, ContactStatus.ACTIVE, null, userB.getId(), null, null, null, null, null, null, null, null
        );
        MvcResult contactResB = mockMvc.perform(post("/api/contacts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(contactReqB)))
                .andExpect(status().isCreated())
                .andReturn();
        UUID contactIdB = UUID.fromString(objectMapper.readTree(contactResB.getResponse().getContentAsString()).get("id").asText());

        // Admin can delete it -> 204 No Content
        mockMvc.perform(delete("/api/contacts/" + contactIdB)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/contacts/" + contactIdA)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        // Clean up parent account
        mockMvc.perform(delete("/api/accounts/" + accId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());
    }
}
