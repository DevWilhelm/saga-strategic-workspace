package com.rin.sagasia;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rin.sagasia.config.LeaveClock;
import com.rin.sagasia.entity.LeaveRequest;
import com.rin.sagasia.entity.User;
import com.rin.sagasia.enums.*;
import com.rin.sagasia.repository.*;
import com.rin.sagasia.util.XlsxWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Work Plan (SPEC.md, section 12). Today is Wednesday 3 March 2027.
 * Ana and Ben are CRM Members, Lou is leave-only, Ada an Admin, Sam a Super Admin.
 */
@SpringBootTest
@ActiveProfiles("test")
@DirtiesContext
@Import(WorkPlanControllerIntegrationTests.FixedToday.class)
class WorkPlanControllerIntegrationTests {

    static final LocalDate TODAY = LocalDate.of(2027, 3, 3);
    static final String PASSWORD = "Work@12345";

    @TestConfiguration
    static class FixedToday {
        @Bean
        @Primary
        LeaveClock fixedLeaveClock() {
            ZoneId bangkok = ZoneId.of("Asia/Bangkok");
            return new LeaveClock(Clock.fixed(TODAY.atTime(9, 0).atZone(bangkok).toInstant(), bangkok));
        }
    }

    @Autowired WebApplicationContext context;
    @Autowired ObjectMapper objectMapper;
    @Autowired UserRepository userRepository;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired LeaveRequestRepository leaveRequestRepository;
    @Autowired DailyUpdateRepository updateRepository;
    @Autowired WorkTaskRepository taskRepository;
    @Autowired WorkProjectRepository projectRepository;
    @Autowired WorkCallMemberRepository callMemberRepository;

    MockMvc mockMvc;
    User ana, ben, lou, ada, sam;
    final Map<UUID, String> tokens = new HashMap<>();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        updateRepository.deleteAll();
        taskRepository.deleteAll();
        projectRepository.deleteAll();
        callMemberRepository.deleteAll();
        leaveRequestRepository.deleteAll();
        ana = person("ana.work@example.com", "Ana Writer", Role.MEMBER, true);
        ben = person("ben.work@example.com", "Ben Builder", Role.MEMBER, true);
        lou = person("lou.work@example.com", "Lou LeaveOnly", Role.MEMBER, false);
        ada = person("ada.work@example.com", "Ada Admin", Role.ADMIN, true);
        sam = person("sam.work@example.com", "Sam Super", Role.SUPER_ADMIN, true);
    }

    private User person(String email, String name, Role role, boolean crm) {
        User u = userRepository.findByEmail(email).orElseGet(User::new);
        u.setEmail(email);
        u.setName(name);
        u.setUsername(email.split("@")[0]);
        u.setRole(role);
        u.setStatus(UserStatus.ACTIVE);
        u.setPassword(passwordEncoder.encode(PASSWORD));
        u.setCrmAccess(crm);
        return userRepository.save(u);
    }

    private String token(User user) throws Exception {
        String cached = tokens.get(user.getId());
        if (cached != null) return cached;
        String body = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("identifier", user.getEmail(), "password", PASSWORD))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String t = "Bearer " + objectMapper.readTree(body).get("accessToken").asText();
        tokens.put(user.getId(), t);
        return t;
    }

    private ResultActions as(User who, org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder<?> req) throws Exception {
        return mockMvc.perform(req.header("Authorization", token(who)));
    }

    private ResultActions json(User who, org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder<?> req, Object body) throws Exception {
        return as(who, req.contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body)));
    }

    private JsonNode read(ResultActions r) throws Exception {
        return objectMapper.readTree(r.andReturn().getResponse().getContentAsString());
    }

    private String project(String name, String code) throws Exception {
        return read(json(ada, post("/api/work/projects"), Map.of("name", name, "code", code)).andExpect(status().isCreated()))
                .get("id").asText();
    }

    private static Map<String, Object> line(String text) {
        return Map.of("text", text);
    }

    private ResultActions save(User who, LocalDate date, List<?> done, List<?> next, String blockers) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("done", done);
        body.put("next", next);
        body.put("blockers", blockers);
        return json(who, put("/api/work/updates/me?date=" + date), body);
    }

    private String task(User creator, Map<String, Object> fields) throws Exception {
        return read(json(creator, post("/api/work/tasks"), fields).andExpect(status().isCreated())).get("id").asText();
    }

    // ------------------------------------------------------------------ daily updates (W3–W5, W10)

    @Test
    void myDaySavesLinesRecognisesProjectCodesAndShowsYesterdaysPlan() throws Exception {
        String ab = project("Artbox market entry", "AB");
        save(ana, TODAY.minusDays(1), List.of(line("Kick-off notes")), List.of(line("AB: deck review"), line("Call the client")), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.update.next[0].text").value("deck review"))
                .andExpect(jsonPath("$.update.next[0].project.code").value("AB"))
                .andExpect(jsonPath("$.update.next[1].project").doesNotExist());

        as(ana, get("/api/work/updates/me"))
                .andExpect(jsonPath("$.date").value(TODAY.toString()))
                .andExpect(jsonPath("$.workingDay").value(true))
                .andExpect(jsonPath("$.update").doesNotExist())
                .andExpect(jsonPath("$.previous.date").value(TODAY.minusDays(1).toString()))
                .andExpect(jsonPath("$.previous.next", hasSize(2)));

        save(ana, TODAY, List.of(Map.of("text", "deck review", "projectId", ab)), List.of(line("Call the client")), "Waiting for data")
                .andExpect(jsonPath("$.update.done[0].project.code").value("AB"))
                .andExpect(jsonPath("$.update.blockers").value("Waiting for data"))
                .andExpect(jsonPath("$.update.edited").value(false));

        // Emptying an update removes it.
        save(ana, TODAY, List.of(), List.of(), " ").andExpect(jsonPath("$.update").doesNotExist());
        assertThat(updateRepository.findByUserIdAndWorkDate(ana.getId(), TODAY)).isEmpty();
    }

    @Test
    void pastChangesAreMarkedEditedAndFarFutureDatesAreRefused() throws Exception {
        save(ben, TODAY.minusDays(2), List.of(line("First version")), List.of(), null).andExpect(jsonPath("$.update.edited").value(false));
        save(ben, TODAY.minusDays(2), List.of(line("Second version")), List.of(), null).andExpect(jsonPath("$.update.edited").value(true));
        save(ben, TODAY.plusDays(15), List.of(line("Too early")), List.of(), null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].message").value("You can plan up to 14 days ahead."));
        save(ben, TODAY, List.of(line("x".repeat(1001))), List.of(), null).andExpect(status().isBadRequest());
    }

    @Test
    void closedProjectsCantBePickedForNewLines() throws Exception {
        String old = project("Old project", "OLD");
        json(ada, put("/api/work/projects/" + old), Map.of("name", "Old project", "code", "OLD", "status", "CLOSED")).andExpect(status().isOk());
        save(ana, TODAY, List.of(Map.of("text", "More work", "projectId", old)), List.of(), null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].message").value("Old project is closed. Choose another project."));
        // A closed project's code is no longer recognised either.
        save(ana, TODAY, List.of(line("OLD: more work")), List.of(), null)
                .andExpect(jsonPath("$.update.done[0].project").doesNotExist())
                .andExpect(jsonPath("$.update.done[0].text").value("OLD: more work"));
    }

    // ------------------------------------------------------------------ Daily Call, leave and call order (W8, W11, W12)

    @Test
    void dailyCallShowsUpdatedNotUpdatedAndLeaveWithoutTheReason() throws Exception {
        leaveRequestRepository.save(LeaveRequest.builder().user(ben).leaveType(LeaveType.ANNUAL).startDate(TODAY).endDate(TODAY)
                .partOfDay(PartOfDay.FULL).workingDays(BigDecimal.ONE).reason("Family trip").status(LeaveStatus.APPROVED).build());
        save(ana, TODAY, List.of(line("Wrote the summary")), List.of(), null);

        JsonNode day = read(as(lou, get("/api/work/updates/day")).andExpect(status().isOk()));
        Map<String, JsonNode> byName = new HashMap<>();
        day.get("people").forEach(p -> byName.put(p.get("person").get("name").asText(), p));
        assertThat(byName.get("Ana Writer").get("status").asText()).isEqualTo("UPDATED");
        assertThat(byName.get("Ben Builder").get("status").asText()).isEqualTo("ON_LEAVE");
        assertThat(byName.get("Ben Builder").get("leave").get("type").asText()).isEqualTo("ANNUAL");
        assertThat(byName.get("Lou LeaveOnly").get("status").asText()).isEqualTo("NOT_UPDATED");
        assertThat(day.toString()).doesNotContain("Family trip");
        assertThat(day.get("previousWorkingDay").asText()).isEqualTo("2027-03-02");
        assertThat(day.get("nextWorkingDay").asText()).isEqualTo("2027-03-04");
    }

    @Test
    void superAdminsSetTheCallOrderAndWhoIsInIt() throws Exception {
        as(ana, get("/api/work/call-members")).andExpect(status().isForbidden());
        List<Map<String, Object>> order = new ArrayList<>();
        order.add(Map.of("userId", lou.getId(), "included", true));
        order.add(Map.of("userId", ana.getId(), "included", true));
        order.add(Map.of("userId", ben.getId(), "included", false));
        json(sam, put("/api/work/call-members"), order).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Lou LeaveOnly"))
                .andExpect(jsonPath("$[2].included").value(false));

        JsonNode people = read(as(ana, get("/api/work/updates/day"))).get("people");
        List<String> names = new ArrayList<>();
        people.forEach(p -> names.add(p.get("person").get("name").asText()));
        assertThat(names.subList(0, 2)).containsExactly("Lou LeaveOnly", "Ana Writer");
        assertThat(names).doesNotContain("Ben Builder").contains("Sam Super");   // people not on the saved list join at the end
    }

    // ------------------------------------------------------------------ tasks (W6, W7, W16)

    @Test
    void taskRightsStatusesAndTickingDoneFromAnUpdate() throws Exception {
        String ab = project("Artbox market entry", "AB");
        Map<String, Object> fields = new HashMap<>(Map.of("title", "Draft the SOP deck", "projectId", ab,
                "assigneeId", ben.getId(), "reviewerId", ana.getId(), "dueDate", TODAY.minusDays(1).toString()));
        String id = task(ana, fields);

        as(ben, get("/api/work/tasks/count")).andExpect(jsonPath("$.overdue").value(1)).andExpect(jsonPath("$.open").value(1));
        as(lou, get("/api/work/tasks/" + id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.task.overdue").value(true))
                .andExpect(jsonPath("$.task.canEdit").value(false));
        json(lou, patch("/api/work/tasks/" + id + "/status"), Map.of("status", "DONE")).andExpect(status().isForbidden());
        json(ben, patch("/api/work/tasks/" + id + "/status"), Map.of("status", "IN_PROGRESS"))
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        // Ben ticks it as done in his update: it has a reviewer, so it goes to In review.
        save(ben, TODAY, List.of(Map.of("text", "Draft the SOP deck", "taskId", id)), List.of(), null)
                .andExpect(jsonPath("$.update.done[0].taskStatus").value("IN_REVIEW"))
                .andExpect(jsonPath("$.update.done[0].project.code").value("AB"));
        json(ana, patch("/api/work/tasks/" + id + "/status"), Map.of("status", "DONE"))
                .andExpect(jsonPath("$.status").value("DONE")).andExpect(jsonPath("$.doneAt").isNotEmpty());
        as(ben, get("/api/work/tasks/count")).andExpect(jsonPath("$.overdue").value(0));
        as(ana, get("/api/work/tasks/" + id)).andExpect(jsonPath("$.mentions[0].text").value("Draft the SOP deck"));

        // The assignee can't delete it; the creator can, and the update line keeps its text.
        as(ben, delete("/api/work/tasks/" + id)).andExpect(status().isForbidden());
        as(ana, delete("/api/work/tasks/" + id)).andExpect(status().isNoContent());
        as(ben, get("/api/work/updates/me")).andExpect(jsonPath("$.update.done[0].text").value("Draft the SOP deck"))
                .andExpect(jsonPath("$.update.done[0].taskId").doesNotExist());
    }

    @Test
    void taskChecksAndFilters() throws Exception {
        String ab = project("Artbox market entry", "AB");
        json(ana, post("/api/work/tasks"), Map.of("title", " ")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItems("title", "assigneeId")));
        json(ana, post("/api/work/tasks"), Map.of("title", "Review", "assigneeId", ben.getId(), "reviewerId", ben.getId()))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("reviewerId"));

        task(ana, Map.of("title", "Later", "assigneeId", ben.getId()));
        task(ana, Map.of("title", "Soon", "assigneeId", ben.getId(), "dueDate", TODAY.plusDays(2).toString(), "projectId", ab));
        task(ana, Map.of("title", "Urgent today", "assigneeId", ben.getId(), "dueDate", TODAY.toString(), "urgent", true));
        task(ana, Map.of("title", "Late", "assigneeId", ana.getId(), "dueDate", TODAY.minusDays(3).toString()));

        // Default order: by due date (soonest first), tasks without a date last.
        as(ben, get("/api/work/tasks?mine=true"))
                .andExpect(jsonPath("$.content[*].title", contains("Urgent today", "Soon", "Later")));
        as(ana, get("/api/work/tasks?projectId=" + ab)).andExpect(jsonPath("$.totalElements").value(1));
        as(ana, get("/api/work/tasks?due=overdue")).andExpect(jsonPath("$.content[*].title", contains("Late")));
        as(ana, get("/api/work/tasks?due=today&urgent=true")).andExpect(jsonPath("$.totalElements").value(1));
        as(ana, get("/api/work/tasks?due=none")).andExpect(jsonPath("$.content[*].title", contains("Later")));
        as(ana, get("/api/work/tasks?q=SOON")).andExpect(jsonPath("$.totalElements").value(1));
        as(ana, get("/api/work/tasks?status=TODO,DONE")).andExpect(jsonPath("$.totalElements").value(4));
        as(ana, get("/api/work/tasks?status=DONE")).andExpect(jsonPath("$.totalElements").value(0));
        as(ana, get("/api/work/tasks?assigneeId=" + ana.getId())).andExpect(jsonPath("$.totalElements").value(1));
    }

    // ------------------------------------------------------------------ projects (W13, W14)

    @Test
    void onlyAdminsManageProjectsAndTheListCountsTasks() throws Exception {
        json(ana, post("/api/work/projects"), Map.of("name", "Mine", "code", "MN")).andExpect(status().isForbidden());
        String ab = project("Artbox market entry", "ab");
        json(sam, post("/api/work/projects"), Map.of("name", "Another", "code", "AB")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].message").value("Another project already uses this code."));
        json(sam, post("/api/work/projects"), Map.of("name", "Bad code", "code", "A B")).andExpect(status().isBadRequest());

        task(ana, Map.of("title", "One", "assigneeId", ben.getId(), "projectId", ab, "dueDate", TODAY.minusDays(1).toString()));
        task(ana, Map.of("title", "Two", "assigneeId", ben.getId(), "projectId", ab, "status", "DONE"));
        save(ben, TODAY.minusDays(1), List.of(line("AB: market sizing")), List.of(), null);

        as(lou, get("/api/work/projects/" + ab)).andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("AB"))
                .andExpect(jsonPath("$.openTasks").value(1))
                .andExpect(jsonPath("$.overdueTasks").value(1))
                .andExpect(jsonPath("$.taskCounts.DONE").value(1))
                .andExpect(jsonPath("$.lastActivity").isNotEmpty())   // task times use the real clock in tests
                .andExpect(jsonPath("$.canEdit").value(false));
        as(lou, get("/api/work/projects/" + ab + "/timeline"))
                .andExpect(jsonPath("$.content[0].text").value("market sizing"))
                .andExpect(jsonPath("$.content[0].person.name").value("Ben Builder"));
    }

    // ------------------------------------------------------------------ search, grid and export (W15, W18)

    @Test
    void searchGridAndExport() throws Exception {
        String ab = project("Artbox market entry", "AB");
        save(ana, LocalDate.of(2027, 3, 1), List.of(line("AB: label check")), List.of(line("Supplier list")), null);
        save(ben, LocalDate.of(2027, 3, 2), List.of(line("Pricing model")), List.of(), "Need the data room");

        as(lou, get("/api/work/updates/search?q=label")).andExpect(jsonPath("$.totalElements").value(1));
        as(lou, get("/api/work/updates/search?q=ben builder")).andExpect(jsonPath("$.totalElements").value(1));
        as(lou, get("/api/work/updates/search?projectId=" + ab)).andExpect(jsonPath("$.content[0].text").value("label check"));
        as(lou, get("/api/work/updates/search?from=2027-03-02")).andExpect(jsonPath("$.totalElements").value(1));

        // Mon 1 – Sun 7 March: five working days.
        JsonNode grid = read(as(lou, get("/api/work/updates/grid?from=2027-03-01&to=2027-03-07")).andExpect(status().isOk()));
        assertThat(grid.get("days")).hasSize(5);
        as(lou, get("/api/work/updates/grid?from=2027-01-01&to=2027-03-31")).andExpect(status().isBadRequest());

        byte[] file = as(lou, get("/api/work/updates/grid/export?from=2027-03-01&to=2027-03-05"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("work-plan-2027-03-01-to-2027-03-05.xlsx")))
                .andReturn().getResponse().getContentAsByteArray();
        XlsxWorkbook.Sheet sheet = XlsxWorkbook.read(file).get(0);
        assertThat(sheet.cell(1, 1)).isEqualTo("Mon 1 Mar 2027");
        assertThat(sheet.cell(2, 1)).isEqualTo("Completed Tasks");
        assertThat(sheet.cell(2, 2)).isEqualTo("Current and Upcoming Tasks");
        String all = sheet.rows().values().stream().flatMap(r -> r.values().stream()).reduce("", String::concat);
        assertThat(all).contains("• AB: label check", "Blockers: Need the data room");
    }

    // ------------------------------------------------------------------ tracker import (W17)

    @Test
    void importReadsTheTrackerAndSkipsDaysAlreadyWritten() throws Exception {
        project("Artbox market entry", "AB");
        long mar1 = ChronoUnit.DAYS.between(LocalDate.of(1899, 12, 30), LocalDate.of(2027, 3, 1));
        List<List<String>> rows = List.of(
                List.of("", String.valueOf(mar1), "", "3/2/2027 (Tuesday)", "", "2/26/2027 (Friday)", ""),
                List.of("Team Members", "Completed Tasks", "Current and Upcoming Tasks", "Completed Tasks",
                        "Current and Upcoming Tasks", "Completed Tasks", "Current and Upcoming Tasks"),
                List.of("Ana / Annie", "- AB: label check\n- A", "Artbox market entry\n- Supplier list", "Sick leave", "", "stale column", ""),
                List.of("Nobody Here", "- Something", "", "", "", "", ""));
        byte[] file = XlsxWorkbook.write("March 2027", rows, 0, List.of(), List.of());
        MockMultipartFile upload = new MockMultipartFile("file", "tracker.xlsx", "application/octet-stream", file);

        as(ana, multipart("/api/work/import/preview").file(upload)).andExpect(status().isForbidden());
        as(sam, multipart("/api/work/import/preview").file(upload)).andExpect(status().isOk())
                .andExpect(jsonPath("$.sheets", contains("March 2027")))
                .andExpect(jsonPath("$.days").value(2))   // the February column in a March sheet is left out
                .andExpect(jsonPath("$.people[0].name").value("Ana / Annie"))
                .andExpect(jsonPath("$.people[0].cells").value(2))
                .andExpect(jsonPath("$.people[0].suggestedUserName").value("Ana Writer"))
                .andExpect(jsonPath("$.people[1].suggestedUserId").doesNotExist());

        save(ana, LocalDate.of(2027, 3, 2), List.of(line("Written in the system")), List.of(), null);
        String mapping = objectMapper.writeValueAsString(Map.of("Ana / Annie", ana.getId()));
        as(sam, multipart("/api/work/import").file(upload).param("mapping", mapping)).andExpect(status().isOk())
                .andExpect(jsonPath("$.updatesCreated").value(1))
                .andExpect(jsonPath("$.lines").value(2))
                .andExpect(jsonPath("$.skippedExisting").value(1))
                .andExpect(jsonPath("$.skippedUnmapped").value(1));

        as(ana, get("/api/work/updates/me?date=2027-03-01"))
                .andExpect(jsonPath("$.update.imported").value(true))
                .andExpect(jsonPath("$.update.done", hasSize(1)))   // the "A" placeholder is skipped
                .andExpect(jsonPath("$.update.done[0].project.code").value("AB"))
                .andExpect(jsonPath("$.update.done[0].text").value("label check"))
                .andExpect(jsonPath("$.update.next[0].project.code").value("AB"))   // under the "Artbox market entry" heading
                .andExpect(jsonPath("$.update.next[0].text").value("Supplier list"));
        as(ana, get("/api/work/updates/me?date=2027-03-02")).andExpect(jsonPath("$.update.done[0].text").value("Written in the system"));
    }

    @Test
    void leaveOnlyUsersCanUseWorkPlan() throws Exception {
        save(lou, TODAY, List.of(line("Filed the receipts")), List.of(), null).andExpect(status().isOk());
        task(lou, Map.of("title", "Book the venue", "assigneeId", ana.getId()));
        as(lou, get("/api/work/tasks")).andExpect(status().isOk());
        as(lou, get("/api/work/projects")).andExpect(status().isOk());
        as(lou, get("/api/work/people")).andExpect(status().isOk()).andExpect(jsonPath("$[*].name", hasItems("Ana Writer", "Lou LeaveOnly")));
        as(lou, get("/api/accounts")).andExpect(status().isForbidden());
    }
}
