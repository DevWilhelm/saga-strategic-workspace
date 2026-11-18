package com.rin.sagasia.service;

import com.rin.sagasia.dto.ContactImportPayload;
import com.rin.sagasia.dto.ContactImportResponse;
import com.rin.sagasia.dto.ContactLookupsResponse;
import com.rin.sagasia.dto.ContactOptionResponse;
import com.rin.sagasia.dto.ContactResponse;
import com.rin.sagasia.dto.CreateContactRequest;
import com.rin.sagasia.dto.UpdateContactRequest;
import com.rin.sagasia.enums.ContactStatus;
import com.rin.sagasia.enums.RelationshipStatus;
import com.rin.sagasia.enums.Tier;
import com.rin.sagasia.security.UserPrincipal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

public interface ContactService {
    ContactResponse createContact(CreateContactRequest request, UserPrincipal principal);
    Page<ContactResponse> getAllContacts(Pageable pageable);
    Page<ContactResponse> getAllContacts(
            String q,
            UUID companyId,
            String stage,
            String country,
            String department,
            Tier tier,
            RelationshipStatus relationshipStatus,
            ContactStatus status,
            UUID ownerId,
            String closed,
            String followUp,
            Pageable pageable);
    ContactLookupsResponse getContactLookups();
    List<ContactResponse> getContactsByCompany(UUID companyId);
    List<ContactResponse> getContactsByOwner(UUID ownerId);
    List<ContactOptionResponse> getContactOptions();
    ContactResponse getContactById(UUID id);
    ContactResponse updateContact(UUID id, UpdateContactRequest request, UserPrincipal principal);
    void deleteContact(UUID id, UserPrincipal principal);
    ContactResponse setContactClosed(UUID id, boolean closed, UserPrincipal principal);
    ContactImportResponse importContacts(ContactImportPayload payload, UserPrincipal principal);
    ContactImportResponse importContactsFile(MultipartFile file, String mode, String duplicatePolicy, UserPrincipal principal);
    byte[] exportContacts(
            String q,
            UUID companyId,
            String stage,
            String country,
            String department,
            Tier tier,
            RelationshipStatus relationshipStatus,
            ContactStatus status,
            UUID ownerId,
            String closed,
            String followUp,
            String sort,
            String format,
            UserPrincipal principal);
}

