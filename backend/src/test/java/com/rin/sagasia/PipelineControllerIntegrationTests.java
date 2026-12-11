package com.rin.sagasia;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rin.sagasia.dto.*;
import com.rin.sagasia.entity.*;
import com.rin.sagasia.entity.Service;
import com.rin.sagasia.enums.*;
import com.rin.sagasia.repository.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@DirtiesContext
class PipelineControllerIntegrationTests {

    @Autowired
    private WebApplicationContext webApplicationContext;

    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private OpportunityRepository opportunityRepository;

    @Autowired
    private OpportunityStageHistoryRepository opportunityStageHistoryRepository;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private ContactRepository contactRepository;

    @Autowired
    private ServiceRepository serviceRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private SubCategoryRepository subCategoryRepository;

    @Autowired
    private FollowUpRepository followUpRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private String adminToken;
    private String memberToken;
    private User adminUser;
    private User memberUser;
    private Account testAccount;
    private Contact testContact;
    private Service testService;
    private Category testCategory;

    @BeforeEach
    void setUp() throws Exception {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(springSecurity())
                .build();
        this.objectMapper.findAndRegisterModules();

        // Clean tables
        followUpRepository.deleteAll();
        opportunityStageHistoryRepository.deleteAll();
        opportunityRepository.deleteAll();
        contactRepository.deleteAll();
        accountRepository.deleteAll();
        serviceRepository.deleteAll();
        subCategoryRepository.deleteAll();
        categoryRepository.deleteAll();

        // Create Users
        adminUser = userRepository.findByEmail("admin@test.com").orElseGet(() ->
                userRepository.save(User.builder()
                        .name("Administrator")
                        .email("admin@test.com")
                        .password(passwordEncoder.encode("Test@123"))
                        .role(Role.ADMIN)
                        .status(UserStatus.ACTIVE)
                        .build())
        );

        memberUser = userRepository.findByEmail("member@test.com").orElseGet(() ->
                userRepository.save(User.builder()
                        .name("Member User")
                        .email("member@test.com")
                        .password(passwordEncoder.encode("Member@123"))
                        .role(Role.MEMBER)
                        .status(UserStatus.ACTIVE)
                        .build())
        );

        // Get admin token
        MvcResult adminLogin = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("admin@test.com", "Test@123"))))
                .andExpect(status().isOk())
                .andReturn();
        adminToken = objectMapper.readTree(adminLogin.getResponse().getContentAsString())
                .get("accessToken").asText();

        // Get member token
        MvcResult memberLogin = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("member@test.com", "Member@123"))))
                .andExpect(status().isOk())
                .andReturn();
        memberToken = objectMapper.readTree(memberLogin.getResponse().getContentAsString())
                .get("accessToken").asText();

        // Create Category, Service, Account, Contact
        testCategory = categoryRepository.save(Category.builder()
                .name("Healthcare")
                .description("Healthcare industry")
                .status(CommonStatus.ACTIVE)
                .build());

        testService = serviceRepository.save(Service.builder()
                .name("Strategic Partnerships")
                .description("Advisory service")
                .status(CommonStatus.ACTIVE)
                .build());

        testAccount = accountRepository.save(Account.builder()
                .name("Siam Care")
                .country("Thailand")
                .businessLine("Financial / M&A")
                .category(testCategory)
                .owner(adminUser)
                .status(AccountStatus.ACTIVE)
                .tier(Tier.TIER_1)
                .dealSide(DealSide.BUY_SIDE)
                .stage("PRELIMINARY")
                .build());

        testContact = contactRepository.save(Contact.builder()
                .name("Dr. Somchai P.")
                .company(testAccount)
                .owner(adminUser)
                .status(ContactStatus.ACTIVE)
                .stage("INTERVIEWED")
                .tier(Tier.TIER_1)
                .relationshipStatus(RelationshipStatus.HOT)
                .isClosed(false)
                .build());
    }

    @AfterEach
    void tearDown() {
        followUpRepository.deleteAll();
        opportunityStageHistoryRepository.deleteAll();
        opportunityRepository.deleteAll();
        contactRepository.deleteAll();
        accountRepository.deleteAll();
        serviceRepository.deleteAll();
        subCategoryRepository.deleteAll();
        categoryRepository.deleteAll();
    }

    @Test
    void testCreateOpportunity_Success() throws Exception {
        CreateOpportunityRequest request = new CreateOpportunityRequest(
                testContact.getId(),
                testService.getId(),
                "Siam Care – Strategic Partnerships",
                Currency.USD,
                new BigDecimal("3500000"),
                LocalDate.now().plusDays(45),
                null,
                null,
                "Board review in mid-December.",
                false
        );

        MvcResult result = mockMvc.perform(post("/api/opportunities")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name", is("Siam Care – Strategic Partnerships")))
                .andExpect(jsonPath("$.stage", is("QUALIFIED")))
                .andExpect(jsonPath("$.effectiveProbability", is(20)))
                .andExpect(jsonPath("$.value").value(3500000))
                .andExpect(jsonPath("$.weightedValue").value(700000))
                .andExpect(jsonPath("$.accountName", is("Siam Care")))
                .andExpect(jsonPath("$.contactName", is("Dr. Somchai P.")))
                .andExpect(jsonPath("$.serviceName", is("Strategic Partnerships")))
                .andReturn();

        // Verify account stage updated to INTERVIEWED
        Account updatedAcc = accountRepository.findById(testAccount.getId()).orElseThrow();
        assertEquals("INTERVIEWED", updatedAcc.getStage());

        // Verify history row exists
        String oppIdStr = objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asText();
        mockMvc.perform(get("/api/opportunities/" + oppIdStr + "/history")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].toStage", is("QUALIFIED")));
    }

    @Test
    void testCreateOpportunity_DuplicateRule() throws Exception {
        CreateOpportunityRequest request = new CreateOpportunityRequest(
                testContact.getId(),
                testService.getId(),
                null,
                Currency.USD,
                new BigDecimal("2000000"),
                LocalDate.now().plusDays(30),
                null,
                null,
                null,
                false
        );

        // First creation succeeds
        mockMvc.perform(post("/api/opportunities")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());

        // Second creation without allowDuplicate returns 409 Conflict
        mockMvc.perform(post("/api/opportunities")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.field", is("businessLineId")));

        // Third creation with allowDuplicate=true succeeds
        CreateOpportunityRequest allowDupReq = new CreateOpportunityRequest(
                testContact.getId(),
                testService.getId(),
                null,
                Currency.USD,
                new BigDecimal("2000000"),
                LocalDate.now().plusDays(30),
                null,
                null,
                null,
                true
        );

        mockMvc.perform(post("/api/opportunities")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(allowDupReq)))
                .andExpect(status().isCreated());
    }

    @Test
    void testCreateOpportunity_NonInterviewedOrInactiveContact() throws Exception {
        Contact preliminaryContact = contactRepository.save(Contact.builder()
                .name("Preliminary Contact")
                .company(testAccount)
                .owner(adminUser)
                .status(ContactStatus.ACTIVE)
                .stage("PRELIMINARY")
                .build());

        CreateOpportunityRequest request = new CreateOpportunityRequest(
                preliminaryContact.getId(),
                testService.getId(),
                null,
                Currency.USD,
                new BigDecimal("1000000"),
                LocalDate.now().plusDays(10),
                null,
                null,
                null,
                false
        );

        mockMvc.perform(post("/api/opportunities")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message", containsString("Only interviewed contacts")));
    }

    @Test
    void testChangeStage_WonAndLostFlows() throws Exception {
        // Create USD deal
        CreateOpportunityRequest request = new CreateOpportunityRequest(
                testContact.getId(),
                testService.getId(),
                "Cross Border USD Deal",
                Currency.USD,
                new BigDecimal("100000"),
                LocalDate.now().plusDays(30),
                null,
                null,
                null,
                false
        );

        MvcResult createRes = mockMvc.perform(post("/api/opportunities")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn();

        String dealId = objectMapper.readTree(createRes.getResponse().getContentAsString()).get("id").asText();

        // 1. Move to PROPOSAL
        mockMvc.perform(post("/api/opportunities/" + dealId + "/stage")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ChangeStageRequest(
                                OpportunityStage.PROPOSAL, null, null, null, "Moved to proposal"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stage", is("PROPOSAL")))
                .andExpect(jsonPath("$.proposalDate", notNullValue()));

        // 2. Same stage transition returns 422
        mockMvc.perform(post("/api/opportunities/" + dealId + "/stage")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ChangeStageRequest(
                                OpportunityStage.PROPOSAL, null, null, null, null
                        ))))
                .andExpect(status().isUnprocessableEntity());

        // 3. Move to WON requires finalValue > 0 and closedDate
        mockMvc.perform(post("/api/opportunities/" + dealId + "/stage")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ChangeStageRequest(
                                OpportunityStage.WON, null, null, null, null
                        ))))
                .andExpect(status().isBadRequest());

        // Move to WON with valid data -> locks exchange rate 35.0
        mockMvc.perform(post("/api/opportunities/" + dealId + "/stage")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ChangeStageRequest(
                                OpportunityStage.WON,
                                new BigDecimal("95000"),
                                LocalDate.now(),
                                null,
                                "Deal won and signed"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stage", is("WON")))
                .andExpect(jsonPath("$.finalValue").value(95000))
                .andExpect(jsonPath("$.value").value(95000));

        // 5. Won deal fields cannot be edited via patch except note
        mockMvc.perform(patch("/api/opportunities/" + dealId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateOpportunityRequest(
                                "Renamed Deal", null, null, null, null, null, null, null
                        ))))
                .andExpect(status().isUnprocessableEntity());

        // Note can be edited
        mockMvc.perform(patch("/api/opportunities/" + dealId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateOpportunityRequest(
                                null, null, null, null, null, null, null, "Updated note for won deal"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.note", is("Updated note for won deal")));

        // 6. Member cannot reopen won deal
        mockMvc.perform(post("/api/opportunities/" + dealId + "/stage")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ChangeStageRequest(
                                OpportunityStage.QUALIFIED, null, null, null, "Try reopening"
                        ))))
                .andExpect(status().isForbidden());

        // Admin can reopen won deal -> clears finalValue, closedDate, exchangeRate
        mockMvc.perform(post("/api/opportunities/" + dealId + "/stage")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ChangeStageRequest(
                                OpportunityStage.QUALIFIED, null, null, null, "Reopened by admin"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stage", is("QUALIFIED")))
                .andExpect(jsonPath("$.finalValue").doesNotExist())
                .andExpect(jsonPath("$.closedDate").doesNotExist());
    }

    @Test
    void testBoardAndSummaryEndpoints() throws Exception {
        // Create 2 open deals
        CreateOpportunityRequest d1 = new CreateOpportunityRequest(
                testContact.getId(), testService.getId(), "Deal 1", Currency.USD,
                new BigDecimal("1000000"), LocalDate.now().plusDays(20), 20, null, null, true
        );
        CreateOpportunityRequest d2 = new CreateOpportunityRequest(
                testContact.getId(), testService.getId(), "Deal 2", Currency.USD,
                new BigDecimal("2000000"), LocalDate.now().plusDays(40), 50, null, null, true
        );
        mockMvc.perform(post("/api/opportunities")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(d1)))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/opportunities")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(d2)))
                .andExpect(status().isCreated());

        // Test Board
        mockMvc.perform(get("/api/opportunities/board")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.columns", hasSize(5)))
                .andExpect(jsonPath("$.columns[0].stage", is("QUALIFIED")))
                .andExpect(jsonPath("$.columns[0].count", is(2)))
                .andExpect(jsonPath("$.columns[0].value", is(3000000)));

        // Test Summary
        mockMvc.perform(get("/api/opportunities/summary")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openCount", is(2)))
                .andExpect(jsonPath("$.pipelineValue", is(3000000)));

        // Test Paged List
        mockMvc.perform(get("/api/opportunities?page=0&size=10")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(2)))
                .andExpect(jsonPath("$.content", hasSize(2)));
    }

    @Test
    void winRateAndClosedColumnsCountDealsOfAnyDate() throws Exception {
        // SPEC.md, section 13: a deal won 200 days ago and one lost 100 days ago both count.
        for (String name : List.of("Old win", "Old loss")) {
            mockMvc.perform(post("/api/opportunities")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(new CreateOpportunityRequest(
                                    testContact.getId(), testService.getId(), name, Currency.USD,
                                    new BigDecimal("100000"), LocalDate.now().plusDays(20), 20, null, null, true))))
                    .andExpect(status().isCreated());
        }
        for (Opportunity o : opportunityRepository.findAll()) {
            boolean won = o.getName().equals("Old win");
            o.setStage(won ? OpportunityStage.WON : OpportunityStage.LOST);
            if (won) o.setFinalValue(new BigDecimal("100000"));
            o.setCreatedDate(LocalDate.now().minusDays(260));
            o.setClosedDate(LocalDate.now().minusDays(won ? 200 : 100));
            o.setStageChangedDate(o.getClosedDate());
            opportunityRepository.save(o);
        }

        mockMvc.perform(get("/api/opportunities/summary").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wonCount", is(1)))
                .andExpect(jsonPath("$.lostCount", is(1)))
                .andExpect(jsonPath("$.winRate", is(50.0)))
                .andExpect(jsonPath("$.averageCycleDays", is(60.0)))
                .andExpect(jsonPath("$.closedWithinDays").doesNotExist());
        mockMvc.perform(get("/api/opportunities/board").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.columns[3].stage", is("WON")))
                .andExpect(jsonPath("$.columns[3].count", is(1)))
                .andExpect(jsonPath("$.columns[4].count", is(1)));

        // A window can still be asked for.
        mockMvc.perform(get("/api/opportunities/summary?closedWithinDays=150").header("Authorization", "Bearer " + adminToken))
                .andExpect(jsonPath("$.wonCount", is(0)))
                .andExpect(jsonPath("$.lostCount", is(1)))
                .andExpect(jsonPath("$.closedWithinDays", is(150)));
    }

    @Test
    void testDeleteOpportunity() throws Exception {
        CreateOpportunityRequest req = new CreateOpportunityRequest(
                testContact.getId(), testService.getId(), "Deal to Delete", Currency.USD,
                new BigDecimal("500000"), LocalDate.now().plusDays(15), null, null, null, true
        );
        MvcResult res = mockMvc.perform(post("/api/opportunities")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn();

        String id = objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asText();

        // Delete deal
        mockMvc.perform(delete("/api/opportunities/" + id)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        // Verify 404
        mockMvc.perform(get("/api/opportunities/" + id)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound());
    }
}
