package com.rin.sagasia;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rin.sagasia.dto.CreateAccountRequest;
import com.rin.sagasia.dto.CreateBusinessLineRequest;
import com.rin.sagasia.dto.LoginRequest;
import com.rin.sagasia.dto.StatusUpdateRequest;
import com.rin.sagasia.dto.UpdateBusinessLineRequest;
import com.rin.sagasia.entity.Account;
import com.rin.sagasia.entity.BusinessLine;
import com.rin.sagasia.entity.User;
import com.rin.sagasia.enums.AccountStatus;
import com.rin.sagasia.enums.CommonStatus;
import com.rin.sagasia.enums.DealSide;
import com.rin.sagasia.enums.Role;
import com.rin.sagasia.enums.UserStatus;
import com.rin.sagasia.repository.AccountRepository;
import com.rin.sagasia.repository.BusinessLineRepository;
import com.rin.sagasia.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@org.springframework.test.annotation.DirtiesContext
class BusinessLineControllerIntegrationTests {

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private BusinessLineRepository businessLineRepository;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ObjectMapper objectMapper;

    private MockMvc mockMvc;
    private String adminToken;
    private String memberToken;
    private User adminUser;
    private User memberUser;

    @BeforeEach
    void setUp() throws Exception {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(springSecurity())
                .build();

        adminUser = userRepository.findByEmail("admin-bl-test@sagasia.com").orElseGet(() ->
                userRepository.save(User.builder()
                        .name("Admin User")
                        .email("admin-bl-test@sagasia.com")
                        .password(passwordEncoder.encode("Password@123"))
                        .role(Role.ADMIN)
                        .status(UserStatus.ACTIVE)
                        .build())
        );

        memberUser = userRepository.findByEmail("member-bl-test@sagasia.com").orElseGet(() ->
                userRepository.save(User.builder()
                        .name("Member User")
                        .email("member-bl-test@sagasia.com")
                        .password(passwordEncoder.encode("Password@123"))
                        .role(Role.MEMBER)
                        .status(UserStatus.ACTIVE)
                        .build())
        );

        MvcResult adminLogin = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("admin-bl-test@sagasia.com", "Password@123"))))
                .andExpect(status().isOk())
                .andReturn();
        adminToken = "Bearer " + objectMapper.readTree(adminLogin.getResponse().getContentAsString())
                .get("accessToken").asText();

        MvcResult memberLogin = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("member-bl-test@sagasia.com", "Password@123"))))
                .andExpect(status().isOk())
                .andReturn();
        memberToken = "Bearer " + objectMapper.readTree(memberLogin.getResponse().getContentAsString())
                .get("accessToken").asText();
    }

    @Test
    void shouldListBusinessLinesAsAdminWithFiltersAndSorting() throws Exception {
        mockMvc.perform(get("/api/business-lines")
                        .header("Authorization", adminToken)
                        .param("page", "0")
                        .param("size", "10")
                        .param("sort", "name,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.totalElements", greaterThanOrEqualTo(5)))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(10));

        // Search q=Digital
        mockMvc.perform(get("/api/business-lines")
                        .header("Authorization", adminToken)
                        .param("q", "Digital"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].name", hasItem("Digital Transformation")))
                .andExpect(jsonPath("$.content[*].name", not(hasItem("Strategy & Growth"))));

        // Filter status=INACTIVE (every seeded service is active, so add an inactive one)
        inactiveService();
        mockMvc.perform(get("/api/business-lines")
                        .header("Authorization", adminToken)
                        .param("status", "INACTIVE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].name", hasItem(INACTIVE_SERVICE)))
                .andExpect(jsonPath("$.content", everyItem(hasEntry("status", "INACTIVE"))));

        // Filter hasDealSide=true
        mockMvc.perform(get("/api/business-lines")
                        .header("Authorization", adminToken)
                        .param("hasDealSide", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", everyItem(hasEntry("hasDealSide", true))));
    }

    @Test
    void shouldDenyListingBusinessLinesForMember() throws Exception {
        mockMvc.perform(get("/api/business-lines")
                        .header("Authorization", memberToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldAllowMemberToGetActiveOptions() throws Exception {
        inactiveService();
        mockMvc.perform(get("/api/business-lines/options")
                        .header("Authorization", memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$", hasItem(hasEntry("name", "Strategy & Growth"))))
                .andExpect(jsonPath("$", not(hasItem(hasEntry("name", INACTIVE_SERVICE)))));
    }

    @Test
    void shouldSeedTheClientServices() {
        // The client's services, as on sagasiaconsulting.com/services.
        for (String name : List.of("Strategy & Growth", "Financial / M&A", "Digital Transformation",
                "Operational Transformation", "Customized Services")) {
            BusinessLine service = businessLineRepository.findByNameIgnoreCase(name)
                    .orElseThrow(() -> new AssertionError("Service not seeded: " + name));
            assertEquals(CommonStatus.ACTIVE, service.getStatus(), name);
        }
        // Financial / M&A is the one service on the FA pipeline, and it has a deal side.
        BusinessLine fa = businessLineRepository.findByNameIgnoreCase("Financial / M&A").orElseThrow();
        assertEquals(Boolean.TRUE, fa.getHasDealSide());
        assertEquals(List.of(fa.getId()), businessLineRepository.findAll().stream()
                .filter(b -> Boolean.TRUE.equals(b.getUsesFaPipeline()))
                .map(BusinessLine::getId)
                .toList());
    }

    @Test
    void shouldGetBusinessLineById() throws Exception {
        BusinessLine financialMa = businessLineRepository.findByNameIgnoreCase("Financial / M&A")
                .orElseThrow();

        mockMvc.perform(get("/api/business-lines/" + financialMa.getId())
                        .header("Authorization", adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(financialMa.getId().toString()))
                .andExpect(jsonPath("$.name").value("Financial / M&A"))
                .andExpect(jsonPath("$.hasDealSide").value(true))
                .andExpect(jsonPath("$.accountCount").isNumber());
    }

    @Test
    void shouldReturn404ForUnknownBusinessLineId() throws Exception {
        mockMvc.perform(get("/api/business-lines/" + UUID.randomUUID())
                        .header("Authorization", adminToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void shouldCreateBusinessLineSuccessfully() throws Exception {
        CreateBusinessLineRequest request = new CreateBusinessLineRequest(
                "Biotechnology & Genomics",
                "Gene therapies, bioinformatics, and precision medicine mandates.",
                CommonStatus.ACTIVE,
                true
        );

        mockMvc.perform(post("/api/business-lines")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Biotechnology & Genomics"))
                .andExpect(jsonPath("$.hasDealSide").value(true))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.accountCount").value(0));
    }

    @Test
    void shouldRejectDuplicateBusinessLineNameWith409() throws Exception {
        CreateBusinessLineRequest request = new CreateBusinessLineRequest(
                "STRATEGY & GROWTH", // case-insensitive duplicate of a seeded service
                "Duplicate description",
                CommonStatus.ACTIVE,
                false
        );

        mockMvc.perform(post("/api/business-lines")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.field").value("name"))
                .andExpect(jsonPath("$.errors[0].field").value("name"));
    }

    @Test
    void shouldUpdateBusinessLine() throws Exception {
        BusinessLine bl = businessLineRepository.save(BusinessLine.builder()
                .name("Old Line Name")
                .description("Old Desc")
                .status(CommonStatus.ACTIVE)
                .hasDealSide(false)
                .build());

        UpdateBusinessLineRequest updateReq = new UpdateBusinessLineRequest(
                "New Line Name",
                "New Desc",
                CommonStatus.ACTIVE,
                false,
                null
        );

        mockMvc.perform(put("/api/business-lines/" + bl.getId())
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("New Line Name"))
                .andExpect(jsonPath("$.description").value("New Desc"));
    }

    @Test
    void shouldRequireConfirmationWhenDisablingDealSideWithAffectedAccounts() throws Exception {
        // Create a business line with deal side = true
        BusinessLine bl = businessLineRepository.save(BusinessLine.builder()
                .name("Fintech & Payments")
                .description("Fintech deals")
                .status(CommonStatus.ACTIVE)
                .hasDealSide(true)
                .build());

        // Create an account attached to this line with deal side = BUY_SIDE
        Account acc = accountRepository.save(Account.builder()
                .name("Fintech Client Ltd")
                .businessLineEntity(bl)
                .businessLine(bl.getName())
                .dealSide(DealSide.BUY_SIDE)
                .status(AccountStatus.ACTIVE)
                .build());

        // Attempt to disable deal side without confirmClearDealSide
        UpdateBusinessLineRequest reqWithoutConfirm = new UpdateBusinessLineRequest(
                "Fintech & Payments",
                "Fintech deals",
                CommonStatus.ACTIVE,
                false,
                false
        );

        mockMvc.perform(put("/api/business-lines/" + bl.getId())
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reqWithoutConfirm)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.affectedAccounts").value(1));

        // Now confirm clearing deal side
        UpdateBusinessLineRequest reqWithConfirm = new UpdateBusinessLineRequest(
                "Fintech & Payments",
                "Fintech deals",
                CommonStatus.ACTIVE,
                false,
                true
        );

        mockMvc.perform(put("/api/business-lines/" + bl.getId())
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reqWithConfirm)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasDealSide").value(false));

        // Verify account's dealSide was cleared to null
        Account refreshed = accountRepository.findById(acc.getId()).orElseThrow();
        org.junit.jupiter.api.Assertions.assertNull(refreshed.getDealSide());
    }

    @Test
    void shouldToggleBusinessLineStatus() throws Exception {
        BusinessLine bl = businessLineRepository.save(BusinessLine.builder()
                .name("Logistics & Supply")
                .status(CommonStatus.ACTIVE)
                .hasDealSide(false)
                .build());

        // Toggle from ACTIVE to INACTIVE (no body)
        mockMvc.perform(patch("/api/business-lines/" + bl.getId() + "/status")
                        .header("Authorization", adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INACTIVE"));

        // Set back to ACTIVE with body
        mockMvc.perform(patch("/api/business-lines/" + bl.getId() + "/status")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new StatusUpdateRequest(CommonStatus.ACTIVE))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    void shouldEnforceDealSideRuleOnAccountCreation() throws Exception {
        // Financial / M&A has hasDealSide == true -> dealSide is required
        CreateAccountRequest missingDealSideReq = new CreateAccountRequest(
                "Deal Account Invalid",
                "Financial / M&A",
                "Thailand",
                null,
                null,
                null,
                null,
                null,
                null,
                null, // dealSide missing!
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null
        );

        mockMvc.perform(post("/api/accounts")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(missingDealSideReq)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("dealSide"))
                .andExpect(jsonPath("$.errors[0].message", containsString("Deal side is required")));

        // Strategy & Growth has hasDealSide == false -> dealSide must be null
        CreateAccountRequest prohibitedDealSideReq = new CreateAccountRequest(
                "Strategy Account Invalid",
                "Strategy & Growth",
                "Thailand",
                null,
                null,
                null,
                null,
                null,
                null,
                DealSide.BUY_SIDE, // dealSide prohibited!
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null
        );

        mockMvc.perform(post("/api/accounts")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(prohibitedDealSideReq)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("dealSide"))
                .andExpect(jsonPath("$.errors[0].message", containsString("Deal side is not allowed")));
    }

    private static final String INACTIVE_SERVICE = "Archived Test Service";

    /** Every seeded service is active; the status tests need an inactive one. */
    private void inactiveService() {
        if (businessLineRepository.findByNameIgnoreCase(INACTIVE_SERVICE).isEmpty()) {
            businessLineRepository.save(BusinessLine.builder()
                    .name(INACTIVE_SERVICE)
                    .description("A retired service, for the status filter tests.")
                    .status(CommonStatus.INACTIVE)
                    .hasDealSide(false)
                    .build());
        }
    }
}
