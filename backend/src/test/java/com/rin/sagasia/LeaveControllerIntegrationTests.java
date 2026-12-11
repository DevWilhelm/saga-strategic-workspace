package com.rin.sagasia;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rin.sagasia.config.LeaveClock;
import com.rin.sagasia.entity.LeaveRequest;
import com.rin.sagasia.entity.PublicHoliday;
import com.rin.sagasia.entity.User;
import com.rin.sagasia.enums.*;
import com.rin.sagasia.repository.LeaveApproverRepository;
import com.rin.sagasia.repository.LeaveRequestRepository;
import com.rin.sagasia.repository.LeaveSettingRepository;
import com.rin.sagasia.repository.PublicHolidayRepository;
import com.rin.sagasia.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Leave requests (SPEC.md, "Leave Requests"). "Today" is fixed at Wednesday 3 March 2027, Bangkok time.
 *
 * People: Ada (Admin) manages Mia (employee, Annual Leave since Oct 2025), Ivy (intern) and Ned (employee who
 * joined Jan 2027, probation to 31 Mar, Annual Leave from 1 Oct 2027). Oscar is an Admin with no team; Sam is
 * a Super Admin; Una has no employment details yet. Kim and Shane hold the default approver emails, so they are
 * the first and final approvers (SPEC.md, section 9).
 */
@SpringBootTest
@ActiveProfiles("test")
@DirtiesContext
@Import(LeaveControllerIntegrationTests.FixedToday.class)
class LeaveControllerIntegrationTests {

    static final LocalDate TODAY = LocalDate.of(2027, 3, 3);
    static final String PASSWORD = "Leave@1234";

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
    @Autowired LeaveRequestRepository leaveRequestRepository;
    @Autowired PublicHolidayRepository publicHolidayRepository;
    @Autowired LeaveSettingRepository leaveSettingRepository;
    @Autowired LeaveApproverRepository leaveApproverRepository;
    @Autowired PasswordEncoder passwordEncoder;

    MockMvc mockMvc;
    User ada, mia, ivy, ned, oscar, sam, una, kim, shane;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        objectMapper.findAndRegisterModules();
        leaveRequestRepository.deleteAll();
        publicHolidayRepository.deleteAll();
        leaveSettingRepository.deleteAll();
        leaveApproverRepository.deleteAll();

        sam = person("sam.leave@example.com", "Sam Super", Role.SUPER_ADMIN, EmploymentType.EMPLOYEE, LocalDate.of(2020, 1, 6), null, null);
        ada = person("ada.leave@example.com", "Ada Admin", Role.ADMIN, EmploymentType.EMPLOYEE, LocalDate.of(2022, 1, 3), null, null);
        oscar = person("oscar.leave@example.com", "Oscar Other", Role.ADMIN, EmploymentType.EMPLOYEE, LocalDate.of(2022, 1, 3), null, null);
        mia = person("mia.leave@example.com", "Mia Member", Role.MEMBER, EmploymentType.EMPLOYEE, LocalDate.of(2025, 1, 6), LocalDate.of(2025, 4, 5), ada.getId());
        ivy = person("ivy.leave@example.com", "Ivy Intern", Role.MEMBER, EmploymentType.INTERN, LocalDate.of(2026, 6, 1), null, ada.getId());
        ned = person("ned.leave@example.com", "Ned New", Role.MEMBER, EmploymentType.EMPLOYEE, LocalDate.of(2027, 1, 4), LocalDate.of(2027, 3, 31), ada.getId());
        una = person("una.leave@example.com", "Una Unset", Role.MEMBER, null, null, null, ada.getId());
        // The default approvers are found by these emails (application.properties).
        kim = person("kanchanin.s@sagasiaconsulting.com", "Kim First", Role.ADMIN, EmploymentType.EMPLOYEE, LocalDate.of(2021, 3, 1), null, null);
        shane = person("shin@sagasiaconsulting.com", "Shane Final", Role.ADMIN, EmploymentType.EMPLOYEE, LocalDate.of(2019, 5, 6), null, null);
    }

    private User person(String email, String name, Role role, EmploymentType type, LocalDate start, LocalDate probationEnd, UUID managerId) {
        User u = userRepository.findByEmail(email).orElseGet(User::new);
        u.setEmail(email);
        u.setName(name);
        u.setRole(role);
        u.setStatus(UserStatus.ACTIVE);
        u.setPassword(passwordEncoder.encode(PASSWORD));
        u.setEmploymentType(type);
        u.setStartDate(start);
        u.setProbationEndDate(probationEnd);
        u.setManagerId(managerId);
        return userRepository.save(u);
    }

    private String token(User user) throws Exception {
        String body = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("identifier", user.getEmail(), "password", PASSWORD))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + objectMapper.readTree(body).get("accessToken").asText();
    }

    private String json(Object value) throws Exception {
        return objectMapper.writeValueAsString(value);
    }

    private static Map<String, Object> leave(String type, String start, String end) {
        Map<String, Object> m = new HashMap<>();
        m.put("leaveType", type);
        m.put("startDate", start);
        m.put("endDate", end);
        m.put("reason", "Family matter");
        return m;
    }

    private ResultActions apply(User who, Map<String, Object> body) throws Exception {
        return mockMvc.perform(post("/api/leave/requests").header("Authorization", token(who))
                .contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    private ResultActions preview(User who, Map<String, Object> body) throws Exception {
        return mockMvc.perform(post("/api/leave/requests/preview").header("Authorization", token(who))
                .contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    private String applyOk(User who, Map<String, Object> body) throws Exception {
        String res = apply(who, body).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(res).get("id").asText();
    }

    private ResultActions decide(User who, String id, String action, String note) throws Exception {
        return mockMvc.perform(post("/api/leave/requests/" + id + "/" + action).header("Authorization", token(who))
                .contentType(MediaType.APPLICATION_JSON).content(json(note == null ? Map.of() : Map.of("note", note))));
    }

    private JsonNode balance(User who, String type) throws Exception {
        String res = mockMvc.perform(get("/api/leave/balances").header("Authorization", token(who)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        for (JsonNode b : objectMapper.readTree(res).get("balances")) {
            if (b.get("leaveType").asText().equals(type)) return b;
        }
        throw new AssertionError("no balance for " + type);
    }

    // ---------------------------------------------------------------- applying and approving

    @Test
    void personalLeaveNeedsBothApprovalsThenCountsAsTaken() throws Exception {
        // Mon 15 – Tue 16 March: 2 working days.
        String id = applyOk(mia, leave("PERSONAL", "2027-03-15", "2027-03-16"));
        assertDays(balance(mia, "PERSONAL"), "3", "0", "2", "1");

        decide(kim, id, "approve", "Fine by me").andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING_FINAL"))
                .andExpect(jsonPath("$.firstApproverName").value("Kim First"))
                .andExpect(jsonPath("$.firstDecisionNote").value("Fine by me"))
                .andExpect(jsonPath("$.waitingForName").value("Shane Final"));
        assertDays(balance(mia, "PERSONAL"), "3", "0", "2", "1");   // still waiting

        decide(shane, id, "approve", "Enjoy").andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.approverName").value("Shane Final"))
                .andExpect(jsonPath("$.decisionNote").value("Enjoy"));
        assertDays(balance(mia, "PERSONAL"), "3", "2", "0", "1");
    }

    private static void assertDays(JsonNode b, String entitlement, String taken, String pending, String remaining) {
        assertNum(b.get("entitlement"), entitlement);
        assertNum(b.get("taken"), taken);
        assertNum(b.get("pending"), pending);
        assertNum(b.get("remaining"), remaining);
    }

    private static void assertNum(JsonNode n, String expected) {
        org.assertj.core.api.Assertions.assertThat(n.decimalValue()).isEqualByComparingTo(new BigDecimal(expected));
    }

    @Test
    void sickLeaveIsRecordedWithoutApprovalAndCanBeBackdated() throws Exception {
        apply(mia, leave("SICK", "2027-03-01", "2027-03-02")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("RECORDED"))
                .andExpect(jsonPath("$.workingDays").value(2.0));

        apply(mia, leave("SICK", "2027-01-15", "2027-01-15")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Sick Leave can be recorded up to 30 days back."));
        assertNum(balance(mia, "SICK").get("taken"), "2");
    }

    @Test
    void weekendsAndPublicHolidaysDontCount() throws Exception {
        publicHolidayRepository.save(PublicHoliday.builder().holidayDate(LocalDate.of(2027, 3, 10)).name("Test Holiday").build());
        // Mon 8 – Sun 14 March: 5 weekdays, one of them a holiday.
        preview(mia, leave("PERSONAL", "2027-03-08", "2027-03-14")).andExpect(status().isOk())
                .andExpect(jsonPath("$.workingDays").value(4.0))
                .andExpect(jsonPath("$.holidaysInRange[0].name").value("Test Holiday"))
                .andExpect(jsonPath("$.errors", hasSize(1)))   // 4 days > 3 Personal days
                .andExpect(jsonPath("$.errors[0].message").value("You have 3 Personal Leave days left this year; this request needs 4."));

        preview(mia, leave("PERSONAL", "2027-03-13", "2027-03-14")).andExpect(status().isOk())
                .andExpect(jsonPath("$.errors[0].message").value("These dates have no working days."));
    }

    @Test
    void halfDaysCountAsHalfAndOnlyOnOneDay() throws Exception {
        Map<String, Object> half = leave("PERSONAL", "2027-03-15", "2027-03-15");
        half.put("partOfDay", "MORNING");
        apply(mia, half).andExpect(status().isCreated()).andExpect(jsonPath("$.workingDays").value(0.5));

        Map<String, Object> afternoon = leave("PERSONAL", "2027-03-15", "2027-03-15");
        afternoon.put("partOfDay", "AFTERNOON");
        apply(mia, afternoon).andExpect(status().isCreated());   // the other half of the same day is fine

        Map<String, Object> twoDays = leave("PERSONAL", "2027-03-16", "2027-03-17");
        twoDays.put("partOfDay", "MORNING");
        apply(mia, twoDays).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("A half day is only possible when the first and last day are the same."));
    }

    @Test
    void annualLeaveStartsSixMonthsAfterProbation() throws Exception {
        // Ned's probation ends 31 Mar 2027, so Annual Leave is available from 1 Oct 2027.
        apply(ned, leave("ANNUAL", "2027-09-30", "2027-09-30")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Annual Leave is available from 1 Oct 2027."));
        apply(ned, leave("ANNUAL", "2027-10-01", "2027-10-01")).andExpect(status().isCreated());

        // Q4: the whole 6 days in the year he becomes eligible.
        assertNum(balance(ned, "ANNUAL").get("entitlement"), "6");
        mockMvc.perform(get("/api/leave/balances").header("Authorization", token(ned)))
                .andExpect(jsonPath("$.annualEligibleFrom").value("2027-10-01"));
    }

    @Test
    void internsGetNoAnnualLeave() throws Exception {
        apply(ivy, leave("ANNUAL", "2027-04-05", "2027-04-05")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Annual Leave isn't available for interns."));
        assertNum(balance(ivy, "ANNUAL").get("entitlement"), "0");
        assertNum(balance(ivy, "PERSONAL").get("entitlement"), "3");
    }

    @Test
    void overlappingRequestsAreRefused() throws Exception {
        applyOk(mia, leave("PERSONAL", "2027-03-15", "2027-03-16"));
        apply(mia, leave("SICK", "2027-03-16", "2027-03-17")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("You already have leave on 16 Mar 2027."));
    }

    @Test
    void pendingDaysAreHeldSoTheBalanceCantBeUsedTwice() throws Exception {
        applyOk(mia, leave("PERSONAL", "2027-03-15", "2027-03-16"));
        apply(mia, leave("PERSONAL", "2027-03-22", "2027-03-23")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("You have 1 Personal Leave days left this year; this request needs 2."));
    }

    @Test
    void requestsCantSpanNewYearOrStartInThePast() throws Exception {
        apply(mia, leave("ANNUAL", "2027-12-30", "2028-01-03")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Please split leave over New Year into two requests."));
        apply(mia, leave("PERSONAL", "2027-03-02", "2027-03-02")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Personal and Annual Leave can't start in the past."));
    }

    @Test
    void personalLeaveNeedsAReason() throws Exception {
        Map<String, Object> noReason = leave("PERSONAL", "2027-03-15", "2027-03-15");
        noReason.put("reason", "  ");
        apply(mia, noReason).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("reason"));
    }

    @Test
    void shortNoticeIsAWarningNotAnError() throws Exception {
        // Thu 4 March is tomorrow: no working days of notice.
        preview(mia, leave("PERSONAL", "2027-03-04", "2027-03-04")).andExpect(status().isOk())
                .andExpect(jsonPath("$.errors", hasSize(0)))
                .andExpect(jsonPath("$.warnings[0]", containsString("at least 3 working days ahead")));
        apply(mia, leave("PERSONAL", "2027-03-04", "2027-03-04")).andExpect(status().isCreated());
    }

    @Test
    void peopleWithoutEmploymentDetailsCantApply() throws Exception {
        apply(una, leave("SICK", "2027-03-03", "2027-03-03")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("Ask your admin")));
        mockMvc.perform(get("/api/leave/balances").header("Authorization", token(una)))
                .andExpect(jsonPath("$.profileComplete").value(false));
    }

    // ---------------------------------------------------------------- who decides

    @Test
    void onlyTheApproverForTheCurrentStepDecides() throws Exception {
        String id = applyOk(mia, leave("PERSONAL", "2027-03-15", "2027-03-15"));
        // C2, C3: Mia's manager and Super Admins no longer approve; the final approver can't skip the first step.
        decide(ada, id, "approve", null).andExpect(status().isForbidden());
        decide(sam, id, "approve", null).andExpect(status().isForbidden());
        decide(shane, id, "approve", null).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("This request is waiting for the first approver, Kim First."));

        decide(kim, id, "approve", null).andExpect(status().isOk());
        decide(kim, id, "approve", null).andExpect(status().isForbidden());   // step 2 is Shane's
        decide(shane, id, "approve", null).andExpect(status().isOk());
        decide(shane, id, "approve", null).andExpect(status().isConflict());  // already approved
    }

    @Test
    void eitherApproverCanRejectWithAReason() throws Exception {
        String first = applyOk(mia, leave("PERSONAL", "2027-03-15", "2027-03-15"));
        decide(kim, first, "reject", null).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Please give a reason for rejecting."));
        decide(kim, first, "reject", "Busy week").andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.approverName").value("Kim First"));

        String second = applyOk(mia, leave("ANNUAL", "2027-03-22", "2027-03-22"));
        decide(kim, second, "approve", null).andExpect(status().isOk());
        decide(shane, second, "reject", "Quarter end").andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.firstApproverName").value("Kim First"));
        assertNum(balance(mia, "PERSONAL").get("remaining"), "3");   // rejected days come back
        assertNum(balance(mia, "ANNUAL").get("remaining"), "6");
    }

    @Test
    void theFirstApproversOwnLeaveGoesStraightToTheFinalApprover() throws Exception {
        String id = applyOk(kim, leave("PERSONAL", "2027-03-15", "2027-03-15"));
        mockMvc.perform(get("/api/leave/requests").header("Authorization", token(kim)))
                .andExpect(jsonPath("$[0].status").value("PENDING_FINAL"));
        decide(kim, id, "approve", null).andExpect(status().isForbidden());
        decide(shane, id, "approve", null).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("APPROVED"));
    }

    @Test
    void theFinalApproversOwnLeaveNeedsOnlyTheFirstApproval() throws Exception {
        String id = applyOk(shane, leave("PERSONAL", "2027-03-15", "2027-03-15"));
        decide(shane, id, "approve", null).andExpect(status().isForbidden());
        decide(kim, id, "approve", "OK").andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.approverName").value("Kim First"));
    }

    @Test
    void personalAndAnnualLeaveNeedTheApproversSetUp() throws Exception {
        kim.setStatus(UserStatus.INACTIVE);
        userRepository.save(kim);
        try {
            apply(mia, leave("PERSONAL", "2027-03-15", "2027-03-15")).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value("Leave approvers aren't set up yet. Ask a Super Admin."));
            apply(mia, leave("SICK", "2027-03-02", "2027-03-02")).andExpect(status().isCreated());   // sick still works
        } finally {
            kim.setStatus(UserStatus.ACTIVE);
            userRepository.save(kim);
        }
    }

    @Test
    void eachApproverSeesTheirOwnStep() throws Exception {
        String miaLeave = applyOk(mia, leave("PERSONAL", "2027-03-15", "2027-03-15"));
        applyOk(ivy, leave("PERSONAL", "2027-03-16", "2027-03-16"));

        mockMvc.perform(get("/api/leave/approvals/count").header("Authorization", token(kim)))
                .andExpect(jsonPath("$.pending").value(2)).andExpect(jsonPath("$.approverStep").value("FIRST"));
        mockMvc.perform(get("/api/leave/approvals/count").header("Authorization", token(shane)))
                .andExpect(jsonPath("$.pending").value(0)).andExpect(jsonPath("$.approverStep").value("FINAL"));
        mockMvc.perform(get("/api/leave/approvals/count").header("Authorization", token(ada)))
                .andExpect(jsonPath("$.pending").value(0)).andExpect(jsonPath("$.approverStep").doesNotExist());

        decide(kim, miaLeave, "approve", null).andExpect(status().isOk());
        mockMvc.perform(get("/api/leave/approvals/count").header("Authorization", token(shane)))
                .andExpect(jsonPath("$.pending").value(1));
        mockMvc.perform(get("/api/leave/requests?scope=approvals").header("Authorization", token(shane)))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].userName").value("Mia Member"))
                .andExpect(jsonPath("$[0].canDecide").value(true));
        mockMvc.perform(get("/api/leave/requests?scope=approvals").header("Authorization", token(kim)))
                .andExpect(jsonPath("$", hasSize(2)));   // Ivy's waiting, and Mia's that Kim approved
        mockMvc.perform(get("/api/leave/requests?scope=all").header("Authorization", token(mia)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/leave/balances?userId=" + mia.getId()).header("Authorization", token(oscar)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/leave/balances?userId=" + mia.getId()).header("Authorization", token(shane)))
                .andExpect(status().isOk());
    }

    // ---------------------------------------------------------------- cancelling

    @Test
    void theApplicantCanCancelUntilFinalApprovalButNotAfter() throws Exception {
        String waiting = applyOk(mia, leave("PERSONAL", "2027-03-15", "2027-03-15"));
        decide(kim, waiting, "approve", null).andExpect(status().isOk());
        mockMvc.perform(post("/api/leave/requests/" + waiting + "/cancel").header("Authorization", token(mia)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CANCELLED"));

        String approved = applyOk(mia, leave("PERSONAL", "2027-03-22", "2027-03-22"));
        decide(kim, approved, "approve", null).andExpect(status().isOk());
        decide(shane, approved, "approve", null).andExpect(status().isOk())
                .andExpect(jsonPath("$.canCancel").value(true));   // Shane, the final approver, still can
        mockMvc.perform(get("/api/leave/requests").header("Authorization", token(mia)))
                .andExpect(jsonPath("$[?(@.id == '" + approved + "')].canCancel").value(false));
        // Locked for the applicant, even though it hasn't started.
        mockMvc.perform(post("/api/leave/requests/" + approved + "/cancel").header("Authorization", token(mia)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value(
                        "This leave has had final approval, so it can't be cancelled. Ask Shane Final if your plans change."));
        // C9: only the final approver can cancel it now.
        mockMvc.perform(post("/api/leave/requests/" + approved + "/cancel").header("Authorization", token(kim)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/leave/requests/" + approved + "/cancel").header("Authorization", token(ada)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/leave/requests/" + approved + "/cancel").header("Authorization", token(shane)))
                .andExpect(status().isOk());
        assertNum(balance(mia, "PERSONAL").get("remaining"), "3");
        mockMvc.perform(post("/api/leave/requests/" + approved + "/cancel").header("Authorization", token(shane)))
                .andExpect(status().isConflict());
    }

    @Test
    void approversAreASettingAndMustBeDifferentPeople() throws Exception {
        mockMvc.perform(get("/api/leave/settings").header("Authorization", token(mia)))
                .andExpect(jsonPath("$.firstApproverName").value("Kim First"))
                .andExpect(jsonPath("$.finalApproverName").value("Shane Final"));

        Map<String, Object> same = new HashMap<>(Map.of("personalDays", 3, "annualDays", 6, "annualWaitMonthsAfterProbation", 6,
                "noticeWorkingDays", 3, "sickBackdateDays", 30));
        same.put("firstApproverId", ada.getId().toString());
        same.put("finalApproverId", ada.getId().toString());
        mockMvc.perform(put("/api/leave/settings").header("Authorization", token(sam))
                        .contentType(MediaType.APPLICATION_JSON).content(json(same)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("The first and final approver must be different people."));

        same.put("finalApproverId", oscar.getId().toString());
        mockMvc.perform(put("/api/leave/settings").header("Authorization", token(sam))
                        .contentType(MediaType.APPLICATION_JSON).content(json(same)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstApproverName").value("Ada Admin"))
                .andExpect(jsonPath("$.finalApproverName").value("Oscar Other"));

        String id = applyOk(mia, leave("PERSONAL", "2027-03-15", "2027-03-15"));
        decide(kim, id, "approve", null).andExpect(status().isForbidden());   // no longer an approver
        decide(ada, id, "approve", null).andExpect(status().isOk());
        decide(oscar, id, "approve", null).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("APPROVED"));
    }

    // ---------------------------------------------------------------- calendar, report, settings

    @Test
    void calendarShowsTheTeamWithoutReasons() throws Exception {
        applyOk(mia, leave("PERSONAL", "2027-03-15", "2027-03-15"));
        applyOk(oscar, leave("PERSONAL", "2027-03-16", "2027-03-16"));

        mockMvc.perform(get("/api/leave/calendar?from=2027-03-01&to=2027-03-31").header("Authorization", token(ivy)))
                .andExpect(jsonPath("$", hasSize(1)))                       // Ivy's teammate Mia, not Oscar
                .andExpect(jsonPath("$[0].userName").value("Mia Member"))
                .andExpect(jsonPath("$[0].reason").doesNotExist());
        mockMvc.perform(get("/api/leave/calendar?from=2027-03-01&to=2027-03-31").header("Authorization", token(sam)))
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void reportAndSettingsAreForSuperAdmins() throws Exception {
        mockMvc.perform(get("/api/leave/report").header("Authorization", token(ada))).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/leave/report/export?format=xlsx").header("Authorization", token(sam)))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("leave-report-")));

        Map<String, Object> settings = Map.of("personalDays", 5, "annualDays", 6, "annualWaitMonthsAfterProbation", 6,
                "noticeWorkingDays", 3, "sickBackdateDays", 30);
        mockMvc.perform(put("/api/leave/settings").header("Authorization", token(ada))
                .contentType(MediaType.APPLICATION_JSON).content(json(settings))).andExpect(status().isForbidden());
        mockMvc.perform(put("/api/leave/settings").header("Authorization", token(sam))
                .contentType(MediaType.APPLICATION_JSON).content(json(settings)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.personalDays").value(5));
        assertNum(balance(mia, "PERSONAL").get("entitlement"), "5");
    }

    @Test
    void superAdminsManagePublicHolidays() throws Exception {
        Map<String, Object> songkran = Map.of("date", "2027-04-13", "name", "Songkran");
        mockMvc.perform(post("/api/leave/holidays").header("Authorization", token(mia))
                .contentType(MediaType.APPLICATION_JSON).content(json(songkran))).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/leave/holidays").header("Authorization", token(sam))
                .contentType(MediaType.APPLICATION_JSON).content(json(songkran))).andExpect(status().isCreated());
        mockMvc.perform(post("/api/leave/holidays").header("Authorization", token(sam))
                .contentType(MediaType.APPLICATION_JSON).content(json(songkran)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("13 Apr 2027 is already a public holiday."));
        mockMvc.perform(get("/api/leave/holidays?year=2027").header("Authorization", token(mia)))
                .andExpect(jsonPath("$[0].name").value("Songkran"));
    }

    // ---------------------------------------------------------------- employment details on users

    @Test
    void probationCantEndBeforeTheStartDate() throws Exception {
        Map<String, Object> update = new HashMap<>();
        update.put("name", "Ivy Intern");
        update.put("employmentType", "INTERN");
        update.put("startDate", "2026-06-01");
        update.put("probationEndDate", "2026-05-01");
        mockMvc.perform(put("/api/users/" + ivy.getId()).header("Authorization", token(sam))
                        .contentType(MediaType.APPLICATION_JSON).content(json(update)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Probation can't end before the start date."));

        update.put("probationEndDate", "2026-08-31");
        mockMvc.perform(put("/api/users/" + ivy.getId()).header("Authorization", token(sam))
                        .contentType(MediaType.APPLICATION_JSON).content(json(update)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.employmentType").value("INTERN"))
                .andExpect(jsonPath("$.probationEndDate").value("2026-08-31"));
    }
}
