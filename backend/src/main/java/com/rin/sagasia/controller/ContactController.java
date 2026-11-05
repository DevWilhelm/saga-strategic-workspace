package com.rin.sagasia.controller;

import com.rin.sagasia.dto.ContactOptionResponse;
import com.rin.sagasia.dto.ContactResponse;
import com.rin.sagasia.dto.CreateContactRequest;
import com.rin.sagasia.dto.UpdateContactRequest;
import com.rin.sagasia.service.ContactService;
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

    @GetMapping("/options")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Get contact options", description = "Returns active open contacts for dropdowns.")
    public ResponseEntity<List<ContactOptionResponse>> getContactOptions() {
        return ResponseEntity.ok(contactService.getContactOptions());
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
            @Parameter(description = "Pagination parameters")
            @PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(contactService.getAllContacts(pageable));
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
    @Operation(summary = "Delete contact", description = "Permanently deletes a contact by UUID.")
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
}

