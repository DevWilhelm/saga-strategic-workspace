package com.rin.sagasia.service;

import com.rin.sagasia.dto.ContactOptionResponse;
import com.rin.sagasia.dto.ContactResponse;
import com.rin.sagasia.dto.CreateContactRequest;
import com.rin.sagasia.dto.UpdateContactRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.UUID;

public interface ContactService {
    ContactResponse createContact(CreateContactRequest request);
    Page<ContactResponse> getAllContacts(Pageable pageable);
    List<ContactResponse> getContactsByCompany(UUID companyId);
    List<ContactResponse> getContactsByOwner(UUID ownerId);
    List<ContactOptionResponse> getContactOptions();
    ContactResponse getContactById(UUID id);
    ContactResponse updateContact(UUID id, UpdateContactRequest request);
    void deleteContact(UUID id);
}

