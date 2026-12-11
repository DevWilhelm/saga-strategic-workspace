package com.rin.sagasia.service;

import com.rin.sagasia.dto.leave.*;
import com.rin.sagasia.security.UserPrincipal;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Leave requests (SPEC.md, "Leave Requests"). */
public interface LeaveService {

    LeaveBalanceResponse getBalances(Integer year, UUID userId, UserPrincipal actor);

    /** scope: mine (default), team (people the actor can approve for), all (Super Admins). */
    List<LeaveRequestResponse> getRequests(String scope, String status, Integer year, UserPrincipal actor);

    LeavePreviewResponse preview(LeaveApplyRequest request, UserPrincipal actor);

    LeaveRequestResponse apply(LeaveApplyRequest request, UserPrincipal actor);

    LeaveRequestResponse approve(UUID id, String note, UserPrincipal actor);

    LeaveRequestResponse reject(UUID id, String note, UserPrincipal actor);

    LeaveRequestResponse cancel(UUID id, UserPrincipal actor);

    LeaveCountResponse countPendingForApprover(UserPrincipal actor);

    List<LeaveCalendarEntry> getCalendar(LocalDate from, LocalDate to, UserPrincipal actor);

    List<LeaveReportRow> getReport(Integer year, UserPrincipal actor);

    byte[] exportReport(Integer year, String format, UserPrincipal actor);

    LeaveSettingsDto getSettings();

    LeaveSettingsDto updateSettings(LeaveSettingsDto settings, UserPrincipal actor);

    List<PublicHolidayResponse> getHolidays(Integer year);

    PublicHolidayResponse createHoliday(PublicHolidayRequest request, UserPrincipal actor);

    PublicHolidayResponse updateHoliday(UUID id, PublicHolidayRequest request, UserPrincipal actor);

    void deleteHoliday(UUID id, UserPrincipal actor);
}
