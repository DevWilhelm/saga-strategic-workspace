package com.rin.sagasia.controller;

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
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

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
    public ResponseEntity<ContactResponse> createContact(@Valid @RequestBody CreateContactRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(contactService.createContact(request));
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
            @Valid @RequestBody UpdateContactRequest request) {
        return ResponseEntity.ok(contactService.updateContact(id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @Operation(summary = "Delete contact", description = "Permanently deletes a contact by UUID. Admin role required.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "Contact deleted successfully"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden"),
            @ApiResponse(responseCode = "404", description = "Contact not found")
    })
    public ResponseEntity<Void> deleteContact(
            @Parameter(description = "Contact UUID", required = true)
            @PathVariable UUID id) {
        contactService.deleteContact(id);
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
            @Valid @RequestBody CreateFollowUpRequest request) {
        CreateFollowUpRequest effectiveRequest = (request.contactId() != null)
                ? request
                : request.withContactId(contactId);
        return ResponseEntity.status(HttpStatus.CREATED).body(followUpService.createFollowUp(effectiveRequest));
    }
}

