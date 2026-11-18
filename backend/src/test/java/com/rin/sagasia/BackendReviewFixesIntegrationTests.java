package com.rin.sagasia;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rin.sagasia.dto.LoginRequest;
import com.rin.sagasia.entity.Account;
import com.rin.sagasia.entity.BusinessLine;
import com.rin.sagasia.entity.Contact;
import com.rin.sagasia.entity.FollowUp;
import com.rin.sagasia.repository.AccountRepository;
import com.rin.sagasia.repository.BusinessLineRepository;
import com.rin.sagasia.repository.ContactRepository;
import com.rin.sagasia.repository.FollowUpRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Regression tests for the backend review fixes: Admin role escalation, the account's Service
 * from businessLineId, and the list endpoints now filtering, sorting and paging in SQL.
 */
@SpringBootTest
@ActiveProfiles("test")
class BackendReviewFixesIntegrationTests {

    @Autowired private WebApplicationContext context;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private BusinessLineRepository businessLineRepository;
    @Autowired private AccountRepository accountRepository;
    @Autowired private ContactRepository contactRepository;
    @Autowired private FollowUpRepository followUpRepository;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    // ---------- helpers ----------

    private String login(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest(email, password))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("accessToken").asText();
    }

    private String superAdmin() throws Exception {
        return login("admin@test.com", "Test@123");
    }

    private ResultActions send(String method, String url, String token, Object body) throws Exception {
        var builder = switch (method) {
            case "POST" -> post(url);
            case "PUT" -> put(url);
            default -> get(url);
        };
        builder.header("Authorization", "Bearer " + token);
        if (body != null) {
            builder.contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body));
        }
        return mockMvc.perform(builder);
    }

    private JsonNode json(ResultActions actions) throws Exception {
        return objectMapper.readTree(actions.andReturn().getResponse().getContentAsString());
    }

    private Map<String, Object> user(String name, String email, String role, UUID managerId) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", name);
        body.put("email", email);
        body.put("username", email.substring(0, email.indexOf('@')));
        body.put("password", "Secret@123");
        body.put("role", role);
        body.put("status", "ACTIVE");
        body.put("managerId", managerId);
        return body;
    }

    private UUID createUser(String token, Map<String, Object> body) throws Exception {
        JsonNode created = json(send("POST", "/api/users", token, body).andExpect(status().isCreated()));
        return UUID.fromString(created.get("id").asText());
    }

    private static String unique(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8);
    }

    // ---------- 1. Admins can't escalate ----------

    @Test
    void seededAccountIsTheSuperAdmin() throws Exception {
        send("GET", "/api/me", superAdmin(), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("SUPER_ADMIN"));
    }

    @Test
    void anAdminCanOnlyManageMembersOfTheirOwnTeam() throws Exception {
        String root = superAdmin();
        String adminEmail = unique("admin") + "@example.com";
        UUID adminId = createUser(root, user("Team Admin", adminEmail, "ADMIN", null));
        UUID otherAdminId = createUser(root, user("Other Admin", unique("other") + "@example.com", "ADMIN", null));
        UUID superAdminId = UUID.fromString(json(send("GET", "/api/me", root, null)).get("id").asText());
        String admin = login(adminEmail, "Secret@123");

        // Can't hand out Admin or Super Admin.
        send("POST", "/api/users", admin, user("Sneaky", unique("s") + "@example.com", "ADMIN", null))
                .andExpect(status().isForbidden());
        send("POST", "/api/users", admin, user("Sneakier", unique("s") + "@example.com", "SUPER_ADMIN", null))
                .andExpect(status().isForbidden());

        // A Member they create joins their team, even if the request names nobody.
        JsonNode member = json(send("POST", "/api/users", admin,
                user("Team Member", unique("m") + "@example.com", "MEMBER", null)).andExpect(status().isCreated()));
        assertThat(member.get("managerId").asText()).isEqualTo(adminId.toString());
        UUID memberId = UUID.fromString(member.get("id").asText());

        // Can't take over the Super Admin or another Admin.
        send("POST", "/api/users/" + superAdminId + "/reset-password", admin, Map.of("newPassword", "Hijack@123"))
                .andExpect(status().isForbidden());
        send("PUT", "/api/users/" + otherAdminId, admin, user("Renamed", unique("x") + "@example.com", "ADMIN", null))
                .andExpect(status().isForbidden());

        // Can't promote their own Member, or themselves.
        send("PUT", "/api/users/" + memberId, admin, user("Team Member", unique("m") + "@example.com", "ADMIN", null))
                .andExpect(status().isForbidden());
        send("PUT", "/api/users/" + adminId, admin, user("Team Admin", adminEmail, "SUPER_ADMIN", null))
                .andExpect(status().isForbidden());

        // But can still manage their own Member and edit their own details.
        send("POST", "/api/users/" + memberId + "/reset-password", admin, Map.of("newPassword", "Fresh@1234"))
                .andExpect(status().isNoContent());
        send("PUT", "/api/users/" + adminId, admin, user("Team Admin Renamed", adminEmail, "ADMIN", null))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Team Admin Renamed"));
    }

    @Test
    void nobodyCanAssignTheSuperAdminRole() throws Exception {
        send("POST", "/api/users", superAdmin(), user("Second Root", unique("r") + "@example.com", "SUPER_ADMIN", null))
                .andExpect(status().isForbidden());
    }

    // ---------- 2. The account's Service comes from businessLineId ----------

    @Test
    void accountFormSavesTheServiceFromItsId() throws Exception {
        String token = superAdmin();
        BusinessLine line = businessLineRepository.findAll().stream()
                .filter(bl -> !Boolean.TRUE.equals(bl.getHasDealSide()))
                .findFirst().orElseThrow();

        Map<String, Object> form = new LinkedHashMap<>();
        form.put("name", unique("Service Co"));
        form.put("businessLineId", line.getId());   // what AccountForm sends
        form.put("stage", "PRELIMINARY");
        form.put("tier", "TIER_2");
        JsonNode created = json(send("POST", "/api/accounts", token, form).andExpect(status().isCreated()));

        assertThat(created.get("businessLineId").asText()).isEqualTo(line.getId().toString());
        assertThat(created.get("businessLine").get("id").asText()).isEqualTo(line.getId().toString());
        assertThat(created.get("businessLine").get("name").asText()).isEqualTo(line.getName());
        assertThat(created.get("stage").asText()).isEqualTo("PRELIMINARY");

        // And the Service filter finds it.
        JsonNode page = json(send("GET", "/api/accounts?businessLine=" + line.getId() + "&size=200", token, null)
                .andExpect(status().isOk()));
        assertThat(page.get("content").findValuesAsText("id")).contains(created.get("id").asText());
    }

    @Test
    void unknownServiceIdIsAFieldError() throws Exception {
        Map<String, Object> form = new LinkedHashMap<>();
        form.put("name", unique("Ghost Service Co"));
        form.put("businessLineId", UUID.randomUUID());
        send("POST", "/api/accounts", superAdmin(), form)
                .andExpect(status().isBadRequest());
    }

    // ---------- 3. Lists filter, sort and page in SQL ----------

    @Test
    void accountListPagesAndSortsInTheDatabase() throws Exception {
        String token = superAdmin();
        String tag = unique("Paged");
        for (String suffix : new String[]{"Charlie", "alpha", "Bravo"}) {
            accountRepository.save(Account.builder().name(tag + " " + suffix).country("Thailand").build());
        }

        JsonNode first = json(send("GET", "/api/accounts?q=" + tag + "&sort=name,asc&size=2&page=0", token, null)
                .andExpect(status().isOk()));
        assertThat(first.get("totalElements").asInt()).isEqualTo(3);
        assertThat(first.get("content").findValuesAsText("name"))
                .containsExactly(tag + " alpha", tag + " Bravo"); // case-insensitive, as before

        JsonNode second = json(send("GET", "/api/accounts?q=" + tag + "&sort=name,asc&size=2&page=1", token, null));
        assertThat(second.get("content").findValuesAsText("name")).containsExactly(tag + " Charlie");
    }

    @Test
    void contactFollowUpScheduleFilterUsesTheNextOpenDueDate() throws Exception {
        String token = superAdmin();
        String tag = unique("Sched");
        Account company = accountRepository.save(Account.builder().name(tag + " Co").build());
        Contact overdue = contactRepository.save(Contact.builder().name(tag + " Overdue").company(company).build());
        Contact soon = contactRepository.save(Contact.builder().name(tag + " Soon").company(company).build());
        Contact none = contactRepository.save(Contact.builder().name(tag + " None").company(company).build());
        followUpRepository.save(FollowUp.builder().contact(overdue).action("Call").dueDate(LocalDate.now().minusDays(3)).build());
        followUpRepository.save(FollowUp.builder().contact(soon).action("Call").dueDate(LocalDate.now().plusDays(2)).build());
        // A done follow-up doesn't count as scheduled.
        followUpRepository.save(FollowUp.builder().contact(none).action("Old").dueDate(LocalDate.now().minusDays(9)).isDone(true).build());

        assertThat(namesFor(token, tag, "OVERDUE")).containsExactly(tag + " Overdue");
        assertThat(namesFor(token, tag, "DUE_THIS_WEEK")).containsExactly(tag + " Soon");
        assertThat(namesFor(token, tag, "NONE")).containsExactly(tag + " None");

        // The response's next due date comes from the batched lookup.
        JsonNode list = json(send("GET", "/api/contacts?q=" + tag + "&followUp=OVERDUE", token, null));
        assertThat(list.get("content").get(0).get("nextFollowUpDate").asText())
                .isEqualTo(LocalDate.now().minusDays(3).toString());
    }

    private java.util.List<String> namesFor(String token, String tag, String schedule) throws Exception {
        JsonNode page = json(send("GET", "/api/contacts?q=" + tag + "&followUp=" + schedule + "&sort=name,asc", token, null)
                .andExpect(status().isOk()));
        return page.get("content").findValuesAsText("name");
    }

    @Test
    void accountResponseCountsComeFromGroupedQueries() throws Exception {
        String token = superAdmin();
        String tag = unique("Counts");
        Account account = accountRepository.save(Account.builder().name(tag).build());
        Contact a = contactRepository.save(Contact.builder().name(tag + " A").company(account).build());
        contactRepository.save(Contact.builder().name(tag + " B").company(account).build());
        followUpRepository.save(FollowUp.builder().contact(a).action("Next step").dueDate(LocalDate.now().plusDays(1)).build());

        JsonNode row = json(send("GET", "/api/accounts?q=" + tag, token, null)).get("content").get(0);
        assertThat(row.get("contactCount").asInt()).isEqualTo(2);
        assertThat(row.get("nextAction").get("action").asText()).isEqualTo("Next step");
        assertThat(row.get("nextAction").get("contactName").asText()).isEqualTo(tag + " A");
    }
}
