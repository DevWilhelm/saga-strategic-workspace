package com.rin.sagasia;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rin.sagasia.dto.ChangeStageRequest;
import com.rin.sagasia.dto.CreateOpportunityRequest;
import com.rin.sagasia.dto.LoginRequest;
import com.rin.sagasia.dto.UpdateOpportunityRequest;
import com.rin.sagasia.entity.Account;
import com.rin.sagasia.entity.BusinessLine;
import com.rin.sagasia.entity.Category;
import com.rin.sagasia.entity.Contact;
import com.rin.sagasia.entity.Opportunity;
import com.rin.sagasia.entity.Service;
import com.rin.sagasia.entity.SubCategory;
import com.rin.sagasia.entity.User;
import com.rin.sagasia.enums.AccountStatus;
import com.rin.sagasia.enums.CommonStatus;
import com.rin.sagasia.enums.ContactStatus;
import com.rin.sagasia.enums.OpportunityStage;
import com.rin.sagasia.enums.PipelineKind;
import com.rin.sagasia.enums.Role;
import com.rin.sagasia.enums.UserStatus;
import com.rin.sagasia.repository.AccountRepository;
import com.rin.sagasia.repository.BusinessLineRepository;
import com.rin.sagasia.repository.CategoryRepository;
import com.rin.sagasia.repository.ContactRepository;
import com.rin.sagasia.repository.FollowUpRepository;
import com.rin.sagasia.repository.OpportunityRepository;
import com.rin.sagasia.repository.OpportunityStageHistoryRepository;
import com.rin.sagasia.repository.ServiceRepository;
import com.rin.sagasia.repository.SubCategoryRepository;
import com.rin.sagasia.repository.UserRepository;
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
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@DirtiesContext
class FaPipelineControllerIntegrationTests {

    @Autowired
    private WebApplicationContext webApplicationContext;

    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private OpportunityRepository opportunityRepository;

    @Autowired
    private FollowUpRepository followUpRepository;

    @Autowired
    private OpportunityStageHistoryRepository opportunityStageHistoryRepository;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private ContactRepository contactRepository;

    @Autowired
    private BusinessLineRepository businessLineRepository;

    @Autowired
    private ServiceRepository serviceRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private SubCategoryRepository subCategoryRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private String adminToken;
    private String memberToken;
    private User adminUser;
    private User memberUser;
    private Account account;
    private Contact nonInterviewedContact;
    private Contact interviewedContact;
    private BusinessLine faBusinessLine;
    private BusinessLine generalBusinessLine;

    @BeforeEach
    void setUp() throws Exception {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(springSecurity())
                .build();

        followUpRepository.deleteAll();   // other test classes may leave follow-ups on contacts in a shared context
        opportunityStageHistoryRepository.deleteAll();
        opportunityRepository.deleteAll();
        contactRepository.deleteAll();
        accountRepository.deleteAll();

        adminUser = userRepository.findByEmail("admin@sagasia.com").orElseGet(() ->
                userRepository.save(User.builder()
                        .email("admin@sagasia.com")
                        .password(passwordEncoder.encode("Password123!"))
                        .name("Admin User")
                        .displayName("Admin")
                        .username("admin_test")
                        .role(Role.ADMIN)
                        .status(UserStatus.ACTIVE)
                        .build())
        );

        memberUser = userRepository.findByEmail("member@sagasia.com").orElseGet(() ->
                userRepository.save(User.builder()
                        .email("member@sagasia.com")
                        .password(passwordEncoder.encode("Password123!"))
                        .name("Member User")
                        .displayName("Member")
                        .username("member_test")
                        .role(Role.MEMBER)
                        .status(UserStatus.ACTIVE)
                        .build())
        );

        adminToken = obtainToken("admin@sagasia.com", "Password123!");
        memberToken = obtainToken("member@sagasia.com", "Password123!");

        faBusinessLine = businessLineRepository.findByNameIgnoreCase("Financial / M&A").orElseGet(() ->
                businessLineRepository.save(BusinessLine.builder()
                        .name("Financial / M&A")
                        .description("Strategic transactions and capital raising")
                        .status(CommonStatus.ACTIVE)
                        .hasDealSide(true)
                        .usesFaPipeline(true)
                        .build())
        );

        generalBusinessLine = businessLineRepository.findByNameIgnoreCase("Strategy & Growth").orElseGet(() ->
                businessLineRepository.save(BusinessLine.builder()
                        .name("Strategy & Growth")
                        .description("Corporate Strategy Consulting")
                        .status(CommonStatus.ACTIVE)
                        .hasDealSide(false)
                        .usesFaPipeline(false)
                        .build())
        );

        Category category = categoryRepository.findAll().stream().findFirst().orElseGet(() ->
                categoryRepository.save(Category.builder().name("General Category").status(CommonStatus.ACTIVE).build())
        );

        SubCategory subCategory = subCategoryRepository.findAll().stream().findFirst().orElseGet(() ->
                subCategoryRepository.save(SubCategory.builder().name("General SubCategory").category(category).status(CommonStatus.ACTIVE).build())
        );

        account = accountRepository.save(Account.builder()
                .name("Saigon Pearl")
                .stage("PRELIMINARY")
                .status(AccountStatus.ACTIVE)
                .category(category)
                .subCategory(subCategory)
                .businessLineEntity(faBusinessLine)
                .businessLine(faBusinessLine.getName())
                .owner(adminUser)
                .build());

        nonInterviewedContact = contactRepository.save(Contact.builder()
                .name("Nguyen Van A")
                .stage("PRELIMINARY")
                .status(ContactStatus.ACTIVE)
                .company(account)
                .owner(adminUser)
                .build());

        interviewedContact = contactRepository.save(Contact.builder()
                .name("Tran Thi B")
                .stage("INTERVIEWED")
                .status(ContactStatus.ACTIVE)
                .company(account)
                .owner(adminUser)
                .build());
    }

    @AfterEach
    void tearDown() {
        opportunityStageHistoryRepository.deleteAll();
        opportunityRepository.deleteAll();
        contactRepository.deleteAll();
        accountRepository.deleteAll();
    }

    private String obtainToken(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest(email, password))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .get("accessToken").asText();
    }

    @Test
    void createFaDeal_startsFromNonInterviewedContact_withoutModifyingAccountStage() throws Exception {
        CreateOpportunityRequest request = new CreateOpportunityRequest(
                nonInterviewedContact.getId(),
                PipelineKind.FA,
                OpportunityStage.OUTREACH,
                null,
                null,
                "Saigon Pearl – Growth Funding",
                null,
                null,
                null,
                new BigDecimal("8000000"),
                new BigDecimal("160000"),
                new BigDecimal("25"),
                null,
                adminUser.getId(),
                "Initial Outreach",
                true
        );

        mockMvc.perform(post("/api/opportunities")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.pipeline").value("FA"))
                .andExpect(jsonPath("$.stage").value("OUTREACH"))
                .andExpect(jsonPath("$.businessLineName").value("Financial / M&A"))
                .andExpect(jsonPath("$.projectValue").value(8000000))
                .andExpect(jsonPath("$.projectFee").value(160000))
                .andExpect(jsonPath("$.commissionPercent").value(25))
                .andExpect(jsonPath("$.estimatedValue").value(40000)) // 160,000 * 25% = 40,000
                .andExpect(jsonPath("$.value").value(40000))
                .andExpect(jsonPath("$.effectiveProbability").value(5)) // OUTREACH is 5%
                .andExpect(jsonPath("$.weightedValue").value(2000.0)); // 40,000 * 5% = 2,000

        // Account stage should remain PRELIMINARY
        Account reloaded = accountRepository.findById(account.getId()).orElseThrow();
        assertEquals("PRELIMINARY", reloaded.getStage());
    }

    @Test
    void createFaDeal_unpricedCommissionDefaultsToZero() throws Exception {
        CreateOpportunityRequest request = new CreateOpportunityRequest(
                nonInterviewedContact.getId(),
                PipelineKind.FA,
                null,
                null,
                null,
                "Saigon Pearl – Early Talks",
                null,
                null,
                null,
                new BigDecimal("5000000"),
                null,
                null,
                null,
                adminUser.getId(),
                "Fee not agreed yet",
                true
        );

        mockMvc.perform(post("/api/opportunities")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.pipeline").value("FA"))
                .andExpect(jsonPath("$.stage").value("OUTREACH"))
                .andExpect(jsonPath("$.value").value(0))
                .andExpect(jsonPath("$.weightedValue").value(0.0));
    }

    @Test
    void createFaDeal_canStartAtLaterOpenStage_butNotAtWon() throws Exception {
        CreateOpportunityRequest meetingReq = new CreateOpportunityRequest(
                nonInterviewedContact.getId(),
                PipelineKind.FA,
                OpportunityStage.MEETING,
                null,
                null,
                "Deal in Meeting",
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                adminUser.getId(),
                null,
                true
        );

        mockMvc.perform(post("/api/opportunities")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(meetingReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.stage").value("MEETING"))
                .andExpect(jsonPath("$.effectiveProbability").value(25)); // MEETING is 25%

        CreateOpportunityRequest wonReq = new CreateOpportunityRequest(
                nonInterviewedContact.getId(),
                PipelineKind.FA,
                OpportunityStage.WON,
                null,
                null,
                "Deal attempting won",
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                adminUser.getId(),
                null,
                true
        );

        // Cannot start at WON; falls back to OUTREACH
        mockMvc.perform(post("/api/opportunities")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(wonReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.stage").value("OUTREACH"));
    }

    @Test
    void createFaDeal_duplicateOpenDealWarning() throws Exception {
        CreateOpportunityRequest first = new CreateOpportunityRequest(
                nonInterviewedContact.getId(),
                PipelineKind.FA,
                OpportunityStage.OUTREACH,
                null,
                null,
                "Deal 1",
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                adminUser.getId(),
                null,
                true
        );

        mockMvc.perform(post("/api/opportunities")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(first)))
                .andExpect(status().isCreated());

        // Same account, allowDuplicate false -> 409 Conflict
        CreateOpportunityRequest second = new CreateOpportunityRequest(
                interviewedContact.getId(),
                PipelineKind.FA,
                OpportunityStage.OUTREACH,
                null,
                null,
                "Deal 2",
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                adminUser.getId(),
                null,
                false
        );

        mockMvc.perform(post("/api/opportunities")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(second)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.field").value("contactId"))
                .andExpect(jsonPath("$.message").value(containsString("already has an open FA deal")));
    }

    @Test
    void createFaDeal_validatesProjectFeeAndCommissionPercent() throws Exception {
        CreateOpportunityRequest invalid = new CreateOpportunityRequest(
                nonInterviewedContact.getId(),
                PipelineKind.FA,
                OpportunityStage.OUTREACH,
                null,
                null,
                "Invalid values",
                null,
                null,
                null,
                null,
                new BigDecimal("-5"),
                new BigDecimal("120"),
                null,
                adminUser.getId(),
                null,
                true
        );

        mockMvc.perform(post("/api/opportunities")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", containsInAnyOrder("projectFee", "commissionPercent")));
    }

    @Test
    void generalPipeline_rejectsFaBusinessLine() throws Exception {
        CreateOpportunityRequest request = new CreateOpportunityRequest(
                interviewedContact.getId(),
                PipelineKind.GENERAL,
                null,
                faBusinessLine.getId(),
                null,
                "General deal using FA business line",
                null,
                new BigDecimal("50000"),
                LocalDate.now().plusMonths(1),
                null,
                null,
                null,
                null,
                adminUser.getId(),
                null,
                true
        );

        mockMvc.perform(post("/api/opportunities")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("businessLineId"))
                .andExpect(jsonPath("$.errors[0].message").value("Choose a service."));
    }

    @Test
    void crossPipelineStageTransition_isRejected() throws Exception {
        Opportunity faOpp = opportunityRepository.save(Opportunity.builder()
                .name("FA Deal")
                .pipeline(PipelineKind.FA)
                .account(account)
                .contact(nonInterviewedContact)
                .businessLine(faBusinessLine)
                .owner(adminUser)
                .stage(OpportunityStage.CALL_SETUP)
                .estimatedValue(BigDecimal.ZERO)
                .stageChangedDate(LocalDate.now())
                .createdDate(LocalDate.now())
                .updatedDate(LocalDate.now())
                .build());

        Opportunity genOpp = opportunityRepository.save(Opportunity.builder()
                .name("General Deal")
                .pipeline(PipelineKind.GENERAL)
                .account(account)
                .contact(interviewedContact)
                .businessLine(generalBusinessLine)
                .owner(adminUser)
                .stage(OpportunityStage.QUALIFIED)
                .estimatedValue(new BigDecimal("10000"))
                .expectedCloseDate(LocalDate.now().plusDays(30))
                .stageChangedDate(LocalDate.now())
                .createdDate(LocalDate.now())
                .updatedDate(LocalDate.now())
                .build());

        // Attempting to move FA deal to PROPOSAL (General stage) -> 400 with field 'stage'
        mockMvc.perform(post("/api/opportunities/" + faOpp.getId() + "/stage")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ChangeStageRequest(OpportunityStage.PROPOSAL, null, null, null, null))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("stage"))
                .andExpect(jsonPath("$.errors[0].message").value("Choose a stage."));

        // Attempting to move General deal to MEETING (FA stage) -> 400 with field 'stage'
        mockMvc.perform(post("/api/opportunities/" + genOpp.getId() + "/stage")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ChangeStageRequest(OpportunityStage.MEETING, null, null, null, null))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("stage"))
                .andExpect(jsonPath("$.errors[0].message").value("Choose a stage."));
    }

    @Test
    void winFaDeal_requiresFeeShareAndDate_thenLocksValues() throws Exception {
        Opportunity faOpp = opportunityRepository.save(Opportunity.builder()
                .name("Hangang Biopharma – Series B")
                .pipeline(PipelineKind.FA)
                .account(account)
                .contact(nonInterviewedContact)
                .businessLine(faBusinessLine)
                .owner(adminUser)
                .stage(OpportunityStage.NEGOTIATION)
                .estimatedValue(BigDecimal.ZERO)
                .stageChangedDate(LocalDate.now())
                .createdDate(LocalDate.now())
                .updatedDate(LocalDate.now())
                .build());

        // Moving to WON without required fields
        mockMvc.perform(post("/api/opportunities/" + faOpp.getId() + "/stage")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ChangeStageRequest(OpportunityStage.WON, null, null, null, null))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", containsInAnyOrder("projectFee", "commissionPercent", "closedDate")));

        // Valid win
        ChangeStageRequest validWin = new ChangeStageRequest(
                OpportunityStage.WON,
                null,
                new BigDecimal("120000"),
                new BigDecimal("15"),
                LocalDate.now(),
                null,
                "Contract executed"
        );

        mockMvc.perform(post("/api/opportunities/" + faOpp.getId() + "/stage")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validWin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stage").value("WON"))
                .andExpect(jsonPath("$.effectiveProbability").value(100))
                .andExpect(jsonPath("$.finalValue").value(18000)) // 120,000 * 15% = 18,000
                .andExpect(jsonPath("$.value").value(18000))
                .andExpect(jsonPath("$.weightedValue").value(18000.0));

        // Once WON, deal is locked from metadata edits
        mockMvc.perform(patch("/api/opportunities/" + faOpp.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateOpportunityRequest(
                                null, null, null, null, null, null, null, new BigDecimal("130000"), null, null, null, null
                        ))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value("Won and lost deals are locked. Only the note can change."));
    }

    @Test
    void reopenWonFaDeal_preservesFeeAndShare() throws Exception {
        Opportunity faOpp = opportunityRepository.save(Opportunity.builder()
                .name("Siam Care – Hospital Sale")
                .pipeline(PipelineKind.FA)
                .account(account)
                .contact(nonInterviewedContact)
                .businessLine(faBusinessLine)
                .owner(adminUser)
                .stage(OpportunityStage.WON)
                .projectFee(new BigDecimal("300000"))
                .commissionPercent(new BigDecimal("50"))
                .finalValue(new BigDecimal("150000"))
                .estimatedValue(new BigDecimal("150000"))
                .closedDate(LocalDate.now().minusDays(5))
                .stageChangedDate(LocalDate.now().minusDays(5))
                .createdDate(LocalDate.now().minusDays(30))
                .updatedDate(LocalDate.now())
                .build());

        // Reopening deal back to NEGOTIATION
        mockMvc.perform(post("/api/opportunities/" + faOpp.getId() + "/stage")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ChangeStageRequest(OpportunityStage.NEGOTIATION, null, null, null, null))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stage").value("NEGOTIATION"))
                .andExpect(jsonPath("$.projectFee").value(300000))
                .andExpect(jsonPath("$.commissionPercent").value(50))
                .andExpect(jsonPath("$.finalValue").doesNotExist())
                .andExpect(jsonPath("$.closedDate").doesNotExist())
                .andExpect(jsonPath("$.value").value(150000)) // 300,000 * 50% = 150,000
                .andExpect(jsonPath("$.effectiveProbability").value(60)) // NEGOTIATION is 60%
                .andExpect(jsonPath("$.weightedValue").value(90000.0)); // 150,000 * 60% = 90,000
    }

    @Test
    void boardsAndSummaries_areSeparated() throws Exception {
        opportunityRepository.save(Opportunity.builder()
                .name("FA Open 1")
                .pipeline(PipelineKind.FA)
                .account(account)
                .contact(nonInterviewedContact)
                .businessLine(faBusinessLine)
                .owner(adminUser)
                .stage(OpportunityStage.MEETING)
                .projectValue(new BigDecimal("5000000"))
                .projectFee(new BigDecimal("100000"))
                .commissionPercent(new BigDecimal("20"))
                .estimatedValue(new BigDecimal("20000"))
                .stageChangedDate(LocalDate.now())
                .createdDate(LocalDate.now())
                .updatedDate(LocalDate.now())
                .build());

        opportunityRepository.save(Opportunity.builder()
                .name("General Open 1")
                .pipeline(PipelineKind.GENERAL)
                .account(account)
                .contact(interviewedContact)
                .businessLine(generalBusinessLine)
                .owner(adminUser)
                .stage(OpportunityStage.QUALIFIED)
                .estimatedValue(new BigDecimal("75000"))
                .expectedCloseDate(LocalDate.now().plusDays(45))
                .stageChangedDate(LocalDate.now())
                .createdDate(LocalDate.now())
                .updatedDate(LocalDate.now())
                .build());

        // Board for GENERAL
        mockMvc.perform(get("/api/opportunities/board?pipeline=GENERAL")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.columns.length()").value(5))
                .andExpect(jsonPath("$.columns[0].stage").value("QUALIFIED"))
                .andExpect(jsonPath("$.columns[1].stage").value("PROPOSAL"))
                .andExpect(jsonPath("$.columns[2].stage").value("NEGOTIATION"))
                .andExpect(jsonPath("$.columns[3].stage").value("WON"))
                .andExpect(jsonPath("$.columns[4].stage").value("LOST"))
                .andExpect(jsonPath("$.columns[0].items[0].pipeline").value("GENERAL"))
                .andExpect(jsonPath("$.columns[0].items[0].name").value("General Open 1"));

        // Board for FA
        mockMvc.perform(get("/api/opportunities/board?pipeline=FA")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.columns.length()").value(6))
                .andExpect(jsonPath("$.columns[0].stage").value("OUTREACH"))
                .andExpect(jsonPath("$.columns[1].stage").value("CALL_SETUP"))
                .andExpect(jsonPath("$.columns[2].stage").value("MEETING"))
                .andExpect(jsonPath("$.columns[3].stage").value("NEGOTIATION"))
                .andExpect(jsonPath("$.columns[4].stage").value("WON"))
                .andExpect(jsonPath("$.columns[5].stage").value("LOST"))
                .andExpect(jsonPath("$.columns[2].items[0].pipeline").value("FA"))
                .andExpect(jsonPath("$.columns[2].items[0].name").value("FA Open 1"));

        // Summary for FA
        mockMvc.perform(get("/api/opportunities/summary?pipeline=FA")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openCount").value(1))
                .andExpect(jsonPath("$.pipelineValue").value(20000))
                .andExpect(jsonPath("$.weightedValue").value(5000)) // 20,000 * 25% = 5,000
                .andExpect(jsonPath("$.openProjectValue").value(5000000.0))
                .andExpect(jsonPath("$.unpricedCount").value(0));

        // Summary for GENERAL
        mockMvc.perform(get("/api/opportunities/summary?pipeline=GENERAL")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openCount").value(1))
                .andExpect(jsonPath("$.pipelineValue").value(75000))
                .andExpect(jsonPath("$.weightedValue").value(15000)) // 75,000 * 20% = 15,000
                .andExpect(jsonPath("$.unpricedCount").value(0));
    }

    @Test
    void deleteBusinessLine_blocksDeletingFaBusinessLine() throws Exception {
        // Business line with usesFaPipeline == true cannot be deleted even if inactive
        faBusinessLine.setStatus(CommonStatus.INACTIVE);
        businessLineRepository.save(faBusinessLine);

        mockMvc.perform(delete("/api/business-lines/" + faBusinessLine.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("can't be deleted because the FA Pipeline depends on it")));
    }
}
