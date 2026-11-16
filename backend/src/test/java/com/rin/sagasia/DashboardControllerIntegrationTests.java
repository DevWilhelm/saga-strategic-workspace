package com.rin.sagasia;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rin.sagasia.dto.LoginRequest;
import com.rin.sagasia.entity.*;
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

import java.time.LocalDate;

import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@DirtiesContext
class DashboardControllerIntegrationTests {

    private static final String INACTIVE_SERVICE = "Retired Test Service";

    @Autowired
    private WebApplicationContext webApplicationContext;

    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private FollowUpRepository followUpRepository;

    @Autowired
    private ContactRepository contactRepository;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private BusinessLineRepository businessLineRepository;

    private String token;
    private User testUser;
    private Category testCategory;
    private Account testAccount;
    private Contact testContactHot;
    private Contact testContactWarm;

    @BeforeEach
    void setUp() throws Exception {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(springSecurity())
                .build();
        this.objectMapper.findAndRegisterModules();

        followUpRepository.deleteAll();
        contactRepository.deleteAll();
        accountRepository.deleteAll();
        categoryRepository.deleteAll();

        testUser = userRepository.findByEmail("admin@test.com").orElseGet(() ->
                userRepository.save(User.builder()
                        .name("Administrator")
                        .email("admin@test.com")
                        .password(passwordEncoder.encode("Test@123"))
                        .role(Role.ADMIN)
                        .status(UserStatus.ACTIVE)
                        .build())
        );

        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("admin@test.com", "Test@123"))))
                .andExpect(status().isOk())
                .andReturn();
        token = objectMapper.readTree(loginResult.getResponse().getContentAsString())
                .get("accessToken").asText();

        // The category's name differs from the service's on purpose: the dashboard's Service filter
        // and "Accounts by Service" chart must use the service (business line), never the category.
        testCategory = categoryRepository.save(Category.builder()
                .name("Regional Hospital Group")
                .description("Hospital groups")
                .status(CommonStatus.ACTIVE)
                .build());
        BusinessLine financialMa = businessLineRepository.findByNameIgnoreCase("Financial / M&A").orElseThrow();
        // Every seeded service is active; add an inactive one to check it is left out.
        if (businessLineRepository.findByNameIgnoreCase(INACTIVE_SERVICE).isEmpty()) {
            businessLineRepository.save(BusinessLine.builder()
                    .name(INACTIVE_SERVICE)
                    .status(CommonStatus.INACTIVE)
                    .hasDealSide(false)
                    .build());
        }

        testAccount = accountRepository.save(Account.builder()
                .name("Kyoto Biopharma")
                .country("Japan")
                .businessLine("Financial / M&A")
                .businessLineEntity(financialMa)
                .category(testCategory)
                .tier(Tier.TIER_1)
                .dealSide(DealSide.BUY_SIDE)
                .owner(testUser)
                .status(AccountStatus.ACTIVE)
                .build());

        testContactHot = contactRepository.save(Contact.builder()
                .name("Dr. Kenji Sato")
                .company(testAccount)
                .tier(Tier.TIER_1)
                .relationshipStatus(RelationshipStatus.HOT)
                .status(ContactStatus.ACTIVE)
                .owner(testUser)
                .targetRole("Chief Scientific Officer")
                .email("kenji@kyotobio.jp")
                .isClosed(false)
                .createdDate(LocalDate.now().minusDays(10))
                .build());

        testContactWarm = contactRepository.save(Contact.builder()
                .name("Yuki Tanaka")
                .company(testAccount)
                .tier(Tier.TIER_2)
                .relationshipStatus(RelationshipStatus.WARM)
                .status(ContactStatus.ACTIVE)
                .owner(testUser)
                .targetRole("Director of BD")
                .email("yuki@kyotobio.jp")
                .isClosed(false)
                .createdDate(LocalDate.now().minusDays(40))
                .build());

        // Overdue follow up for Dr. Kenji Sato
        followUpRepository.save(FollowUp.builder()
                .contact(testContactHot)
                .owner(testUser)
                .action("Partnership discussion follow-up")
                .dueDate(LocalDate.now().minusDays(2))
                .lastContactedDate(LocalDate.now().minusDays(6))
                .build());

        // Upcoming follow up for Yuki Tanaka
        followUpRepository.save(FollowUp.builder()
                .contact(testContactWarm)
                .owner(testUser)
                .action("Send proposal draft")
                .dueDate(LocalDate.now().plusDays(3))
                .lastContactedDate(LocalDate.now().minusDays(35))
                .build());
    }

    @AfterEach
    void tearDown() {
        followUpRepository.deleteAll();
        contactRepository.deleteAll();
        accountRepository.deleteAll();
        categoryRepository.deleteAll();
    }

    @Test
    void testGetKpis() throws Exception {
        mockMvc.perform(get("/api/dashboard/kpis")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAccounts", is(1)))
                .andExpect(jsonPath("$.peopleNamed", is(2)))
                .andExpect(jsonPath("$.meetings", is(1))) // 1 HOT contact
                .andExpect(jsonPath("$.overdueCount", is(1))); // 1 overdue follow up
    }

    @Test
    void testGetOutreachFunnel() throws Exception {
        mockMvc.perform(get("/api/dashboard/funnel")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[0].stage", is("TO_CONTACT")))
                .andExpect(jsonPath("$[0].count", is(2)))
                .andExpect(jsonPath("$[1].stage", is("CONTACTED")))
                .andExpect(jsonPath("$[2].stage", is("INTERVIEWED")))
                .andExpect(jsonPath("$[3].stage", is("MEETINGS")))
                .andExpect(jsonPath("$[3].count", is(1)));
    }

    @Test
    void testGetFollowUps() throws Exception {
        mockMvc.perform(get("/api/dashboard/follow-ups")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].status_category", is("OVERDUE")))
                .andExpect(jsonPath("$[0].contact_name", is("Dr. Kenji Sato")))
                .andExpect(jsonPath("$[0].company_name", is("Kyoto Biopharma")));
    }

    @Test
    void testGetCharts() throws Exception {
        mockMvc.perform(get("/api/dashboard/charts")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.relationshipTemperature", hasSize(3)))
                .andExpect(jsonPath("$.accountsByTier", hasSize(3)))
                .andExpect(jsonPath("$.dealSideDistribution", hasSize(2)))
                .andExpect(jsonPath("$.dealSideDistribution[0].count", is(1))); // 1 BUY_SIDE
    }

    @Test
    void testGetPriorityContacts() throws Exception {
        mockMvc.perform(get("/api/dashboard/priority-contacts")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1))) // Only Dr. Kenji Sato is TIER_1 and open
                .andExpect(jsonPath("$[0].name", is("Dr. Kenji Sato")))
                .andExpect(jsonPath("$[0].tier", is("TIER_1")))
                .andExpect(jsonPath("$[0].relationship_status", is("HOT")));
    }

    @Test
    void testGetRecentAccounts() throws Exception {
        mockMvc.perform(get("/api/dashboard/recent-accounts")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].name", is("Kyoto Biopharma")))
                .andExpect(jsonPath("$[0].category", is("Regional Hospital Group")));
    }

    @Test
    void testGetFilterOptions() throws Exception {
        mockMvc.perform(get("/api/dashboard/filter-options")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.businessLines[0]", is("All services")))
                .andExpect(jsonPath("$.businessLines", hasItem("Financial / M&A")))
                // Categories are not services; inactive services are left out.
                .andExpect(jsonPath("$.businessLines", not(hasItem("Regional Hospital Group"))))
                .andExpect(jsonPath("$.businessLines", not(hasItem(INACTIVE_SERVICE))))
                .andExpect(jsonPath("$.countries", hasItem("Japan")))
                .andExpect(jsonPath("$.tiers", hasSize(3)))
                .andExpect(jsonPath("$.dealSides", hasSize(2)));
    }

    @Test
    void testGetStaleContacts() throws Exception {
        mockMvc.perform(get("/api/dashboard/stale-contacts")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$[0].reason", is("OVER_30_DAYS"))); // Yuki Tanaka last contacted 35 days ago
    }

    @Test
    void testGetAccountsByCategory() throws Exception {
        mockMvc.perform(get("/api/dashboard/accounts-by-category")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(1))))
                // One bar per active service, counted by service; categories never appear.
                .andExpect(jsonPath("$[?(@.category == 'Financial / M&A')].count", contains(1)))
                .andExpect(jsonPath("$[?(@.category == 'Strategy & Growth')].count", contains(0)))
                .andExpect(jsonPath("$[?(@.category == 'Regional Hospital Group')]", empty()))
                .andExpect(jsonPath("$[?(@.category == '" + INACTIVE_SERVICE + "')]", empty()));
    }

    @Test
    void testServiceFilterMatchesTheServiceNotTheCategory() throws Exception {
        mockMvc.perform(get("/api/dashboard/kpis").param("businessLine", "Financial / M&A")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAccounts", is(1)));
        mockMvc.perform(get("/api/dashboard/kpis").param("businessLine", "Regional Hospital Group")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAccounts", is(0)));
        mockMvc.perform(get("/api/dashboard/kpis").param("businessLine", "All services")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAccounts", is(1)));
    }

    @Test
    void testFilterValuesMatchTheFormatsTheOldInMemoryFilterAccepted() throws Exception {
        // The account is Financial / M&A, Japan, TIER_1, BUY_SIDE. The filters run in SQL now.
        String[][] matching = {
                {"tier", "TIER_1"}, {"tier", "Tier 1"}, {"tier", "ALL"},
                {"dealSide", "BUY_SIDE"}, {"dealSide", "Buy-Side"}, {"dealSide", "buy side"},
                {"country", "japan"}, {"businessLine", "financial / m&a"},
        };
        for (String[] p : matching) {
            mockMvc.perform(get("/api/dashboard/kpis").param(p[0], p[1])
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalAccounts", is(1)));
        }
        String[][] notMatching = {
                {"tier", "TIER_2"}, {"tier", "TIER_9"}, {"dealSide", "Sell-Side"},
                {"country", "Thailand"}, {"ownerId", "not-a-uuid"},
                {"ownerId", java.util.UUID.randomUUID().toString()},
        };
        for (String[] p : notMatching) {
            mockMvc.perform(get("/api/dashboard/kpis").param(p[0], p[1])
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalAccounts", is(0)));
        }
        mockMvc.perform(get("/api/dashboard/kpis").param("ownerId", testUser.getId().toString())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAccounts", is(1)));
    }

    @Test
    void testGetAccountsPerOwner() throws Exception {
        mockMvc.perform(get("/api/dashboard/accounts-per-owner")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$[0].account_count", is(1)))
                .andExpect(jsonPath("$[0].overdue_count", is(1)));
    }

    @Test
    void testFilterParams_CountryFilter() throws Exception {
        // Querying for Singapore returns 0 accounts
        mockMvc.perform(get("/api/dashboard/kpis?country=Singapore")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAccounts", is(0)))
                .andExpect(jsonPath("$.peopleNamed", is(0)));

        // Querying for Japan returns 1 account
        mockMvc.perform(get("/api/dashboard/kpis?country=Japan")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAccounts", is(1)));
    }
}
