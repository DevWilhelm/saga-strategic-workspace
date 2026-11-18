package com.rin.sagasia;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rin.sagasia.dto.*;
import com.rin.sagasia.enums.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDate;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class CrmCrudIntegrationTests {

    @Autowired
    private WebApplicationContext webApplicationContext;

    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private static String adminToken;
    private static UUID adminId;
    private static UUID categoryId;
    private static UUID subCategoryId;
    private static UUID serviceId;
    private static UUID accountId;
    private static UUID contactId;
    private static UUID followUpId;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(springSecurity())
                .build();
        this.objectMapper.findAndRegisterModules();
    }

    private String getAdminToken() throws Exception {
        if (adminToken == null) {
            LoginRequest loginRequest = new LoginRequest("admin@test.com", "Test@123");
            MvcResult result = mockMvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(loginRequest)))
                    .andExpect(status().isOk())
                    .andReturn();
            adminToken = objectMapper.readTree(result.getResponse().getContentAsString())
                    .get("accessToken").asText();
            String idStr = objectMapper.readTree(result.getResponse().getContentAsString())
                    .get("user").get("id").asText();
            adminId = UUID.fromString(idStr);
        }
        return adminToken;
    }

    // ==========================================
    // 1. CATEGORY CRUD
    // ==========================================

    @Test
    @Order(1)
    void shouldCreateCategory() throws Exception {
        String token = getAdminToken();
        CreateCategoryRequest request = new CreateCategoryRequest("Technology", "Tech companies", CommonStatus.ACTIVE);

        MvcResult result = mockMvc.perform(post("/api/categories")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.name").value("Technology"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andReturn();

        categoryId = UUID.fromString(objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asText());
    }

    @Test
    @Order(2)
    void shouldGetCategoryByIdAndList() throws Exception {
        String token = getAdminToken();

        mockMvc.perform(get("/api/categories/" + categoryId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Technology"));

        mockMvc.perform(get("/api/categories")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    @Order(3)
    void shouldUpdateCategory() throws Exception {
        String token = getAdminToken();
        UpdateCategoryRequest request = new UpdateCategoryRequest("Technology Updated", "Tech & Software", CommonStatus.ACTIVE);

        mockMvc.perform(put("/api/categories/" + categoryId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Technology Updated"));
    }

    // ==========================================
    // 2. SUB-CATEGORY CRUD
    // ==========================================

    @Test
    @Order(4)
    void shouldCreateSubCategory() throws Exception {
        String token = getAdminToken();
        CreateSubCategoryRequest request = new CreateSubCategoryRequest("Fintech", categoryId, "Financial Tech", CommonStatus.ACTIVE);

        MvcResult result = mockMvc.perform(post("/api/sub-categories")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.name").value("Fintech"))
                .andExpect(jsonPath("$.categoryId").value(categoryId.toString()))
                .andReturn();

        subCategoryId = UUID.fromString(objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asText());
    }

    @Test
    @Order(5)
    void shouldGetSubCategoryByIdAndList() throws Exception {
        String token = getAdminToken();

        mockMvc.perform(get("/api/sub-categories/" + subCategoryId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Fintech"));

        mockMvc.perform(get("/api/sub-categories/by-category/" + categoryId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    @Order(6)
    void shouldUpdateSubCategory() throws Exception {
        String token = getAdminToken();
        UpdateSubCategoryRequest request = new UpdateSubCategoryRequest("Fintech & Payments", categoryId, "Updated", CommonStatus.ACTIVE);

        mockMvc.perform(put("/api/sub-categories/" + subCategoryId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Fintech & Payments"));
    }

    // ==========================================
    // 3. SERVICE CRUD
    // ==========================================

    @Test
    @Order(7)
    void shouldCreateService() throws Exception {
        String token = getAdminToken();
        CreateServiceRequest request = new CreateServiceRequest("M&A Advisory", "Mergers and acquisitions", CommonStatus.ACTIVE);

        MvcResult result = mockMvc.perform(post("/api/services")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.name").value("M&A Advisory"))
                .andReturn();

        serviceId = UUID.fromString(objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asText());
    }

    @Test
    @Order(8)
    void shouldGetServiceByIdAndList() throws Exception {
        String token = getAdminToken();

        mockMvc.perform(get("/api/services/" + serviceId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("M&A Advisory"));

        mockMvc.perform(get("/api/services")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    @Order(9)
    void shouldUpdateService() throws Exception {
        String token = getAdminToken();
        UpdateServiceRequest request = new UpdateServiceRequest("M&A Advisory Global", "Global deals", CommonStatus.ACTIVE);

        mockMvc.perform(put("/api/services/" + serviceId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("M&A Advisory Global"));
    }

    // ==========================================
    // 4. ACCOUNT CRUD
    // ==========================================

    @Test
    @Order(10)
    void shouldCreateAccount() throws Exception {
        String token = getAdminToken();
        CreateAccountRequest request = new CreateAccountRequest(
                "Acme Global Corp",
                "Technology",
                "Singapore",
                "https://acme.com",
                categoryId,
                subCategoryId,
                Tier.TIER_1,
                adminId,
                AccountStatus.ACTIVE,
                DealSide.BUY_SIDE,
                serviceId,
                "REF-001",
                500L,
                "Seed $5M",
                "VIP Client",
                adminId,
                LocalDate.now(),
                adminId,
                LocalDate.now()
        );

        MvcResult result = mockMvc.perform(post("/api/accounts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.name").value("Acme Global Corp"))
                .andExpect(jsonPath("$.tier").value("TIER_1"))
                .andExpect(jsonPath("$.dealSide").value("BUY_SIDE"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.categoryId").value(categoryId.toString()))
                .andExpect(jsonPath("$.subCategoryId").value(subCategoryId.toString()))
                .andExpect(jsonPath("$.serviceId").value(serviceId.toString()))
                .andReturn();

        accountId = UUID.fromString(objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asText());
    }

    @Test
    @Order(11)
    void shouldGetAccountByIdAndList() throws Exception {
        String token = getAdminToken();

        mockMvc.perform(get("/api/accounts/" + accountId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Acme Global Corp"));

        mockMvc.perform(get("/api/accounts")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());

        mockMvc.perform(get("/api/accounts/by-owner/" + adminId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    @Order(12)
    void shouldUpdateAccount() throws Exception {
        String token = getAdminToken();
        UpdateAccountRequest request = new UpdateAccountRequest(
                "Acme Global Enterprises",
                "Technology & Media",
                "Singapore",
                "https://acme-global.com",
                categoryId,
                subCategoryId,
                Tier.TIER_2,
                adminId,
                AccountStatus.ACTIVE,
                DealSide.BUY_SIDE,
                serviceId,
                "REF-001-UPD",
                600L,
                "Series A $10M",
                "Updated VIP Client",
                adminId,
                LocalDate.now()
        );

        mockMvc.perform(put("/api/accounts/" + accountId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Acme Global Enterprises"))
                .andExpect(jsonPath("$.tier").value("TIER_2"));
    }

    // ==========================================
    // 5. CONTACT CRUD
    // ==========================================

    @Test
    @Order(13)
    void shouldCreateContact() throws Exception {
        String token = getAdminToken();
        CreateContactRequest request = new CreateContactRequest(
                "Alice Tan",
                accountId,
                "Chief Executive Officer",
                "C-Level",
                "CEO, Strategy",
                Tier.TIER_1,
                "alice-tan-sg",
                "https://linkedin.com/in/alicetan",
                "alice.tan@acme.com",
                "+6591234567",
                "Acquisition strategy",
                ContactStatus.ACTIVE,
                "Quarterly review",
                adminId,
                "Key contact",
                RelationshipStatus.HOT,
                false,
                "Priority 1",
                adminId,
                LocalDate.now(),
                adminId,
                LocalDate.now()
        );

        MvcResult result = mockMvc.perform(post("/api/contacts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.name").value("Alice Tan"))
                .andExpect(jsonPath("$.companyId").value(accountId.toString()))
                .andExpect(jsonPath("$.relationshipStatus").value("HOT"))
                .andExpect(jsonPath("$.isClosed").value(false))
                .andReturn();

        contactId = UUID.fromString(objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asText());
    }

    @Test
    @Order(14)
    void shouldGetContactByIdAndList() throws Exception {
        String token = getAdminToken();

        mockMvc.perform(get("/api/contacts/" + contactId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Alice Tan"));

        mockMvc.perform(get("/api/contacts/by-company/" + accountId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());

        mockMvc.perform(get("/api/contacts/by-owner/" + adminId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    @Order(15)
    void shouldUpdateContact() throws Exception {
        String token = getAdminToken();
        UpdateContactRequest request = new UpdateContactRequest(
                "Alice Tan-Lee",
                accountId,
                "Group CEO",
                "C-Level Decision Maker",
                "CEO, Board",
                Tier.TIER_1,
                "alice-tan-lee",
                "https://linkedin.com/in/alicetanlee",
                "alice.tanlee@acme.com",
                "+6591234568",
                "Acquisition expansion",
                ContactStatus.ACTIVE,
                "Final signing",
                adminId,
                "Receptive",
                RelationshipStatus.HOT,
                true,
                "Deal closed",
                adminId,
                LocalDate.now()
        );

        mockMvc.perform(put("/api/contacts/" + contactId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Alice Tan-Lee"))
                .andExpect(jsonPath("$.isClosed").value(true));
    }

    // ==========================================
    // 6. FOLLOW-UP CRUD
    // ==========================================

    @Test
    @Order(16)
    void shouldCreateFollowUp() throws Exception {
        String token = getAdminToken();
        CreateFollowUpRequest request = new CreateFollowUpRequest(
                contactId,
                LocalDate.now(),
                7,
                LocalDate.now().plusDays(7),
                "Review commercial contract drafts",
                adminId,
                "Send email with redline draft"
        );

        MvcResult result = mockMvc.perform(post("/api/follow-ups")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.contactId").value(contactId.toString()))
                .andExpect(jsonPath("$.period").value(7))
                .andReturn();

        followUpId = UUID.fromString(objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asText());
    }

    @Test
    @Order(17)
    void shouldGetFollowUpByIdAndList() throws Exception {
        String token = getAdminToken();

        mockMvc.perform(get("/api/follow-ups/" + followUpId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(followUpId.toString()));

        mockMvc.perform(get("/api/follow-ups/by-contact/" + contactId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());

        mockMvc.perform(get("/api/follow-ups/by-owner/" + adminId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    @Order(18)
    void shouldUpdateFollowUp() throws Exception {
        String token = getAdminToken();
        UpdateFollowUpRequest request = new UpdateFollowUpRequest(
                contactId,
                LocalDate.now(),
                14,
                LocalDate.now().plusDays(14),
                "Contract finalized",
                adminId,
                "Prepare signature docs"
        );

        mockMvc.perform(put("/api/follow-ups/" + followUpId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.period").value(14))
                .andExpect(jsonPath("$.action").value("Prepare signature docs"));
    }

    // ==========================================
    // 7. CLEANUP / DELETE TESTS
    // ==========================================

    @Test
    @Order(19)
    void shouldDeleteEntitiesInReverseOrder() throws Exception {
        String token = getAdminToken();

        // 1. Delete follow-up
        mockMvc.perform(delete("/api/follow-ups/" + followUpId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        // Verify gone
        mockMvc.perform(get("/api/follow-ups/" + followUpId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());

        // 2. Delete contact
        mockMvc.perform(delete("/api/contacts/" + contactId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        // 3. Delete account
        mockMvc.perform(delete("/api/accounts/" + accountId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        // 4. Delete service (deactivate first)
        mockMvc.perform(delete("/api/services/" + serviceId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isConflict());

        mockMvc.perform(put("/api/services/" + serviceId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateServiceRequest("M&A Advisory Global", "Global deals", CommonStatus.INACTIVE))))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/services/" + serviceId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        // 5. Delete sub-category (deactivate first)
        mockMvc.perform(delete("/api/sub-categories/" + subCategoryId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isConflict());

        mockMvc.perform(put("/api/sub-categories/" + subCategoryId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateSubCategoryRequest("Fintech & Payments", categoryId, "Updated", CommonStatus.INACTIVE))))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/sub-categories/" + subCategoryId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        // 6. Delete category (deactivate first)
        mockMvc.perform(delete("/api/categories/" + categoryId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isConflict());

        mockMvc.perform(put("/api/categories/" + categoryId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateCategoryRequest("Financial Services Updated", "Updated desc", CommonStatus.INACTIVE))))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/categories/" + categoryId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());
    }
}

