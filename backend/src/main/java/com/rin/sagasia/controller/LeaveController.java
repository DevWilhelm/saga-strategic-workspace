package com.rin.sagasia.controller;

import com.rin.sagasia.dto.leave.*;
import com.rin.sagasia.security.UserPrincipal;
import com.rin.sagasia.service.LeaveService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Leave requests (SPEC.md, "Leave Requests"). Who may do what is checked in LeaveService. */
@RestController
@RequestMapping("/api/leave")
@RequiredArgsConstructor
@Tag(name = "Leave", description = "Apply for, approve and report on Personal, Annual and Sick Leave")
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("isAuthenticated()")
public class LeaveController {

    private final LeaveService leaveService;

    @GetMapping("/balances")
    @Operation(summary = "Leave balances", description = "Entitlement, taken, pending and remaining per type. Managers may pass the userId of someone in their team.")
    public ResponseEntity<LeaveBalanceResponse> getBalances(
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) UUID userId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(leaveService.getBalances(year, userId, principal));
    }

    @GetMapping("/requests")
    @Operation(summary = "List leave requests", description = "scope=mine (default), team or all (Super Admins); optional status and year.")
    public ResponseEntity<List<LeaveRequestResponse>> getRequests(
            @RequestParam(required = false) String scope,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Integer year,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(leaveService.getRequests(scope, status, year, principal));
    }

    @PostMapping("/requests/preview")
    @Operation(summary = "Preview a request", description = "Working days, balance after, warnings and errors, without saving.")
    public ResponseEntity<LeavePreviewResponse> preview(
            @RequestBody LeaveApplyRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(leaveService.preview(request, principal));
    }

    @PostMapping("/requests")
    @Operation(summary = "Apply for leave", description = "Personal and Annual Leave wait for approval; Sick Leave is recorded straight away.")
    public ResponseEntity<LeaveRequestResponse> apply(
            @RequestBody LeaveApplyRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(leaveService.apply(request, principal));
    }

    @PostMapping("/requests/{id}/approve")
    @Operation(summary = "Approve a request", description = "The person's manager or a Super Admin; the note is optional.")
    public ResponseEntity<LeaveRequestResponse> approve(
            @PathVariable UUID id,
            @RequestBody(required = false) LeaveDecisionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(leaveService.approve(id, request != null ? request.note() : null, principal));
    }

    @PostMapping("/requests/{id}/reject")
    @Operation(summary = "Reject a request", description = "The person's manager or a Super Admin; a reason is required.")
    public ResponseEntity<LeaveRequestResponse> reject(
            @PathVariable UUID id,
            @RequestBody(required = false) LeaveDecisionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(leaveService.reject(id, request != null ? request.note() : null, principal));
    }

    @PostMapping("/requests/{id}/cancel")
    @Operation(summary = "Cancel a request", description = "The person before their leave starts, or their manager or a Super Admin at any time.")
    public ResponseEntity<LeaveRequestResponse> cancel(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(leaveService.cancel(id, principal));
    }

    @GetMapping("/approvals/count")
    @Operation(summary = "Pending approvals", description = "How many pending requests the signed-in person can decide.")
    public ResponseEntity<LeaveCountResponse> countPending(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(leaveService.countPendingForApprover(principal));
    }

    @GetMapping("/calendar")
    @Operation(summary = "Team calendar", description = "Who is off between two dates (at most 62 days), without reasons.")
    public ResponseEntity<List<LeaveCalendarEntry>> getCalendar(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(leaveService.getCalendar(from, to, principal));
    }

    @GetMapping("/report")
    @Operation(summary = "Leave report", description = "Per person for a year. Super Admins only.")
    public ResponseEntity<List<LeaveReportRow>> getReport(
            @RequestParam(required = false) Integer year,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(leaveService.getReport(year, principal));
    }

    @GetMapping("/report/export")
    @Operation(summary = "Export the leave report", description = "format=xlsx (default) or csv. Super Admins only.")
    public ResponseEntity<byte[]> exportReport(
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false, defaultValue = "xlsx") String format,
            @AuthenticationPrincipal UserPrincipal principal) {
        byte[] data = leaveService.exportReport(year, format, principal);
        boolean csv = "csv".equalsIgnoreCase(format);
        String name = "leave-report-" + (year != null ? year : LocalDate.now().getYear()) + (csv ? ".csv" : ".xlsx");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(name).build().toString())
                .header(HttpHeaders.CONTENT_TYPE, csv
                        ? "text/csv; charset=utf-8"
                        : "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                .body(data);
    }

    @GetMapping("/settings")
    @Operation(summary = "Leave settings", description = "Entitlement days, notice and the Annual Leave wait.")
    public ResponseEntity<LeaveSettingsDto> getSettings() {
        return ResponseEntity.ok(leaveService.getSettings());
    }

    @PutMapping("/settings")
    @Operation(summary = "Change leave settings", description = "Super Admins only.")
    public ResponseEntity<LeaveSettingsDto> updateSettings(
            @RequestBody LeaveSettingsDto settings,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(leaveService.updateSettings(settings, principal));
    }

    @GetMapping("/holidays")
    @Operation(summary = "Public holidays", description = "For one year (default: this year).")
    public ResponseEntity<List<PublicHolidayResponse>> getHolidays(@RequestParam(required = false) Integer year) {
        return ResponseEntity.ok(leaveService.getHolidays(year));
    }

    @PostMapping("/holidays")
    @Operation(summary = "Add a public holiday", description = "Super Admins only.")
    public ResponseEntity<PublicHolidayResponse> createHoliday(
            @RequestBody PublicHolidayRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(leaveService.createHoliday(request, principal));
    }

    @PutMapping("/holidays/{id}")
    @Operation(summary = "Change a public holiday", description = "Super Admins only.")
    public ResponseEntity<PublicHolidayResponse> updateHoliday(
            @PathVariable UUID id,
            @RequestBody PublicHolidayRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(leaveService.updateHoliday(id, request, principal));
    }

    @DeleteMapping("/holidays/{id}")
    @Operation(summary = "Delete a public holiday", description = "Super Admins only.")
    public ResponseEntity<Void> deleteHoliday(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserPrincipal principal) {
        leaveService.deleteHoliday(id, principal);
        return ResponseEntity.noContent().build();
    }
}
