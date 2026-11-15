package com.rin.sagasia;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rin.sagasia.dto.LoginRequest;
import com.rin.sagasia.entity.Account;
import com.rin.sagasia.entity.BusinessLine;
import com.rin.sagasia.entity.Contact;
import com.rin.sagasia.entity.FollowUp;
import com.rin.sagasia.entity.Opportunity;
import com.rin.sagasia.entity.User;
import com.rin.sagasia.enums.AccountStatus;
import com.rin.sagasia.enums.ContactStatus;
import com.rin.sagasia.enums.RelationshipStatus;
import com.rin.sagasia.repository.AccountRepository;
import com.rin.sagasia.repository.BusinessLineRepository;
import com.rin.sagasia.repository.ContactRepository;
import com.rin.sagasia.repository.FollowUpRepository;
import com.rin.sagasia.repository.OpportunityRepository;
import com.rin.sagasia.repository.OpportunityStageHistoryRepository;
import com.rin.sagasia.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.stream.StreamSupport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The audit's P1 fixes: contact fields, close/reopen, real dashboard numbers,
 * clear delete conflicts and login hardening.
 */
@SpringBootTest
@ActiveProfiles("test")
class P1FixesIntegrationTests {

    private static final String PASSWORD = "Secret@123";

    @Autowired private WebApplicationContext context;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private OpportunityRepository opportunityRepository;
    @Autowired private OpportunityStageHistoryRepository stageHistoryRepository;
    @Autowired private AccountRepository accountRepository;
    @Autowired private ContactRepository contactRepository;
    @Autowired private FollowUpRepository followUpRepository;
    @Autowired private BusinessLineRepository businessLineRepository;

    private MockMvc mockMvc;
    private String root;
    private String tag;
    private UUID adminId, memberId, otherMemberId;
    private String admin, member, otherMember;

    @BeforeEach
    void setUp() throws Exception {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        root = login("admin@test.com", "Test@123");
        tag = UUID.randomUUID().toString().substring(0, 8);
        adminId = createUser("P1 Admin " + tag, "p1-adm-" + tag + "@example.com", "ADMIN", null);
        memberId = createUser("P1 Member " + tag, "p1-mem-" + tag + "@example.com", "MEMBER", adminId);
        otherMemberId = createUser("P1 Other " + tag, "p1-oth-" + tag + "@example.com", "MEMBER", null);
        admin = login("p1-adm-" + tag + "@example.com", PASSWORD);
        member = login("p1-mem-" + tag + "@example.com", PASSWORD);
        otherMember = login("p1-oth-" + tag + "@example.com", PASSWORD);
    }


    /** Deals reference contacts, and other test classes wipe all contacts, so remove the deals made here. */
    @AfterEach
    void removeDealsCreatedHere() {
        for (UUID owner : java.util.Arrays.asList(adminId, memberId, otherMemberId)) {
            if (owner == null) continue;
            for (Opportunity deal : opportunityRepository.findByOwnerId(owner)) {
                stageHistoryRepository.deleteAll(stageHistoryRepository.findByOpportunityIdOrderByChangedDateDesc(deal.getId()));
                opportunityRepository.delete(deal);
            }
        }
    }

    // ---------- contact fields ----------

    @Test
    void contactStageCountryDepartmentAndInterviewDateAreSavedAndReturned() throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", "Field Test " + tag);
        body.put("stage", "preliminary");
        body.put("country", "Thailand");
        body.put("department", "Corporate Strategy & M&A");
        body.put("interviewDate", "2026-10-24");
        JsonNode created = json(send("POST", "/api/contacts", member, body).andExpect(status().isCreated()));

        assertThat(created.get("stage").asText()).isEqualTo("PRELIMINARY");
        assertThat(created.get("country").asText()).isEqualTo("Thailand");
        assertThat(created.get("department").asText()).isEqualTo("Corporate Strategy & M&A");
        assertThat(created.get("interviewDate").asText()).isEqualTo("2026-10-24");
        // Team permissions come from the API now.
        assertThat(created.get("ownerManagerId").asText()).isEqualTo(adminId.toString());
        assertThat(created.get("followUpCount").asLong()).isZero();

        String id = created.get("id").asText();
        body.put("stage", "INTERVIEWED");
        body.put("country", "Vietnam");
        body.put("ownerId", memberId);
        JsonNode updated = json(send("PUT", "/api/contacts/" + id, member, body).andExpect(status().isOk()));
        assertThat(updated.get("stage").asText()).isEqualTo("INTERVIEWED");
        assertThat(updated.get("country").asText()).isEqualTo("Vietnam");

        // The country filter matches the contact's own country.
        JsonNode page = json(send("GET", "/api/contacts?country=Vietnam&q=" + tag + "&size=50", member, null)
                .andExpect(status().isOk()));
        assertThat(StreamSupport.stream(page.get("content").spliterator(), false)
                .map(n -> n.get("id").asText())).contains(id);
    }

    @Test
    void anUnknownStageIsAFieldError() throws Exception {
        send("POST", "/api/contacts", member, Map.of("name", "Bad stage " + tag, "stage", "MAYBE"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void theResponseCountsFollowUpsAndShowsTheLastContactDate() throws Exception {
        Contact contact = contact(memberId);
        followUpRepository.save(FollowUp.builder().contact(contact).owner(userRef(memberId)).action("Call")
                .dueDate(LocalDate.now().plusDays(3)).lastContactedDate(LocalDate.now().minusDays(2)).isDone(false).build());
        followUpRepository.save(FollowUp.builder().contact(contact).owner(userRef(memberId)).action("Email")
                .dueDate(LocalDate.now().minusDays(10)).lastContactedDate(LocalDate.now().minusDays(9)).isDone(true).build());
        followUpRepository.save(FollowUp.builder().contact(contact).owner(userRef(memberId)).action("Visit")
                .dueDate(LocalDate.now().plusDays(7)).isDone(false).build());

        JsonNode got = json(send("GET", "/api/contacts/" + contact.getId(), member, null).andExpect(status().isOk()));
        assertThat(got.get("followUpCount").asLong()).isEqualTo(3);
        assertThat(got.get("lastContactedDate").asText()).isEqualTo(LocalDate.now().minusDays(2).toString());
        // Only open follow-ups count for the next date, and the next action is that same follow-up's.
        assertThat(got.get("nextFollowUpDate").asText()).isEqualTo(LocalDate.now().plusDays(3).toString());
        assertThat(got.get("nextFollowUpAction").asText()).isEqualTo("Call");
    }

    // ---------- close / reopen ----------

    @Test
    void closeAndReopenFollowTheEditRule() throws Exception {
        Contact contact = contact(memberId);
        String url = "/api/contacts/" + contact.getId() + "/closed";

        send("PATCH", url, otherMember, Map.of("isClosed", true)).andExpect(status().isForbidden());
        send("PATCH", url, member, Map.of()).andExpect(status().isBadRequest());

        send("PATCH", url, member, Map.of("isClosed", true))
                .andExpect(status().isOk()).andExpect(jsonPath("$.isClosed").value(true));
        // The member's Admin manages their team's contacts.
        send("PATCH", url, admin, Map.of("isClosed", false))
                .andExpect(status().isOk()).andExpect(jsonPath("$.isClosed").value(false));
    }

    // ---------- delete conflicts ----------

    @Test
    void deletingAContactWithHistoryExplainsWhy() throws Exception {
        Contact withPast = contact(memberId);
        followUpRepository.save(FollowUp.builder().contact(withPast).owner(userRef(memberId)).action("Call")
                .dueDate(LocalDate.now().minusDays(5)).isDone(true).doneDate(LocalDate.now().minusDays(5)).build());
        send("DELETE", "/api/contacts/" + withPast.getId(), admin, null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("1 completed follow-up")));

        Contact withDeal = contact(memberId);
        createDeal(withDeal);
        send("DELETE", "/api/contacts/" + withDeal.getId(), admin, null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("1 deal")));

        Contact clean = contact(memberId);
        send("DELETE", "/api/contacts/" + clean.getId(), admin, null).andExpect(status().isNoContent());
    }

    @Test
    void deletingAUserWhoOwnsRecordsOrATeamExplainsWhy() throws Exception {
        contact(memberId);
        send("DELETE", "/api/users/" + memberId, root, null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("still owns")))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("deactivate")));

        send("DELETE", "/api/users/" + adminId, root, null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("manages 1 team member")));

        UUID unused = createUser("P1 Unused " + tag, "p1-unused-" + tag + "@example.com", "MEMBER", null);
        send("DELETE", "/api/users/" + unused, root, null).andExpect(status().isNoContent());
    }

    // ---------- login ----------

    @Test
    void emailSignInIgnoresLetterCase() throws Exception {
        login("P1-MEM-" + tag.toUpperCase() + "@Example.COM", PASSWORD);
    }

    @Test
    void aSharedNameIsRefusedInsteadOfCrashing() throws Exception {
        String shared = "P1 Twin " + tag;
        createUser(shared, "p1-twin1-" + tag + "@example.com", "MEMBER", null);
        createUser(shared, "p1-twin2-" + tag + "@example.com", "MEMBER", null);

        loginAttempt(shared, PASSWORD).andExpect(status().isUnauthorized());
        // Each can still use their email.
        login("p1-twin1-" + tag + "@example.com", PASSWORD);
    }

    @Test
    void aSecondAccountWithTheSameEmailInAnyCaseIsRefused() throws Exception {
        Map<String, Object> body = userBody("P1 Copy " + tag, "P1-MEM-" + tag + "@EXAMPLE.com", "MEMBER", null);
        send("POST", "/api/users", root, body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("email"));
    }

    @Test
    void passwordsNeedEightCharacters() throws Exception {
        Map<String, Object> body = userBody("P1 Short " + tag, "p1-short-" + tag + "@example.com", "MEMBER", null);
        body.put("password", "Abc@123");
        send("POST", "/api/users", root, body).andExpect(status().isBadRequest());
    }

    @Test
    void repeatedFailedSignInsAreThrottled() throws Exception {
        UUID id = createUser("P1 Locked " + tag, "p1-locked-" + tag + "@example.com", "MEMBER", null);
        assertThat(id).isNotNull();
        String email = "p1-locked-" + tag + "@example.com";
        for (int i = 0; i < 5; i++) {
            loginAttempt(email, "wrong-password").andExpect(status().isUnauthorized());
        }
        // Locked for the window, even with the right password.
        loginAttempt(email, PASSWORD)
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));
    }

    // ---------- dashboard ----------

    @Test
    void theFunnelUsesOnlySavedData() throws Exception {
        // Three contacts for one owner: one HOT and contacted, one preliminary, one interviewed.
        Contact hot = contact(memberId);
        hot.setRelationshipStatus(RelationshipStatus.HOT);
        contactRepository.save(hot);
        followUpRepository.save(FollowUp.builder().contact(hot).owner(userRef(memberId)).action("Call")
                .dueDate(LocalDate.now().plusDays(1)).lastContactedDate(LocalDate.now()).isDone(false).build());
        Contact preliminary = contact(memberId);
        preliminary.setStage("PRELIMINARY");
        contactRepository.save(preliminary);
        contact(memberId);

        JsonNode funnel = json(send("GET", "/api/dashboard/funnel?ownerId=" + memberId, root, null)
                .andExpect(status().isOk()));
        assertThat(StreamSupport.stream(funnel.spliterator(), false).map(n -> n.get("stage").asText()))
                .containsExactly("TO_CONTACT", "CONTACTED", "INTERVIEWED", "MEETINGS");
        assertThat(StreamSupport.stream(funnel.spliterator(), false).map(n -> n.get("count").asLong()))
                .containsExactly(3L, 1L, 2L, 1L);
        assertThat(funnel.get(1).get("percentage").asInt()).isEqualTo(33);
    }

    @Test
    void anAccountWithoutADealSideIsNotShownAsBuySide() throws Exception {
        Account noSide = account(memberId);
        JsonNode recent = json(send("GET", "/api/dashboard/recent-accounts?ownerId=" + memberId, root, null)
                .andExpect(status().isOk()));
        JsonNode row = StreamSupport.stream(recent.spliterator(), false)
                .filter(n -> n.get("id").asText().equals(noSide.getId().toString()))
                .findFirst().orElseThrow();
        assertThat(row.path("deal_side").isNull() || row.path("deal_side").isMissingNode()).isTrue();
    }

    // ---------- helpers ----------

    private void createDeal(Contact contact) throws Exception {
        BusinessLine plain = businessLineRepository.findAll().stream()
                .filter(b -> !Boolean.TRUE.equals(b.getHasDealSide()) && !Boolean.TRUE.equals(b.getUsesFaPipeline()))
                .findFirst().orElseThrow();
        Map<String, Object> deal = new LinkedHashMap<>();
        deal.put("contactId", contact.getId());
        deal.put("pipeline", "GENERAL");
        deal.put("businessLineId", plain.getId());
        deal.put("name", "Deal " + UUID.randomUUID());
        deal.put("estimatedValue", 10000);
        deal.put("ownerId", memberId);
        deal.put("expectedCloseDate", LocalDate.now().plusDays(30).toString());
        send("POST", "/api/opportunities", member, deal).andExpect(status().isCreated());
    }

    private ResultActions loginAttempt(String identifier, String password) throws Exception {
        return mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new LoginRequest(identifier, password))));
    }

    private String login(String identifier, String password) throws Exception {
        return json(loginAttempt(identifier, password).andExpect(status().isOk())).get("accessToken").asText();
    }

    private ResultActions send(String method, String url, String token, Object body) throws Exception {
        var builder = switch (method) {
            case "POST" -> post(url);
            case "PUT" -> put(url);
            case "PATCH" -> patch(url);
            case "DELETE" -> delete(url);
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

    private Map<String, Object> userBody(String name, String email, String role, UUID managerId) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", name);
        body.put("email", email);
        body.put("username", email.substring(0, email.indexOf('@')).toLowerCase());
        body.put("password", PASSWORD);
        body.put("role", role);
        body.put("status", "ACTIVE");
        body.put("managerId", managerId);
        return body;
    }

    private UUID createUser(String name, String email, String role, UUID managerId) throws Exception {
        return UUID.fromString(json(send("POST", "/api/users", root, userBody(name, email, role, managerId))
                .andExpect(status().isCreated())).get("id").asText());
    }

    private User userRef(UUID id) {
        return userRepository.findById(id).orElseThrow();
    }

    private Account account(UUID ownerId) {
        return accountRepository.save(Account.builder()
                .name("P1 Acct " + UUID.randomUUID())
                .status(AccountStatus.ACTIVE)
                .owner(userRef(ownerId))
                .build());
    }

    private Contact contact(UUID ownerId) {
        return contactRepository.save(Contact.builder()
                .name("P1 Contact " + UUID.randomUUID())
                .company(account(ownerId))
                .status(ContactStatus.ACTIVE)
                .owner(userRef(ownerId))
                .build());
    }
}
