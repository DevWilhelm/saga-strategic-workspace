package com.rin.sagasia.controller;

import com.rin.sagasia.dto.ContactClosedRequest;
import com.rin.sagasia.dto.ContactImportPayload;
import com.rin.sagasia.dto.ContactImportResponse;
import com.rin.sagasia.dto.ContactLookupsResponse;
import com.rin.sagasia.dto.ContactOptionResponse;
import com.rin.sagasia.dto.ContactResponse;
import com.rin.sagasia.dto.CreateContactRequest;
import com.rin.sagasia.dto.CreateFollowUpRequest;
import com.rin.sagasia.dto.FollowUpResponse;
import com.rin.sagasia.dto.UpdateContactRequest;
import com.rin.sagasia.enums.ContactStatus;
import com.rin.sagasia.enums.RelationshipStatus;
import com.rin.sagasia.enums.Tier;
import com.rin.sagasia.security.UserPrincipal;
import com.rin.sagasia.service.ContactService;
import com.rin.sagasia.service.FollowUpService;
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
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/contacts")
@RequiredArgsConstructor
@Tag(name = "Contact Management", description = "CRUD operations for CRM business contacts")
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("hasAnyRole('MEMBER', 'ADMIN', 'SUPER_ADMIN')")
public class ContactController {

    private final ContactService contactService;
    private final FollowUpService followUpService;

    @GetMapping("/options")
    @Operation(summary = "Get contact options", description = "Returns active open contacts for dropdowns.")
    public ResponseEntity<List<ContactOptionResponse>> getContactOptions() {
        return ResponseEntity.ok(contactService.getContactOptions());
    }

    @GetMapping("/lookups")
    @Operation(summary = "Get contact lookups", description = "Returns distinct countries and departments for contact filters.")
    public ResponseEntity<ContactLookupsResponse> getContactLookups() {
        return ResponseEntity.ok(contactService.getContactLookups());
    }

    @PostMapping
    @Operation(summary = "Create contact", description = "Creates a new contact record.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Contact created successfully"),
            @ApiResponse(responseCode = "400", description = "Validation failed"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden")
    })
    public ResponseEntity<ContactResponse> createContact(@Valid @RequestBody CreateContactRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(contactService.createContact(request, principal));
    }

    @GetMapping
    @Operation(summary = "List contacts", description = "Returns a paginated list of all contacts.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Contacts retrieved successfully"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden")
    })
    public ResponseEntity<Page<ContactResponse>> getAllContacts(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) UUID companyId,
            @RequestParam(required = false) String stage,
            @RequestParam(required = false) String country,
            @RequestParam(required = false) String department,
            @RequestParam(required = false) Tier tier,
            @RequestParam(required = false) RelationshipStatus relationshipStatus,
            @RequestParam(required = false) ContactStatus status,
            @RequestParam(required = false) UUID ownerId,
            @RequestParam(required = false) String closed,
            @RequestParam(required = false) String followUp,
            @Parameter(description = "Pagination parameters")
            @PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(contactService.getAllContacts(
                q, companyId, stage, country, department, tier, relationshipStatus, status, ownerId, closed, followUp, pageable
        ));
    }

    @GetMapping("/by-company/{companyId}")
    @Operation(summary = "List contacts by company", description = "Returns all contacts belonging to an account / company.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Contacts retrieved successfully"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden")
    })
    public ResponseEntity<List<ContactResponse>> getContactsByCompany(
            @Parameter(description = "Account / Company UUID", required = true)
            @PathVariable UUID companyId) {
        return ResponseEntity.ok(contactService.getContactsByCompany(companyId));
    }

    @GetMapping("/by-owner/{ownerId}")
    @Operation(summary = "List contacts by owner", description = "Returns all contacts owned by a user.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Contacts retrieved successfully"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden")
    })
    public ResponseEntity<List<ContactResponse>> getContactsByOwner(
            @Parameter(description = "Owner User UUID", required = true)
            @PathVariable UUID ownerId) {
        return ResponseEntity.ok(contactService.getContactsByOwner(ownerId));
    }

    @GetMapping("/export")
    @Operation(summary = "Export contacts", description = "Exports contacts matching the current filters.")
    public ResponseEntity<byte[]> exportContacts(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) UUID companyId,
            @RequestParam(required = false) String stage,
            @RequestParam(required = false) String country,
            @RequestParam(required = false) String department,
            @RequestParam(required = false) Tier tier,
            @RequestParam(required = false) RelationshipStatus relationshipStatus,
            @RequestParam(required = false) ContactStatus status,
            @RequestParam(required = false) UUID ownerId,
            @RequestParam(required = false) String closed,
            @RequestParam(required = false) String followUp,
            @RequestParam(required = false, defaultValue = "updatedDate,desc") String sort,
            @RequestParam(required = false, defaultValue = "xlsx") String format,
            @AuthenticationPrincipal UserPrincipal principal) {
        byte[] data = contactService.exportContacts(
                q, companyId, stage, country, department, tier, relationshipStatus, status, ownerId, closed, followUp, sort, format, principal
        );
        boolean isCsv = "csv".equalsIgnoreCase(format);
        String ext = isCsv ? "csv" : "xlsx";
        String contentType = isCsv ? "text/csv; charset=utf-8" : "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
        String filename = "contacts-" + java.time.LocalDate.now() + "." + ext;
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .header(HttpHeaders.CONTENT_TYPE, contentType)
                .body(data);
    }

    @PostMapping("/import")
    @Operation(summary = "Import contacts", description = "Validate or commit a batch of contacts from a spreadsheet.")
    public ResponseEntity<ContactImportResponse> importContacts(
            @RequestBody ContactImportPayload payload,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(contactService.importContacts(payload, principal));
    }

    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Import contacts from spreadsheet file", description = "Upload an Excel (.xlsx) or CSV spreadsheet file to validate or commit.")
    public ResponseEntity<ContactImportResponse> importContactsFile(
            @RequestParam("file") MultipartFile file,
            @RequestParam(required = false, defaultValue = "COMMIT") String mode,
            @RequestParam(required = false, defaultValue = "SKIP") String duplicatePolicy,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(contactService.importContactsFile(file, mode, duplicatePolicy, principal));
    }

    @PostMapping(value = "/import/file", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Import contacts from spreadsheet file", description = "Upload an Excel (.xlsx) or CSV spreadsheet file to validate or commit.")
    public ResponseEntity<ContactImportResponse> importContactsFileDirect(
            @RequestParam("file") MultipartFile file,
            @RequestParam(required = false, defaultValue = "COMMIT") String mode,
            @RequestParam(required = false, defaultValue = "SKIP") String duplicatePolicy,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(contactService.importContactsFile(file, mode, duplicatePolicy, principal));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get contact by ID", description = "Retrieve a single contact by UUID.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Contact retrieved successfully"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden"),
            @ApiResponse(responseCode = "404", description = "Contact not found")
    })
    public ResponseEntity<ContactResponse> getContactById(
            @Parameter(description = "Contact UUID", required = true)
            @PathVariable UUID id) {
        return ResponseEntity.ok(contactService.getContactById(id));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update contact", description = "Update an existing contact.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Contact updated successfully"),
            @ApiResponse(responseCode = "400", description = "Validation failed"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden"),
            @ApiResponse(responseCode = "404", description = "Contact not found")
    })
    public ResponseEntity<ContactResponse> updateContact(
            @Parameter(description = "Contact UUID", required = true)
            @PathVariable UUID id,
            @Valid @RequestBody UpdateContactRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(contactService.updateContact(id, request, principal));
    }

    @PatchMapping("/{id}/closed")
    @Operation(summary = "Close or reopen contact", description = "Sets whether a contact is closed. Same permission as editing the contact.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Contact closed or reopened"),
            @ApiResponse(responseCode = "400", description = "Validation failed"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden"),
            @ApiResponse(responseCode = "404", description = "Contact not found")
    })
    public ResponseEntity<ContactResponse> setContactClosed(
            @Parameter(description = "Contact UUID", required = true)
            @PathVariable UUID id,
            @Valid @RequestBody ContactClosedRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(contactService.setContactClosed(id, request.isClosed(), principal));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete contact", description = "Permanently deletes a contact by UUID.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "Contact deleted successfully"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden"),
            @ApiResponse(responseCode = "404", description = "Contact not found")
    })
    public ResponseEntity<Void> deleteContact(
            @Parameter(description = "Contact UUID", required = true)
            @PathVariable UUID id,
            @AuthenticationPrincipal UserPrincipal principal) {
        contactService.deleteContact(id, principal);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{contactId}/follow-ups")
    @Operation(summary = "List follow-ups for contact", description = "Returns all follow-up records associated with a contact.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Follow-ups retrieved successfully"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden")
    })
    public ResponseEntity<List<FollowUpResponse>> getContactFollowUps(
            @Parameter(description = "Contact UUID", required = true)
            @PathVariable UUID contactId) {
        return ResponseEntity.ok(followUpService.getFollowUpsByContact(contactId));
    }

    @PostMapping("/{contactId}/follow-ups")
    @Operation(summary = "Create follow-up for contact", description = "Creates a new follow-up activity record for the specified contact.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Follow-up created successfully"),
            @ApiResponse(responseCode = "400", description = "Validation failed"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden"),
            @ApiResponse(responseCode = "404", description = "Contact not found")
    })
    public ResponseEntity<FollowUpResponse> createContactFollowUp(
            @Parameter(description = "Contact UUID", required = true)
            @PathVariable UUID contactId,
            @Valid @RequestBody CreateFollowUpRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        // The contact in the path wins, so the permission check is on the contact the URL names.
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(followUpService.createFollowUp(request.withContactId(contactId), principal));
    }
}

