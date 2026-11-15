package com.rin.sagasia.controller;

import com.rin.sagasia.dto.AccountContactResponse;
import com.rin.sagasia.dto.AccountDealResponse;
import com.rin.sagasia.dto.AccountImportPayload;
import com.rin.sagasia.dto.AccountImportResponse;
import com.rin.sagasia.dto.AccountLookupsResponse;
import com.rin.sagasia.dto.AccountNoteResponse;
import com.rin.sagasia.dto.AccountResponse;
import com.rin.sagasia.dto.CreateAccountNoteRequest;
import com.rin.sagasia.dto.CreateAccountRequest;
import com.rin.sagasia.dto.UpdateAccountRequest;
import com.rin.sagasia.enums.AccountStatus;
import com.rin.sagasia.enums.DealSide;
import com.rin.sagasia.enums.Tier;
import com.rin.sagasia.security.UserPrincipal;
import com.rin.sagasia.service.AccountService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/accounts")
@RequiredArgsConstructor
@Tag(name = "Account Management", description = "CRUD operations for CRM accounts / companies")
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("hasAnyRole('MEMBER', 'ADMIN', 'SUPER_ADMIN')")
public class AccountController {

    private final AccountService accountService;

    @GetMapping("/lookups")
    @Operation(summary = "Get account lookups", description = "Returns reference metadata for account forms and filters.")
    public ResponseEntity<AccountLookupsResponse> getAccountLookups(
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(accountService.getAccountLookups(principal));
    }

    @GetMapping("/{id}/contacts")
    @Operation(summary = "Get contacts of an account", description = "Returns all contacts associated with the given account.")
    public ResponseEntity<List<AccountContactResponse>> getAccountContacts(
            @PathVariable UUID id) {
        return ResponseEntity.ok(accountService.getAccountContacts(id));
    }

    @GetMapping("/{id}/notes")
    @Operation(summary = "Get account history notes", description = "Returns historical activity notes for the given account.")
    public ResponseEntity<List<AccountNoteResponse>> getAccountNotes(
            @PathVariable UUID id) {
        return ResponseEntity.ok(accountService.getAccountNotes(id));
    }

    @PostMapping("/{id}/notes")
    @Operation(summary = "Add account history note", description = "Appends a new historical activity note to the given account.")
    public ResponseEntity<AccountNoteResponse> addAccountNote(
            @PathVariable UUID id,
            @Valid @RequestBody CreateAccountNoteRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(accountService.addAccountNote(id, request.text(), principal));
    }

    @GetMapping("/{id}/deals")
    @Operation(summary = "Get account deals", description = "Returns deals associated with the given account.")
    public ResponseEntity<List<AccountDealResponse>> getAccountDeals(
            @PathVariable UUID id) {
        return ResponseEntity.ok(accountService.getAccountDeals(id));
    }

    @PostMapping
    @Operation(summary = "Create account", description = "Creates a new CRM account/company record.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Account created successfully"),
            @ApiResponse(responseCode = "400", description = "Validation failed"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden")
    })
    public ResponseEntity<AccountResponse> createAccount(@Valid @RequestBody CreateAccountRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(accountService.createAccount(request));
    }

    @GetMapping
    @Operation(summary = "List accounts", description = "Returns a paginated list of accounts with optional search and filters.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Accounts retrieved successfully"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden")
    })
    public ResponseEntity<Page<AccountResponse>> getAllAccounts(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String stage,
            @RequestParam(required = false) String businessLine,
            @RequestParam(required = false) UUID businessLineId,
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(required = false) UUID subCategoryId,
            @RequestParam(required = false) UUID serviceId,
            @RequestParam(required = false) Tier tier,
            @RequestParam(required = false) DealSide dealSide,
            @RequestParam(required = false) UUID ownerId,
            @RequestParam(required = false) String country,
            @RequestParam(required = false) AccountStatus status,
            @Parameter(description = "Pagination parameters")
            @PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(accountService.getAllAccounts(
                q, stage, businessLine, businessLineId, categoryId, subCategoryId, serviceId, tier, dealSide, ownerId, country, status, pageable
        ));
    }

    @GetMapping("/by-owner/{ownerId}")
    @Operation(summary = "List accounts by owner", description = "Returns all accounts owned by a specific user.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Accounts retrieved successfully"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden")
    })
    public ResponseEntity<List<AccountResponse>> getAccountsByOwner(
            @Parameter(description = "Owner User UUID", required = true)
            @PathVariable UUID ownerId) {
        return ResponseEntity.ok(accountService.getAccountsByOwner(ownerId));
    }

    @GetMapping("/export")
    @Operation(summary = "Export accounts", description = "Exports accounts matching the current filters.")
    public ResponseEntity<byte[]> exportAccounts(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String stage,
            @RequestParam(required = false) String businessLine,
            @RequestParam(required = false) UUID businessLineId,
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(required = false) UUID subCategoryId,
            @RequestParam(required = false) UUID serviceId,
            @RequestParam(required = false) Tier tier,
            @RequestParam(required = false) DealSide dealSide,
            @RequestParam(required = false) UUID ownerId,
            @RequestParam(required = false) String country,
            @RequestParam(required = false) AccountStatus status,
            @RequestParam(required = false, defaultValue = "updatedDate,desc") String sort,
            @RequestParam(required = false, defaultValue = "xlsx") String format,
            @AuthenticationPrincipal UserPrincipal principal) {
        byte[] data = accountService.exportAccounts(
                q, stage, businessLine, businessLineId, categoryId, subCategoryId, serviceId, tier, dealSide, ownerId, country, status, sort, format, principal
        );
        boolean isCsv = "csv".equalsIgnoreCase(format);
        String ext = isCsv ? "csv" : "xlsx";
        String contentType = isCsv ? "text/csv; charset=utf-8" : "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
        String filename = "accounts-" + java.time.LocalDate.now() + "." + ext;
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .header(HttpHeaders.CONTENT_TYPE, contentType)
                .body(data);
    }

    @PostMapping("/import")
    @Operation(summary = "Import accounts", description = "Validates or commits a batch of account rows extracted from a spreadsheet upload.")
    public ResponseEntity<AccountImportResponse> importAccounts(
            @RequestBody AccountImportPayload payload,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(accountService.importAccounts(payload, principal));
    }

    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Import accounts from spreadsheet file", description = "Upload an Excel (.xlsx) or CSV spreadsheet file to validate or commit.")
    public ResponseEntity<AccountImportResponse> importAccountsFile(
            @RequestParam("file") MultipartFile file,
            @RequestParam(required = false, defaultValue = "COMMIT") String mode,
            @RequestParam(required = false, defaultValue = "SKIP") String duplicatePolicy,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(accountService.importAccountsFile(file, mode, duplicatePolicy, principal));
    }

    @PostMapping(value = "/import/file", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Import accounts from spreadsheet file", description = "Upload an Excel (.xlsx) or CSV spreadsheet file to validate or commit.")
    public ResponseEntity<AccountImportResponse> importAccountsFileDirect(
            @RequestParam("file") MultipartFile file,
            @RequestParam(required = false, defaultValue = "COMMIT") String mode,
            @RequestParam(required = false, defaultValue = "SKIP") String duplicatePolicy,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(accountService.importAccountsFile(file, mode, duplicatePolicy, principal));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get account by ID", description = "Retrieve a single account by UUID.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Account retrieved successfully"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden"),
            @ApiResponse(responseCode = "404", description = "Account not found")
    })
    public ResponseEntity<AccountResponse> getAccountById(
            @Parameter(description = "Account UUID", required = true)
            @PathVariable UUID id) {
        return ResponseEntity.ok(accountService.getAccountById(id));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update account", description = "Update an existing account.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Account updated successfully"),
            @ApiResponse(responseCode = "400", description = "Validation failed"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden"),
            @ApiResponse(responseCode = "404", description = "Account not found")
    })
    public ResponseEntity<AccountResponse> updateAccount(
            @Parameter(description = "Account UUID", required = true)
            @PathVariable UUID id,
            @Valid @RequestBody UpdateAccountRequest request) {
        return ResponseEntity.ok(accountService.updateAccount(id, request));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete account", description = "Permanently deletes an account by UUID.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "Account deleted successfully"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden"),
            @ApiResponse(responseCode = "404", description = "Account not found")
    })
    public ResponseEntity<Void> deleteAccount(
            @Parameter(description = "Account UUID", required = true)
            @PathVariable UUID id,
            @AuthenticationPrincipal UserPrincipal principal) {
        accountService.deleteAccount(id, principal);
        return ResponseEntity.noContent().build();
    }
}

