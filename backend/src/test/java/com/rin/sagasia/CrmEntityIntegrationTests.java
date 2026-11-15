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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class CrmEntityIntegrationTests {

    @Autowired
    private WebApplicationContext webApplicationContext;

    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private static String token;
    private static UUID categoryId;
    private static UUID subCategoryId;
    private static UUID serviceId;
    private static UUID accountId;
    private static UUID contactId;
    private static UUID followUpId;

    @BeforeEach
    void setUp() {
        this.objectMapper.registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule());
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(springSecurity())
                .build();
    }

    private String getToken() throws Exception {
        if (token == null) {
            LoginRequest loginRequest = new LoginRequest("admin@test.com", "Test@123");
            MvcResult result = mockMvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(loginRequest)))
                    .andExpect(status().isOk())
                    .andReturn();
            token = objectMapper.readTree(result.getResponse().getContentAsString())
                    .get("accessToken").asText();
        }
        return token;
    }

    // --- Category CRUD ---
    @Test
    @Order(1)
    void shouldCreateCategory() throws Exception {
        String auth = getToken();
        CreateCategoryRequest req = new CreateCategoryRequest("Technology", "Tech companies", CommonStatus.ACTIVE);

        MvcResult result = mockMvc.perform(post("/api/categories")
                        .header("Authorization", "Bearer " + auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.name").value("Technology"))
                .andReturn();

        categoryId = UUID.fromString(objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asText());
    }

    @Test
    @Order(2)
    void shouldGetCategoryByIdAndList() throws Exception {
        String auth = getToken();
        mockMvc.perform(get("/api/categories/" + categoryId)
                        .header("Authorization", "Bearer " + auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Technology"));

        mockMvc.perform(get("/api/categories")
                        .header("Authorization", "Bearer " + auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    @Order(3)
    void shouldUpdateCategory() throws Exception {
        String auth = getToken();
        UpdateCategoryRequest req = new UpdateCategoryRequest("Technology & AI", "Updated desc", CommonStatus.ACTIVE);

        mockMvc.perform(put("/api/categories/" + categoryId)
                        .header("Authorization", "Bearer " + auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Technology & AI"));
    }

    // --- SubCategory CRUD ---
    @Test
    @Order(4)
    void shouldCreateSubCategory() throws Exception {
        String auth = getToken();
        CreateSubCategoryRequest req = new CreateSubCategoryRequest("Fintech", categoryId, "Financial Tech", CommonStatus.ACTIVE);

        MvcResult result = mockMvc.perform(post("/api/sub-categories")
                        .header("Authorization", "Bearer " + auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.name").value("Fintech"))
                .andExpect(jsonPath("$.categoryId").value(categoryId.toString()))
                .andReturn();

        subCategoryId = UUID.fromString(objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asText());
    }

    @Test
    @Order(5)
    void shouldGetSubCategoryAndList() throws Exception {
        String auth = getToken();
        mockMvc.perform(get("/api/sub-categories/" + subCategoryId)
                        .header("Authorization", "Bearer " + auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Fintech"));

        mockMvc.perform(get("/api/sub-categories?categoryId=" + categoryId)
                        .header("Authorization", "Bearer " + auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());
    }

    // --- Service CRUD ---
    @Test
    @Order(6)
    void shouldCreateService() throws Exception {
        String auth = getToken();
        CreateServiceRequest req = new CreateServiceRequest("Advisory", "Strategic Consulting", CommonStatus.ACTIVE);

        MvcResult result = mockMvc.perform(post("/api/services")
                        .header("Authorization", "Bearer " + auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.name").value("Advisory"))
                .andReturn();

        serviceId = UUID.fromString(objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asText());
    }

    @Test
    @Order(7)
    void shouldGetServiceAndList() throws Exception {
        String auth = getToken();
        mockMvc.perform(get("/api/services/" + serviceId)
                        .header("Authorization", "Bearer " + auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Advisory"));

        mockMvc.perform(get("/api/services")
                        .header("Authorization", "Bearer " + auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());
    }

    // --- Account CRUD ---
    @Test
    @Order(8)
    void shouldCreateAccount() throws Exception {
        String auth = getToken();
        CreateAccountRequest req = new CreateAccountRequest(
                "Saga Strategic Corp",
                "Consulting",
                "Singapore",
                "https://sagasia.com",
                categoryId,
                subCategoryId,
                Tier.TIER_1,
                null,
                AccountStatus.ACTIVE,
                DealSide.BUY_SIDE,
                serviceId,
                "REF-001",
                1001L,
                "Series A Funded",
                "Strategic account",
                null,
                LocalDate.now(),
                null,
                LocalDate.now()
        );

        MvcResult result = mockMvc.perform(post("/api/accounts")
                        .header("Authorization", "Bearer " + auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.name").value("Saga Strategic Corp"))
                .andExpect(jsonPath("$.tier").value("TIER_1"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.dealSide").value("BUY_SIDE"))
                .andExpect(jsonPath("$.categoryId").value(categoryId.toString()))
                .andExpect(jsonPath("$.serviceId").value(serviceId.toString()))
                .andReturn();

        accountId = UUID.fromString(objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asText());
    }

    @Test
    @Order(9)
    void shouldGetAccountAndListWithFilter() throws Exception {
        String auth = getToken();
        mockMvc.perform(get("/api/accounts/" + accountId)
                        .header("Authorization", "Bearer " + auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Saga Strategic Corp"));

        mockMvc.perform(get("/api/accounts?search=Saga&tier=TIER_1")
                        .header("Authorization", "Bearer " + auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.content[0].name").value("Saga Strategic Corp"));
    }

    @Test
    @Order(10)
    void shouldUpdateAccount() throws Exception {
        String auth = getToken();
        UpdateAccountRequest req = new UpdateAccountRequest(
                "Saga Strategic Global Corp",
                "Global Consulting",
                "Singapore",
                "https://sagasia.com",
                categoryId,
                subCategoryId,
                Tier.TIER_1,
                null,
                AccountStatus.ACTIVE,
                DealSide.BUY_SIDE,
                serviceId,
                "REF-001",
                1001L,
                "Series A Funded",
                "Upgraded note",
                null,
                LocalDate.now()
        );

        mockMvc.perform(put("/api/accounts/" + accountId)
                        .header("Authorization", "Bearer " + auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Saga Strategic Global Corp"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    // --- Contact CRUD ---
    @Test
    @Order(11)
    void shouldCreateContact() throws Exception {
        String auth = getToken();
        CreateContactRequest req = new CreateContactRequest(
                "Alice Johnson",
                accountId,
                "Managing Director",
                "C-Level",
                "Executive",
                Tier.TIER_1,
                "alice-johnson",
                "https://linkedin.com/in/alice-johnson",
                "alice@sagasia.com",
                "+65 8888 9999",
                "Growth Advisory",
                ContactStatus.ACTIVE,
                "Setup introductory coffee",
                null,
                "Key contact person",
                RelationshipStatus.HOT,
                false,
                "Active interest",
                null,
                LocalDate.now(),
                null,
                LocalDate.now()
        );

        MvcResult result = mockMvc.perform(post("/api/contacts")
                        .header("Authorization", "Bearer " + auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.name").value("Alice Johnson"))
                .andExpect(jsonPath("$.companyId").value(accountId.toString()))
                .andExpect(jsonPath("$.relationshipStatus").value("HOT"))
                .andReturn();

        contactId = UUID.fromString(objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asText());
    }

    @Test
    @Order(12)
    void shouldGetContactAndList() throws Exception {
        String auth = getToken();
        mockMvc.perform(get("/api/contacts/" + contactId)
                        .header("Authorization", "Bearer " + auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Alice Johnson"))
                .andExpect(jsonPath("$.companyName").value("Saga Strategic Global Corp"));

        mockMvc.perform(get("/api/contacts?companyId=" + accountId)
                        .header("Authorization", "Bearer " + auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    @Order(13)
    void shouldUpdateContact() throws Exception {
        String auth = getToken();
        UpdateContactRequest req = new UpdateContactRequest(
                "Alice Johnson",
                accountId,
                "Managing Partner",
                "C-Level",
                "Executive",
                Tier.TIER_1,
                "alice-johnson",
                "https://linkedin.com/in/alice-johnson",
                "alice@sagasia.com",
                "+65 8888 9999",
                "Growth Advisory",
                ContactStatus.ACTIVE,
                "Sent proposal",
                null,
                "Updated note",
                RelationshipStatus.HOT,
                false,
                "Proposal under review",
                null,
                LocalDate.now()
        );

        mockMvc.perform(put("/api/contacts/" + contactId)
                        .header("Authorization", "Bearer " + auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.targetRole").value("Managing Partner"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    // --- FollowUp CRUD ---
    @Test
    @Order(14)
    void shouldCreateFollowUp() throws Exception {
        String auth = getToken();
        CreateFollowUpRequest req = new CreateFollowUpRequest(
                contactId,
                LocalDate.now(),
                7,
                LocalDate.now().plusDays(7),
                "Introductory discussion completed",
                null,
                "Deliver commercial proposal"
        );

        MvcResult result = mockMvc.perform(post("/api/follow-ups")
                        .header("Authorization", "Bearer " + auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.contactId").value(contactId.toString()))
                .andExpect(jsonPath("$.action").value("Deliver commercial proposal"))
                .andReturn();

        followUpId = UUID.fromString(objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asText());
    }

    @Test
    @Order(15)
    void shouldGetFollowUpAndList() throws Exception {
        String auth = getToken();
        mockMvc.perform(get("/api/follow-ups/" + followUpId)
                        .header("Authorization", "Bearer " + auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.action").value("Deliver commercial proposal"));

        mockMvc.perform(get("/api/follow-ups?contactId=" + contactId)
                        .header("Authorization", "Bearer " + auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    @Order(16)
    void shouldUpdateFollowUp() throws Exception {
        String auth = getToken();
        UpdateFollowUpRequest req = new UpdateFollowUpRequest(
                contactId,
                LocalDate.now(),
                14,
                LocalDate.now().plusDays(14),
                "Proposal delivered",
                null,
                "Sign NDA and contract"
        );

        mockMvc.perform(put("/api/follow-ups/" + followUpId)
                        .header("Authorization", "Bearer " + auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.action").value("Sign NDA and contract"));
    }

    @Test
    @Order(17)
    void shouldDeleteEntitiesInReverseOrder() throws Exception {
        String auth = getToken();

        // Delete followUp
        mockMvc.perform(delete("/api/follow-ups/" + followUpId)
                        .header("Authorization", "Bearer " + auth))
                .andExpect(status().isNoContent());

        // Delete contact
        mockMvc.perform(delete("/api/contacts/" + contactId)
                        .header("Authorization", "Bearer " + auth))
                .andExpect(status().isNoContent());

        // Delete account
        mockMvc.perform(delete("/api/accounts/" + accountId)
                        .header("Authorization", "Bearer " + auth))
                .andExpect(status().isNoContent());

        // Active delete should be rejected with 409
        mockMvc.perform(delete("/api/services/" + serviceId)
                        .header("Authorization", "Bearer " + auth))
                .andExpect(status().isConflict());

        // Deactivate service, then delete
        mockMvc.perform(put("/api/services/" + serviceId)
                        .header("Authorization", "Bearer " + auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateServiceRequest("Advisory", "Desc", CommonStatus.INACTIVE))))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/services/" + serviceId)
                        .header("Authorization", "Bearer " + auth))
                .andExpect(status().isNoContent());

        // Deactivate subCategory, then delete
        mockMvc.perform(put("/api/sub-categories/" + subCategoryId)
                        .header("Authorization", "Bearer " + auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateSubCategoryRequest("Software", categoryId, "Desc", CommonStatus.INACTIVE))))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/sub-categories/" + subCategoryId)
                        .header("Authorization", "Bearer " + auth))
                .andExpect(status().isNoContent());

        // Deactivate category, then delete
        mockMvc.perform(put("/api/categories/" + categoryId)
                        .header("Authorization", "Bearer " + auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateCategoryRequest("Technology", "Desc", CommonStatus.INACTIVE))))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/categories/" + categoryId)
                        .header("Authorization", "Bearer " + auth))
                .andExpect(status().isNoContent());
    }
}

