package com.rin.sagasia;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rin.sagasia.dto.*;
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
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@DirtiesContext
class FollowUpControllerIntegrationTests {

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

    private String adminToken;
    private User adminUser;
    private Contact testContact;
    private Account testAccount;

    @BeforeEach
    void setUp() throws Exception {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(springSecurity())
                .build();
        objectMapper.findAndRegisterModules();

        followUpRepository.deleteAll();
        contactRepository.deleteAll();
        accountRepository.deleteAll();
        categoryRepository.deleteAll();

        adminUser = userRepository.findByEmail("fu-admin@sagasia.com").orElseGet(() ->
                userRepository.save(User.builder()
                        .name("FollowUp Admin")
                        .email("fu-admin@sagasia.com")
                        .password(passwordEncoder.encode("Admin@123"))
                        .role(Role.ADMIN)
                        .status(UserStatus.ACTIVE)
                        .build())
        );

        Category category = categoryRepository.save(Category.builder()
                .name("Healthcare")
                .status(CommonStatus.ACTIVE)
                .build());

        testAccount = accountRepository.save(Account.builder()
                .name("Bangkok Health Group")
                .category(category)
                .status(AccountStatus.ACTIVE)
                .dealSide(DealSide.BUY_SIDE)
                .owner(adminUser)
                .build());

        testContact = contactRepository.save(Contact.builder()
                .name("Dr. Somchai")
                .company(testAccount)
                .targetRole("CEO")
                .personaCategory("Decision Maker")
                .stage("INTERVIEWED")
                .relationshipStatus(RelationshipStatus.WARM)
                .owner(adminUser)
                .build());

        LoginRequest loginRequest = new LoginRequest("fu-admin@sagasia.com", "Admin@123");
        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequest)))
                .andExpect(status().isOk())
                .andReturn();

        LoginResponse loginResponse = objectMapper.readValue(loginResult.getResponse().getContentAsString(), LoginResponse.class);
        adminToken = loginResponse.accessToken();
    }

    @AfterEach
    void tearDown() {
        followUpRepository.deleteAll();
        contactRepository.deleteAll();
        accountRepository.deleteAll();
        categoryRepository.deleteAll();
    }

    @Test
    void testCreateFollowUpDirectAndViaContactEndpoint() throws Exception {
        // 1. Direct POST /api/follow-ups
        CreateFollowUpRequest directReq = new CreateFollowUpRequest(
                testContact.getId(),
                LocalDate.now(),
                7,
                LocalDate.now().plusDays(7),
                "Direct follow-up remark",
                adminUser.getId(),
                "Review partnership proposal"
        );

        mockMvc.perform(post("/api/follow-ups")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(directReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.action").value("Review partnership proposal"))
                .andExpect(jsonPath("$.contactName").value("Dr. Somchai"))
                .andExpect(jsonPath("$.companyName").value("Bangkok Health Group"))
                .andExpect(jsonPath("$.isDone").value(false))
                .andExpect(jsonPath("$.state").value("week"));

        // 2. Nested POST /api/contacts/{contactId}/follow-ups
        CreateFollowUpRequest nestedReq = new CreateFollowUpRequest(
                null, // contactId provided in path
                LocalDate.now(),
                14,
                LocalDate.now().plusDays(14),
                "Nested remark",
                adminUser.getId(),
                "Follow up on hospital visit"
        );

        mockMvc.perform(post("/api/contacts/" + testContact.getId() + "/follow-ups")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(nestedReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.action").value("Follow up on hospital visit"))
                .andExpect(jsonPath("$.contactId").value(testContact.getId().toString()))
                .andExpect(jsonPath("$.isDone").value(false));

        // 3. GET /api/contacts/{contactId}/follow-ups
        mockMvc.perform(get("/api/contacts/" + testContact.getId() + "/follow-ups")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void testFollowUpListFiltersAndSorting() throws Exception {
        LocalDate today = LocalDate.now();

        // Create overdue item
        followUpRepository.save(FollowUp.builder()
                .contact(testContact)
                .owner(adminUser)
                .action("Action Overdue")
                .dueDate(today.minusDays(3))
                .isDone(false)
                .build());

        // Create today item
        followUpRepository.save(FollowUp.builder()
                .contact(testContact)
                .owner(adminUser)
                .action("Action Today")
                .dueDate(today)
                .isDone(false)
                .build());

        // Create week item
        followUpRepository.save(FollowUp.builder()
                .contact(testContact)
                .owner(adminUser)
                .action("Action This Week")
                .dueDate(today.plusDays(4))
                .isDone(false)
                .build());

        // Create done item
        followUpRepository.save(FollowUp.builder()
                .contact(testContact)
                .owner(adminUser)
                .action("Action Already Done")
                .dueDate(today.minusDays(5))
                .isDone(true)
                .doneDate(today.minusDays(1))
                .resultNote("Successfully signed agreement")
                .build());

        // 1. GET /api/follow-ups (default: open items only, 3 items)
        mockMvc.perform(get("/api/follow-ups")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3));

        // 2. GET /api/follow-ups?state=overdue
        mockMvc.perform(get("/api/follow-ups?state=overdue")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].action").value("Action Overdue"));

        // 3. GET /api/follow-ups?state=done
        mockMvc.perform(get("/api/follow-ups?state=done")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].action").value("Action Already Done"))
                .andExpect(jsonPath("$.content[0].isDone").value(true))
                .andExpect(jsonPath("$.content[0].resultNote").value("Successfully signed agreement"));

        // 4. Counts: overdue=1, today=1, week=1, upcoming=0, done=1, all=3
        mockMvc.perform(get("/api/follow-ups/counts")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overdue").value(1))
                .andExpect(jsonPath("$.today").value(1))
                .andExpect(jsonPath("$.week").value(1))
                .andExpect(jsonPath("$.done").value(1))
                .andExpect(jsonPath("$.all").value(3));
    }

    @Test
    void testMarkFollowUpDoneWithScheduleNext() throws Exception {
        LocalDate today = LocalDate.now();

        FollowUp followUp = followUpRepository.save(FollowUp.builder()
                .contact(testContact)
                .owner(adminUser)
                .action("Initial exploration meeting")
                .dueDate(today)
                .isDone(false)
                .build());

        MarkFollowUpDoneRequest doneRequest = new MarkFollowUpDoneRequest(
                "Met with CEO, agreed to move to term sheet phase.",
                new MarkFollowUpDoneRequest.ScheduleNextRequest(
                        today.plusDays(7),
                        "Draft and send term sheet",
                        7,
                        "Include standard exclusivity clause",
                        adminUser.getId()
                )
        );

        mockMvc.perform(patch("/api/follow-ups/" + followUp.getId() + "/done")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(doneRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isDone").value(true))
                .andExpect(jsonPath("$.doneDate").value(today.toString()))
                .andExpect(jsonPath("$.resultNote").value("Met with CEO, agreed to move to term sheet phase."))
                .andExpect(jsonPath("$.state").value("done"));

        // Verify the original item is now done in database
        FollowUp updatedOriginal = followUpRepository.findById(followUp.getId()).orElseThrow();
        assertTrue(updatedOriginal.getIsDone());
        assertEquals(today, updatedOriginal.getDoneDate());

        // Verify the next follow-up was automatically created
        assertEquals(2, followUpRepository.count());
        FollowUp scheduledNext = followUpRepository.findAll().stream()
                .filter(f -> !f.getId().equals(followUp.getId()))
                .findFirst()
                .orElseThrow();

        assertFalse(scheduledNext.getIsDone());
        assertEquals("Draft and send term sheet", scheduledNext.getAction());
        assertEquals(today.plusDays(7), scheduledNext.getDueDate());
        assertEquals(7, scheduledNext.getPeriod());
    }

    @Test
    void testUpdateAndDeleteFollowUp() throws Exception {
        LocalDate today = LocalDate.now();

        FollowUp followUp = followUpRepository.save(FollowUp.builder()
                .contact(testContact)
                .owner(adminUser)
                .action("Old Action")
                .dueDate(today.plusDays(3))
                .isDone(false)
                .build());

        // Update
        UpdateFollowUpRequest updateReq = new UpdateFollowUpRequest(
                testContact.getId(),
                today,
                10,
                today.plusDays(10),
                "Updated remark notes",
                adminUser.getId(),
                "Revised Action"
        );

        mockMvc.perform(put("/api/follow-ups/" + followUp.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.action").value("Revised Action"))
                .andExpect(jsonPath("$.period").value(10))
                .andExpect(jsonPath("$.descriptionRemark").value("Updated remark notes"));

        // Delete
        mockMvc.perform(delete("/api/follow-ups/" + followUp.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        assertFalse(followUpRepository.existsById(followUp.getId()));
    }

    @Test
    void testContactOptionsReturnsPermissionsAndMetadata() throws Exception {
        mockMvc.perform(get("/api/contacts/options")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(testContact.getId().toString()))
                .andExpect(jsonPath("$[0].name").value("Dr. Somchai"))
                .andExpect(jsonPath("$[0].companyId").value(testAccount.getId().toString()))
                .andExpect(jsonPath("$[0].companyName").value("Bangkok Health Group"))
                .andExpect(jsonPath("$[0].stage").value("INTERVIEWED"))
                .andExpect(jsonPath("$[0].ownerId").value(adminUser.getId().toString()));
    }
}
