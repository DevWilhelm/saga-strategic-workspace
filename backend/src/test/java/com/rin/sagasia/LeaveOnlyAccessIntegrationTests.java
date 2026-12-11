package com.rin.sagasia;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rin.sagasia.entity.Account;
import com.rin.sagasia.entity.Category;
import com.rin.sagasia.entity.User;
import com.rin.sagasia.enums.*;
import com.rin.sagasia.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Leave-only users (SPEC.md, section 10). Lou and Kim are leave-only; Kim is also the first leave approver
 * (D4). Ada is an Admin, Max a CRM Member who owns an account, Sam a Super Admin, Shane the final approver.
 */
@SpringBootTest
@ActiveProfiles("test")
@DirtiesContext
class LeaveOnlyAccessIntegrationTests {

    static final String PASSWORD = "Access@1234";
    static final String LEAVE_ONLY = "Your account has Leave access only.";

    @Autowired WebApplicationContext context;
    @Autowired ObjectMapper objectMapper;
    @Autowired UserRepository userRepository;
    @Autowired AccountRepository accountRepository;
    @Autowired CategoryRepository categoryRepository;
    @Autowired LeaveRequestRepository leaveRequestRepository;
    @Autowired LeaveApproverRepository leaveApproverRepository;
    @Autowired PasswordEncoder passwordEncoder;

    MockMvc mockMvc;
    User lou, kim, ada, max, sam, shane;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        leaveRequestRepository.deleteAll();
        leaveApproverRepository.deleteAll();
        sam = person("sam.access@example.com", "Sam Super", Role.SUPER_ADMIN, true, null);
        ada = person("ada.access@example.com", "Ada Admin", Role.ADMIN, true, null);
        max = person("max.access@example.com", "Max Member", Role.MEMBER, true, ada.getId());
        lou = person("lou.access@example.com", "Lou LeaveOnly", Role.MEMBER, false, ada.getId());
        kim = person("kanchanin.s@sagasiaconsulting.com", "Kim First", Role.MEMBER, false, null);
        shane = person("shin@sagasiaconsulting.com", "Shane Final", Role.ADMIN, true, null);
    }

    private User person(String email, String name, Role role, boolean crm, UUID managerId) {
        User u = userRepository.findByEmail(email).orElseGet(User::new);
        u.setEmail(email);
        u.setName(name);
        u.setUsername(email.substring(0, email.indexOf('@')));
        u.setRole(role);
        u.setStatus(UserStatus.ACTIVE);
        u.setPassword(passwordEncoder.encode(PASSWORD));
        u.setManagerId(managerId);
        u.setCrmAccess(crm);
        u.setEmploymentType(EmploymentType.EMPLOYEE);
        u.setStartDate(LocalDate.of(2020, 1, 6));
        return userRepository.save(u);
    }

    private String token(User user) throws Exception {
        String body = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("identifier", user.getEmail(), "password", PASSWORD))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return "Bearer " + objectMapper.readTree(body).get("accessToken").asText();
    }

    @Test
    void leaveOnlyUsersAreRefusedEveryCrmArea() throws Exception {
        String t = token(lou);
        for (String path : new String[]{"/api/accounts", "/api/contacts", "/api/dashboard/kpis", "/api/opportunities",
                "/api/follow-ups", "/api/files", "/api/users", "/api/categories", "/api/services", "/api/business-lines",
                "/api/users/options", "/api/accounts/lookups"}) {
            mockMvc.perform(get(path).header("Authorization", t))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.message").value(LEAVE_ONLY));
        }
        mockMvc.perform(post("/api/accounts").header("Authorization", t)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Sneaky Co\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void leaveOnlyUsersCanUseLeaveAndTheirProfile() throws Exception {
        String t = token(lou);
        mockMvc.perform(get("/api/me").header("Authorization", t))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.crmAccess").value(false));
        mockMvc.perform(get("/api/leave/balances").header("Authorization", t)).andExpect(status().isOk());
        mockMvc.perform(get("/api/leave/calendar?from=2030-03-01&to=2030-03-31").header("Authorization", t))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/leave/requests").header("Authorization", t).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"leaveType\":\"PERSONAL\",\"startDate\":\"2030-03-04\",\"endDate\":\"2030-03-04\",\"reason\":\"Test\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    void leaveOnlyUsersOpenOnlyTheirOwnAttachments() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "certificate.pdf", "application/pdf", "PDF".getBytes());
        String own = objectMapper.readTree(mockMvc.perform(multipart("/api/files/upload").file(file).header("Authorization", token(lou)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).get("id").asText();
        String others = objectMapper.readTree(mockMvc.perform(multipart("/api/files/upload").file(file).header("Authorization", token(ada)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(get("/api/files/" + own + "/download").header("Authorization", token(lou))).andExpect(status().isOk());
        mockMvc.perform(get("/api/files/" + own + "/view").header("Authorization", token(lou))).andExpect(status().isOk());
        mockMvc.perform(get("/api/files/" + others + "/download").header("Authorization", token(lou)))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.message").value(LEAVE_ONLY));
        mockMvc.perform(get("/api/files/" + own).header("Authorization", token(lou))).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/files/" + own + "/download").header("Authorization", token(ada))).andExpect(status().isOk());
    }

    @Test
    void leaveOnlyUsersAreAlwaysMembers() throws Exception {
        Map<String, Object> create = new HashMap<>(Map.of("name", "Nia New", "username", "nia.new", "email", "nia.access@example.com",
                "password", PASSWORD, "role", "ADMIN", "status", "ACTIVE", "crmAccess", false));
        mockMvc.perform(post("/api/users").header("Authorization", token(sam))
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(create)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", startsWith("Leave-only users are always Members.")));

        Map<String, Object> promote = Map.of("name", "Lou LeaveOnly", "role", "ADMIN");
        mockMvc.perform(put("/api/users/" + lou.getId()).header("Authorization", token(sam))
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(promote)))
                .andExpect(status().isBadRequest());
        // Giving CRM access in the same change makes it fine.
        Map<String, Object> promoteWithCrm = Map.of("name", "Lou LeaveOnly", "role", "ADMIN", "crmAccess", true);
        mockMvc.perform(put("/api/users/" + lou.getId()).header("Authorization", token(sam))
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(promoteWithCrm)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.crmAccess").value(true));
    }

    @Test
    void someoneWhoOwnsCrmRecordsCantBecomeLeaveOnly() throws Exception {
        Category category = categoryRepository.save(Category.builder().name("Access Test " + UUID.randomUUID()).status(CommonStatus.ACTIVE).build());
        Account account = accountRepository.save(Account.builder().name("Owned Co " + UUID.randomUUID()).category(category)
                .status(AccountStatus.ACTIVE).owner(max).build());
        try {
            mockMvc.perform(put("/api/users/" + max.getId()).header("Authorization", token(sam))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of("name", "Max Member", "crmAccess", false))))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.message").value("Max Member still owns 1 accounts, 0 contacts and 0 deals. Reassign them first."));
        } finally {
            accountRepository.delete(account);
            categoryRepository.delete(category);
        }
        mockMvc.perform(put("/api/users/" + max.getId()).header("Authorization", token(sam))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("name", "Max Member", "crmAccess", false))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.crmAccess").value(false));
    }

    @Test
    void ownerListsLeaveOutLeaveOnlyUsersButApproverPickersDont() throws Exception {
        String t = token(sam);
        mockMvc.perform(get("/api/users/options").header("Authorization", t))
                .andExpect(jsonPath("$[*].name", not(hasItem("Lou LeaveOnly"))))
                .andExpect(jsonPath("$[*].name", hasItem("Max Member")));
        mockMvc.perform(get("/api/users/options?includeLeaveOnly=true").header("Authorization", t))
                .andExpect(jsonPath("$[*].name", hasItem("Lou LeaveOnly")));
        mockMvc.perform(get("/api/dashboard/filter-options").header("Authorization", t))
                .andExpect(jsonPath("$.owners[*].name", not(hasItem("Lou LeaveOnly"))));
        mockMvc.perform(get("/api/users?crmAccess=false&size=100").header("Authorization", t))
                .andExpect(jsonPath("$.content[*].name", hasItem("Lou LeaveOnly")))
                .andExpect(jsonPath("$.content[*].name", not(hasItem("Max Member"))));
    }

    @Test
    void aLeaveOnlyUserCanBeALeaveApprover() throws Exception {
        String id = objectMapper.readTree(mockMvc.perform(post("/api/leave/requests").header("Authorization", token(max))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"leaveType\":\"PERSONAL\",\"startDate\":\"2030-03-05\",\"endDate\":\"2030-03-05\",\"reason\":\"Test\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).get("id").asText();
        String t = token(kim);
        mockMvc.perform(get("/api/leave/approvals/count").header("Authorization", t))
                .andExpect(jsonPath("$.approverStep").value("FIRST")).andExpect(jsonPath("$.pending").value(1));
        mockMvc.perform(post("/api/leave/requests/" + id + "/approve").header("Authorization", t)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PENDING_FINAL"));
        mockMvc.perform(get("/api/leave/balances?userId=" + max.getId()).header("Authorization", t)).andExpect(status().isOk());
    }

    @Test
    void aChangeOfAccessAppliesWithoutSigningInAgain() throws Exception {
        String t = token(lou);
        mockMvc.perform(get("/api/accounts").header("Authorization", t)).andExpect(status().isForbidden());
        lou.setCrmAccess(true);
        userRepository.save(lou);
        mockMvc.perform(get("/api/accounts").header("Authorization", t)).andExpect(status().isOk());
        lou.setCrmAccess(false);
        userRepository.save(lou);
        mockMvc.perform(get("/api/accounts").header("Authorization", t)).andExpect(status().isForbidden());
    }
}
