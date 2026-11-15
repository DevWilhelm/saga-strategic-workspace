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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The server-side ownership rules (security/OwnershipPolicy, mirroring frontend lib/permissions.ts).
 * Each test covers one bypass the full-stack audit found by calling the API directly, plus the
 * allowed path next to it so legitimate use keeps working.
 *
 * Two teams: Admin A manages Members A1 and A2; Admin B manages Member B1.
 */
@SpringBootTest
@ActiveProfiles("test")
class OwnershipPolicyIntegrationTests {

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
    private UUID rootId;
    private UUID adminAId, adminBId, memberA1Id, memberA2Id, memberB1Id;
    private String adminA, adminB, memberA1, memberA2;

    @BeforeEach
    void setUp() throws Exception {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        root = login("admin@test.com", "Test@123");
        rootId = UUID.fromString(json(send("GET", "/api/me", root, null)).get("id").asText());

        String tag = UUID.randomUUID().toString().substring(0, 8);
        adminAId = createUser("Admin A " + tag, "adm-a-" + tag + "@example.com", "ADMIN", null);
        adminBId = createUser("Admin B " + tag, "adm-b-" + tag + "@example.com", "ADMIN", null);
        memberA1Id = createUser("Member A1 " + tag, "mem-a1-" + tag + "@example.com", "MEMBER", adminAId);
        memberA2Id = createUser("Member A2 " + tag, "mem-a2-" + tag + "@example.com", "MEMBER", adminAId);
        memberB1Id = createUser("Member B1 " + tag, "mem-b1-" + tag + "@example.com", "MEMBER", adminBId);
        adminA = login("adm-a-" + tag + "@example.com", PASSWORD);
        adminB = login("adm-b-" + tag + "@example.com", PASSWORD);
        memberA1 = login("mem-a1-" + tag + "@example.com", PASSWORD);
        memberA2 = login("mem-a2-" + tag + "@example.com", PASSWORD);
    }


    /** Deals reference contacts, and other test classes wipe all contacts, so remove the deals made here. */
    @AfterEach
    void removeDealsCreatedHere() {
        for (UUID owner : java.util.Arrays.asList(adminAId, adminBId, memberA1Id, memberA2Id, memberB1Id)) {
            if (owner == null) continue;
            for (Opportunity deal : opportunityRepository.findByOwnerId(owner)) {
                stageHistoryRepository.deleteAll(stageHistoryRepository.findByOpportunityIdOrderByChangedDateDesc(deal.getId()));
                opportunityRepository.delete(deal);
            }
        }
    }

    // ---------- accounts ----------

    @Test
    void aMemberCanOnlyEditTheirOwnAccountAndCannotGiveItAway() throws Exception {
        Account others = account(memberA2Id);
        Account own = account(memberA1Id);

        // The audit's bypass: edit another Member's account and take it over.
        send("PUT", "/api/accounts/" + others.getId(), memberA1, Map.of("name", "Taken", "ownerId", memberA1Id))
                .andExpect(status().isForbidden());
        assertThat(accountRepository.findById(others.getId()).orElseThrow().getOwner().getId()).isEqualTo(memberA2Id);

        send("PUT", "/api/accounts/" + own.getId(), memberA1, Map.of("name", "Renamed", "ownerId", memberA1Id))
                .andExpect(status().isOk());
        send("PUT", "/api/accounts/" + own.getId(), memberA1, Map.of("name", "Renamed", "ownerId", memberA2Id))
                .andExpect(status().isForbidden());
    }

    @Test
    void anyAdminEditsAccountsButOnlyGivesThemToTheirOwnTeam() throws Exception {
        Account account = account(memberA1Id);

        send("PUT", "/api/accounts/" + account.getId(), adminB, Map.of("name", "Edited by B", "ownerId", memberA1Id))
                .andExpect(status().isOk());
        send("PUT", "/api/accounts/" + account.getId(), adminB, Map.of("name", "Edited by B", "ownerId", memberA2Id))
                .andExpect(status().isForbidden());
        send("PUT", "/api/accounts/" + account.getId(), adminA, Map.of("name", "Edited by A", "ownerId", memberA2Id))
                .andExpect(status().isOk());
    }

    @Test
    void onlyAdminsDeleteAccounts() throws Exception {
        Account own = account(memberA1Id);
        send("DELETE", "/api/accounts/" + own.getId(), memberA1, null).andExpect(status().isForbidden());
        send("DELETE", "/api/accounts/" + own.getId(), adminA, null).andExpect(status().isNoContent());
    }

    @Test
    void auditFieldsComeFromTheSignedInUserNotTheRequest() throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", "Forged " + UUID.randomUUID());
        body.put("createdBy", rootId);
        body.put("updatedBy", rootId);
        body.put("createdDate", "2001-01-01");
        JsonNode created = json(send("POST", "/api/accounts", memberA1, body).andExpect(status().isCreated()));

        assertThat(created.get("createdBy").asText()).isEqualTo(memberA1Id.toString());
        assertThat(created.get("updatedBy").asText()).isEqualTo(memberA1Id.toString());
        assertThat(created.get("createdDate").asText()).isEqualTo(LocalDate.now().toString());
        // A Member who names no owner owns what they create.
        assertThat(created.get("ownerId").asText()).isEqualTo(memberA1Id.toString());
    }

    @Test
    void aMemberCannotCreateAnAccountForSomeoneElse() throws Exception {
        send("POST", "/api/accounts", memberA1, Map.of("name", "For A2 " + UUID.randomUUID(), "ownerId", memberA2Id))
                .andExpect(status().isForbidden());
    }

    // ---------- contacts ----------

    @Test
    void contactsCanOnlyBeEditedByTheirOwnerTheirAdminOrTheSuperAdmin() throws Exception {
        Contact contact = contact(memberA2Id);
        Map<String, Object> takeOver = Map.of("name", "Taken", "ownerId", memberA1Id);

        send("PUT", "/api/contacts/" + contact.getId(), memberA1, takeOver).andExpect(status().isForbidden());
        send("PUT", "/api/contacts/" + contact.getId(), adminB, Map.of("name", "B edit", "ownerId", memberA2Id))
                .andExpect(status().isForbidden());
        send("PUT", "/api/contacts/" + contact.getId(), memberA2, Map.of("name", "Own edit", "ownerId", memberA2Id))
                .andExpect(status().isOk());
        // Admin A reassigns within the team, but not to another team.
        send("PUT", "/api/contacts/" + contact.getId(), adminA, Map.of("name", "A edit", "ownerId", memberA1Id))
                .andExpect(status().isOk());
        send("PUT", "/api/contacts/" + contact.getId(), adminA, Map.of("name", "A edit", "ownerId", memberB1Id))
                .andExpect(status().isForbidden());
        send("PUT", "/api/contacts/" + contact.getId(), root, Map.of("name", "Root edit", "ownerId", memberB1Id))
                .andExpect(status().isOk());
    }

    @Test
    void membersNeverDeleteContactsAndAdminsOnlyTheirTeams() throws Exception {
        Contact own = contact(memberA1Id);
        send("DELETE", "/api/contacts/" + own.getId(), memberA1, null).andExpect(status().isForbidden());
        send("DELETE", "/api/contacts/" + own.getId(), adminB, null).andExpect(status().isForbidden());
        send("DELETE", "/api/contacts/" + own.getId(), adminA, null).andExpect(status().isNoContent());
    }

    // ---------- follow-ups ----------

    @Test
    void followUpsFollowTheirContactsOwner() throws Exception {
        Contact others = contact(memberA2Id);
        Contact own = contact(memberA1Id);
        Map<String, Object> newFollowUp = Map.of("action", "Call", "dueDate", LocalDate.now().plusDays(3).toString());

        send("POST", "/api/contacts/" + others.getId() + "/follow-ups", memberA1, newFollowUp)
                .andExpect(status().isForbidden());
        Map<String, Object> viaBody = new LinkedHashMap<>(newFollowUp);
        viaBody.put("contactId", others.getId());
        send("POST", "/api/follow-ups", memberA1, viaBody).andExpect(status().isForbidden());
        // The path's contact wins over a different contactId in the body.
        send("POST", "/api/contacts/" + own.getId() + "/follow-ups", memberA1, viaBody)
                .andExpect(status().isCreated());
        send("POST", "/api/contacts/" + own.getId() + "/follow-ups", memberA1, newFollowUp)
                .andExpect(status().isCreated());
        assertThat(followUpRepository.findByContactId(others.getId())).isEmpty();
    }

    @Test
    void onlyThoseWhoManageTheContactChangeItsFollowUps() throws Exception {
        FollowUp followUp = followUp(contact(memberA2Id));
        String id = followUp.getId().toString();

        send("PATCH", "/api/follow-ups/" + id + "/done", memberA1, Map.of("resultNote", "Done by someone else"))
                .andExpect(status().isForbidden());
        send("POST", "/api/follow-ups/" + id + "/log-contact", memberA1,
                Map.of("contactedDate", LocalDate.now().toString(), "nextDueDate", LocalDate.now().plusDays(2).toString()))
                .andExpect(status().isForbidden());
        send("PUT", "/api/follow-ups/" + id, adminB, Map.of("action", "Cross-team edit"))
                .andExpect(status().isForbidden());
        send("DELETE", "/api/follow-ups/" + id, memberA1, null).andExpect(status().isForbidden());

        send("PUT", "/api/follow-ups/" + id, adminA, Map.of("action", "Team edit")).andExpect(status().isOk());
        send("PATCH", "/api/follow-ups/" + id + "/done", memberA2, Map.of("resultNote", "Spoke to them"))
                .andExpect(status().isOk());
    }

    @Test
    void aFollowUpCannotBeGivenOutsideTheTeam() throws Exception {
        Contact contact = contact(memberA1Id);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("action", "Call");
        body.put("dueDate", LocalDate.now().plusDays(1).toString());
        body.put("ownerId", memberB1Id);
        send("POST", "/api/contacts/" + contact.getId() + "/follow-ups", memberA1, body)
                .andExpect(status().isForbidden());
        send("POST", "/api/contacts/" + contact.getId() + "/follow-ups", adminA, body)
                .andExpect(status().isForbidden());
        body.put("ownerId", memberA2Id);
        send("POST", "/api/contacts/" + contact.getId() + "/follow-ups", adminA, body)
                .andExpect(status().isCreated());
    }

    // ---------- deals ----------

    @Test
    void adminsOnlyMoveTheirOwnTeamsDeals() throws Exception {
        Contact contact = contact(memberA1Id);
        BusinessLine plain = businessLineRepository.findAll().stream()
                .filter(b -> !Boolean.TRUE.equals(b.getHasDealSide()) && !Boolean.TRUE.equals(b.getUsesFaPipeline()))
                .findFirst().orElseThrow();
        Map<String, Object> deal = new LinkedHashMap<>();
        deal.put("contactId", contact.getId());
        deal.put("pipeline", "GENERAL");
        deal.put("businessLineId", plain.getId());
        deal.put("name", "Deal " + UUID.randomUUID());
        deal.put("estimatedValue", 10000);
        deal.put("ownerId", memberA1Id);
        deal.put("expectedCloseDate", LocalDate.now().plusDays(30).toString());
        String dealId = json(send("POST", "/api/opportunities", memberA1, deal).andExpect(status().isCreated()))
                .get("id").asText();

        send("POST", "/api/opportunities/" + dealId + "/stage", adminB, Map.of("stage", "PROPOSAL"))
                .andExpect(status().isForbidden());
        send("POST", "/api/opportunities/" + dealId + "/stage", memberA2, Map.of("stage", "PROPOSAL"))
                .andExpect(status().isForbidden());
        send("POST", "/api/opportunities/" + dealId + "/stage", adminA, Map.of("stage", "PROPOSAL"))
                .andExpect(status().isOk());
        send("PATCH", "/api/opportunities/" + dealId, adminA, Map.of("ownerId", memberB1Id))
                .andExpect(status().isForbidden());
    }

    // ---------- users ----------

    @Test
    void anAdminListsOnlyThemselvesAndTheirTeam() throws Exception {
        JsonNode page = json(send("GET", "/api/users?size=500", adminA, null).andExpect(status().isOk()));
        assertThat(page.get("content")).isNotEmpty();
        for (JsonNode u : page.get("content")) {
            boolean selfOrTeam = u.get("id").asText().equals(adminAId.toString())
                    || adminAId.toString().equals(u.path("managerId").asText(null));
            assertThat(selfOrTeam).as("Admin A sees %s", u.get("email").asText()).isTrue();
        }
        JsonNode all = json(send("GET", "/api/users?size=500", root, null).andExpect(status().isOk()));
        assertThat(all.get("totalElements").asLong()).isGreaterThan(page.get("totalElements").asLong());
    }

    // ---------- files ----------

    @Test
    void filesNeedASignInToViewOrDownload() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "brief.txt", "text/plain", "hello".getBytes());
        JsonNode uploaded = json(mockMvc.perform(multipart("/api/files/upload").file(file)
                .header("Authorization", "Bearer " + memberA1)).andExpect(status().isCreated()));
        String id = uploaded.get("id").asText();

        mockMvc.perform(get("/api/files/" + id + "/download")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/files/" + id + "/view")).andExpect(status().isUnauthorized());
        send("GET", "/api/files/" + id + "/download", memberA2, null).andExpect(status().isOk());

        // Renaming someone else's file is a permission error, not a conflict.
        send("PATCH", "/api/files/" + id, memberA2, Map.of("fileName", "renamed.txt"))
                .andExpect(status().isForbidden());
    }

    // ---------- helpers ----------

    private String login(String email, String password) throws Exception {
        return objectMapper.readTree(mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest(email, password))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString()).get("accessToken").asText();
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

    private UUID createUser(String name, String email, String role, UUID managerId) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", name);
        body.put("email", email);
        body.put("username", email.substring(0, email.indexOf('@')));
        body.put("password", PASSWORD);
        body.put("role", role);
        body.put("status", "ACTIVE");
        body.put("managerId", managerId);
        return UUID.fromString(json(send("POST", "/api/users", root, body).andExpect(status().isCreated()))
                .get("id").asText());
    }

    private User userRef(UUID id) {
        return userRepository.findById(id).orElseThrow();
    }

    private Account account(UUID ownerId) {
        return accountRepository.save(Account.builder()
                .name("Acct " + UUID.randomUUID())
                .status(AccountStatus.ACTIVE)
                .owner(userRef(ownerId))
                .build());
    }

    private Contact contact(UUID ownerId) {
        return contactRepository.save(Contact.builder()
                .name("Contact " + UUID.randomUUID())
                .company(account(ownerId))
                .status(ContactStatus.ACTIVE)
                .owner(userRef(ownerId))
                .build());
    }

    private FollowUp followUp(Contact contact) {
        return followUpRepository.save(FollowUp.builder()
                .contact(contact)
                .owner(contact.getOwner())
                .action("Call")
                .dueDate(LocalDate.now().plusDays(2))
                .isDone(false)
                .build());
    }
}
