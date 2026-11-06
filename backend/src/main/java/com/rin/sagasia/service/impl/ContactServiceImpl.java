package com.rin.sagasia.service.impl;

import com.rin.sagasia.dto.ContactOptionResponse;
import com.rin.sagasia.dto.ContactResponse;
import com.rin.sagasia.dto.CreateContactRequest;
import com.rin.sagasia.dto.UpdateContactRequest;
import com.rin.sagasia.entity.Account;
import com.rin.sagasia.entity.Contact;
import com.rin.sagasia.entity.FollowUp;
import com.rin.sagasia.entity.User;
import com.rin.sagasia.enums.ContactStatus;
import com.rin.sagasia.enums.RelationshipStatus;
import com.rin.sagasia.enums.Tier;
import com.rin.sagasia.exception.ResourceNotFoundException;
import com.rin.sagasia.repository.AccountRepository;
import com.rin.sagasia.repository.ContactRepository;
import com.rin.sagasia.repository.FollowUpRepository;
import com.rin.sagasia.repository.UserRepository;
import com.rin.sagasia.service.ContactService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ContactServiceImpl implements ContactService {

    private final ContactRepository contactRepository;
    private final AccountRepository accountRepository;
    private final UserRepository userRepository;
    private final FollowUpRepository followUpRepository;

    @Override
    @Transactional
    public ContactResponse createContact(CreateContactRequest request) {
        Contact contact = Contact.builder()
                .name(request.name().trim())
                .targetRole(request.targetRole())
                .personaCategory(request.personaCategory())
                .roleKeyword(request.roleKeyword())
                .tier(request.tier() != null ? request.tier() : Tier.TIER_2)
                .linkedinSearchName(request.linkedinSearchName())
                .linkedinProfileUrl(request.linkedinProfileUrl())
                .email(request.email())
                .phoneNo(request.getEffectivePhone())
                .targetAngle(request.targetAngle())
                .status(request.status() != null && request.status() != ContactStatus.TBD ? request.status() : ContactStatus.ACTIVE)
                .nextStep(request.nextStep())
                .note(request.note())
                .relationshipStatus(request.relationshipStatus() != null ? request.relationshipStatus() : RelationshipStatus.WARM)
                .isClosed(request.isClosed() != null ? request.isClosed() : false)
                .remark(request.remark())
                .createdDate(request.createdDate() != null ? request.createdDate() : LocalDate.now())
                .updatedDate(request.updatedDate() != null ? request.updatedDate() : LocalDate.now())
                .build();

        if (request.companyId() != null) {
            Account company = accountRepository.findById(request.companyId())
                    .orElseThrow(() -> new ResourceNotFoundException("Company (Account) not found with id: " + request.companyId()));
            contact.setCompany(company);
        }

        if (request.ownerId() != null) {
            User owner = userRepository.findById(request.ownerId())
                    .orElseThrow(() -> new ResourceNotFoundException("Owner (User) not found with id: " + request.ownerId()));
            contact.setOwner(owner);
        }

        if (request.createdBy() != null) {
            User createdBy = userRepository.findById(request.createdBy())
                    .orElseThrow(() -> new ResourceNotFoundException("CreatedBy (User) not found with id: " + request.createdBy()));
            contact.setCreatedByUser(createdBy);
        }

        if (request.updatedBy() != null) {
            User updatedBy = userRepository.findById(request.updatedBy())
                    .orElseThrow(() -> new ResourceNotFoundException("UpdatedBy (User) not found with id: " + request.updatedBy()));
            contact.setUpdatedByUser(updatedBy);
        }

        Contact saved = contactRepository.save(contact);
        return toContactResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ContactResponse> getAllContacts(Pageable pageable) {
        return contactRepository.findAll(pageable).map(this::toContactResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ContactResponse> getContactsByCompany(UUID companyId) {
        return contactRepository.findByCompanyId(companyId).stream().map(this::toContactResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ContactResponse> getContactsByOwner(UUID ownerId) {
        return contactRepository.findByOwnerId(ownerId).stream().map(this::toContactResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ContactOptionResponse> getContactOptions() {
        return contactRepository.findByIsClosedFalseOrderByNameAsc()
                .stream()
                .map(c -> new ContactOptionResponse(
                        c.getId().toString(),
                        c.getName(),
                        c.getCompany() != null ? c.getCompany().getId().toString() : null,
                        c.getCompany() != null ? c.getCompany().getName() : null,
                        c.getStage() != null ? c.getStage() : "INTERVIEWED",
                        c.getOwner() != null ? c.getOwner().getId().toString() : null,
                        (c.getOwner() != null && c.getOwner().getManagerId() != null) ? c.getOwner().getManagerId().toString() : null
                ))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ContactResponse getContactById(UUID id) {
        Contact contact = contactRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Contact not found with id: " + id));
        return toContactResponse(contact);
    }

    @Override
    @Transactional
    public ContactResponse updateContact(UUID id, UpdateContactRequest request) {
        Contact contact = contactRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Contact not found with id: " + id));

        contact.setName(request.name().trim());
        contact.setTargetRole(request.targetRole());
        contact.setPersonaCategory(request.personaCategory());
        contact.setRoleKeyword(request.roleKeyword());
        contact.setTier(request.tier());
        contact.setLinkedinSearchName(request.linkedinSearchName());
        contact.setLinkedinProfileUrl(request.linkedinProfileUrl());
        contact.setEmail(request.email());
        if (request.getEffectivePhone() != null) {
            contact.setPhoneNo(request.getEffectivePhone());
        }
        contact.setTargetAngle(request.targetAngle());
        if (request.status() != null) {
            contact.setStatus(request.status());
        }
        contact.setNextStep(request.nextStep());
        contact.setNote(request.note());
        contact.setRelationshipStatus(request.relationshipStatus());
        if (request.isClosed() != null) {
            contact.setIsClosed(request.isClosed());
        }
        contact.setRemark(request.remark());
        contact.setUpdatedDate(request.updatedDate() != null ? request.updatedDate() : LocalDate.now());

        if (request.companyId() != null) {
            Account company = accountRepository.findById(request.companyId())
                    .orElseThrow(() -> new ResourceNotFoundException("Company (Account) not found with id: " + request.companyId()));
            contact.setCompany(company);
        } else {
            contact.setCompany(null);
        }

        if (request.ownerId() != null) {
            User owner = userRepository.findById(request.ownerId())
                    .orElseThrow(() -> new ResourceNotFoundException("Owner (User) not found with id: " + request.ownerId()));
            contact.setOwner(owner);
        } else {
            contact.setOwner(null);
        }

        if (request.updatedBy() != null) {
            User updatedBy = userRepository.findById(request.updatedBy())
                    .orElseThrow(() -> new ResourceNotFoundException("UpdatedBy (User) not found with id: " + request.updatedBy()));
            contact.setUpdatedByUser(updatedBy);
        }

        Contact updated = contactRepository.save(contact);
        return toContactResponse(updated);
    }

    @Override
    @Transactional
    public void deleteContact(UUID id) {
        Contact contact = contactRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Contact not found with id: " + id));
        contactRepository.delete(contact);
    }

    private ContactResponse toContactResponse(Contact contact) {
        List<FollowUp> followUps = followUpRepository.findByContactIdOrderByDueDateAsc(contact.getId());
        LocalDate nextFollowUpDate = null;
        if (!followUps.isEmpty()) {
            nextFollowUpDate = followUps.stream()
                    .filter(f -> !Boolean.TRUE.equals(f.getIsDone()))
                    .filter(f -> f.getDueDate() != null)
                    .map(FollowUp::getDueDate)
                    .findFirst()
                    .orElse(null);
        }

        return new ContactResponse(
                contact.getId(),
                contact.getName(),
                contact.getCompany() != null ? contact.getCompany().getId() : null,
                contact.getCompany() != null ? contact.getCompany().getName() : null,
                contact.getTargetRole(),
                contact.getPersonaCategory(),
                contact.getRoleKeyword(),
                contact.getTier(),
                contact.getLinkedinSearchName(),
                contact.getLinkedinProfileUrl(),
                contact.getEmail(),
                contact.getPhoneNo(),
                contact.getPhoneNo(),
                contact.getTargetAngle(),
                contact.getStatus(),
                contact.getNextStep(),
                contact.getOwner() != null ? contact.getOwner().getId() : null,
                contact.getOwner() != null ? contact.getOwner().getName() : null,
                contact.getNote(),
                contact.getRelationshipStatus(),
                contact.getIsClosed(),
                contact.getRemark(),
                contact.getCreatedByUser() != null ? contact.getCreatedByUser().getId() : null,
                contact.getCreatedByUser() != null ? contact.getCreatedByUser().getName() : null,
                contact.getCreatedDate(),
                contact.getUpdatedByUser() != null ? contact.getUpdatedByUser().getId() : null,
                contact.getUpdatedByUser() != null ? contact.getUpdatedByUser().getName() : null,
                contact.getUpdatedDate(),
                contact.getCreatedAt(),
                contact.getUpdatedAt(),
                nextFollowUpDate
        );
    }
}

