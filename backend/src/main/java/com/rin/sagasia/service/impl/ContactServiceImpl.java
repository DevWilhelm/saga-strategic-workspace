package com.rin.sagasia.service.impl;

import com.rin.sagasia.dto.ContactLookupsResponse;
import com.rin.sagasia.dto.ContactOptionResponse;
import com.rin.sagasia.dto.ContactResponse;
import com.rin.sagasia.dto.CreateContactRequest;
import com.rin.sagasia.dto.UpdateContactRequest;
import com.rin.sagasia.entity.Account;
import com.rin.sagasia.entity.Contact;
import com.rin.sagasia.entity.FileEntity;
import com.rin.sagasia.entity.FollowUp;
import com.rin.sagasia.entity.User;
import com.rin.sagasia.enums.ContactStatus;
import com.rin.sagasia.enums.RelationshipStatus;
import com.rin.sagasia.enums.Tier;
import com.rin.sagasia.exception.ResourceNotFoundException;
import com.rin.sagasia.repository.AccountRepository;
import com.rin.sagasia.repository.ContactRepository;
import com.rin.sagasia.repository.FileRepository;
import com.rin.sagasia.repository.FollowUpRepository;
import com.rin.sagasia.repository.UserRepository;
import com.rin.sagasia.service.ContactService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ContactServiceImpl implements ContactService {

    private final ContactRepository contactRepository;
    private final AccountRepository accountRepository;
    private final UserRepository userRepository;
    private final FollowUpRepository followUpRepository;
    private final FileRepository fileRepository;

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
        return getAllContacts(null, null, null, null, null, null, null, null, null, null, null, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ContactResponse> getAllContacts(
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
            Pageable pageable) {
        List<Contact> all = contactRepository.findAll();
        LocalDate today = LocalDate.now();
        String query = (q != null && !q.isBlank()) ? q.trim().toLowerCase() : null;

        List<Contact> filtered = all.stream()
                .filter(c -> {
                    if (companyId != null) {
                        if (c.getCompany() == null || !companyId.equals(c.getCompany().getId())) {
                            return false;
                        }
                    }

                    if (stage != null && !stage.isBlank()) {
                        if (c.getStage() == null || !c.getStage().equalsIgnoreCase(stage.trim())) {
                            return false;
                        }
                    }

                    if (country != null && !country.isBlank()) {
                        if (c.getCompany() == null || c.getCompany().getCountry() == null || !c.getCompany().getCountry().equalsIgnoreCase(country.trim())) {
                            return false;
                        }
                    }

                    if (department != null && !department.isBlank()) {
                        String dept = department.trim().toLowerCase();
                        boolean matchRole = c.getTargetRole() != null && c.getTargetRole().toLowerCase().contains(dept);
                        boolean matchPersona = c.getPersonaCategory() != null && c.getPersonaCategory().toLowerCase().contains(dept);
                        boolean matchKeyword = c.getRoleKeyword() != null && c.getRoleKeyword().toLowerCase().contains(dept);
                        if (!matchRole && !matchPersona && !matchKeyword) {
                            return false;
                        }
                    }

                    if (tier != null && c.getTier() != tier) {
                        return false;
                    }

                    if (relationshipStatus != null && c.getRelationshipStatus() != relationshipStatus) {
                        return false;
                    }

                    if (status != null && c.getStatus() != status) {
                        return false;
                    }

                    if (ownerId != null) {
                        if (c.getOwner() == null || !ownerId.equals(c.getOwner().getId())) {
                            return false;
                        }
                    }

                    if (closed != null && !closed.isBlank() && !"ALL".equalsIgnoreCase(closed.trim())) {
                        if ("OPEN".equalsIgnoreCase(closed.trim())) {
                            if (Boolean.TRUE.equals(c.getIsClosed())) {
                                return false;
                            }
                        } else if ("CLOSED".equalsIgnoreCase(closed.trim())) {
                            if (!Boolean.TRUE.equals(c.getIsClosed())) {
                                return false;
                            }
                        }
                    }

                    if (followUp != null && !followUp.isBlank() && !"ALL".equalsIgnoreCase(followUp.trim())) {
                        LocalDate nextDue = getNextFollowUpDate(c.getId());
                        switch (followUp.trim().toUpperCase()) {
                            case "OVERDUE" -> {
                                if (nextDue == null || !nextDue.isBefore(today)) return false;
                            }
                            case "DUE_THIS_WEEK" -> {
                                if (nextDue == null || nextDue.isBefore(today) || nextDue.isAfter(today.plusDays(7))) return false;
                            }
                            case "UPCOMING" -> {
                                if (nextDue == null || nextDue.isBefore(today)) return false;
                            }
                            case "NONE" -> {
                                if (nextDue != null) return false;
                            }
                        }
                    }

                    if (query != null) {
                        boolean matchName = c.getName() != null && c.getName().toLowerCase().contains(query);
                        boolean matchEmail = c.getEmail() != null && c.getEmail().toLowerCase().contains(query);
                        boolean matchPhone = c.getPhone() != null && c.getPhone().toLowerCase().contains(query);
                        boolean matchPhoneNo = c.getPhoneNo() != null && c.getPhoneNo().toLowerCase().contains(query);
                        boolean matchRole = c.getTargetRole() != null && c.getTargetRole().toLowerCase().contains(query);
                        boolean matchPersona = c.getPersonaCategory() != null && c.getPersonaCategory().toLowerCase().contains(query);
                        boolean matchKeyword = c.getRoleKeyword() != null && c.getRoleKeyword().toLowerCase().contains(query);
                        boolean matchLinkedin = c.getLinkedinSearchName() != null && c.getLinkedinSearchName().toLowerCase().contains(query);
                        boolean matchNote = c.getNote() != null && c.getNote().toLowerCase().contains(query);
                        boolean matchRemark = c.getRemark() != null && c.getRemark().toLowerCase().contains(query);
                        boolean matchCompany = c.getCompany() != null && c.getCompany().getName() != null && c.getCompany().getName().toLowerCase().contains(query);
                        if (!matchName && !matchEmail && !matchPhone && !matchPhoneNo && !matchRole && !matchPersona
                                && !matchKeyword && !matchLinkedin && !matchNote && !matchRemark && !matchCompany) {
                            return false;
                        }
                    }

                    return true;
                })
                .toList();

        List<Contact> sorted = new ArrayList<>(filtered);
        if (pageable.getSort().isSorted()) {
            Sort.Order order = pageable.getSort().iterator().next();
            Comparator<Contact> comp = switch (order.getProperty().toLowerCase()) {
                case "createddate", "createdat" -> Comparator.comparing(Contact::getCreatedDate, Comparator.nullsLast(Comparator.naturalOrder()));
                case "updateddate", "updatedat" -> Comparator.comparing(Contact::getUpdatedDate, Comparator.nullsLast(Comparator.naturalOrder()));
                case "tier" -> Comparator.comparing(c -> c.getTier() != null ? c.getTier().name() : "", String.CASE_INSENSITIVE_ORDER);
                case "relationshipstatus" -> Comparator.comparing(c -> c.getRelationshipStatus() != null ? c.getRelationshipStatus().name() : "", String.CASE_INSENSITIVE_ORDER);
                case "status" -> Comparator.comparing(c -> c.getStatus() != null ? c.getStatus().name() : "", String.CASE_INSENSITIVE_ORDER);
                case "stage" -> Comparator.comparing(c -> c.getStage() != null ? c.getStage() : "", String.CASE_INSENSITIVE_ORDER);
                case "companyname", "company" -> Comparator.comparing(c -> (c.getCompany() != null && c.getCompany().getName() != null) ? c.getCompany().getName() : "", String.CASE_INSENSITIVE_ORDER);
                default -> Comparator.comparing(c -> c.getName() != null ? c.getName() : "", String.CASE_INSENSITIVE_ORDER);
            };
            if (order.isDescending()) {
                comp = comp.reversed();
            }
            sorted.sort(comp);
        } else {
            sorted.sort(Comparator.comparing(Contact::getUpdatedDate, Comparator.nullsLast(Comparator.reverseOrder())));
        }

        int start = (int) pageable.getOffset();
        int end = Math.min(start + pageable.getPageSize(), sorted.size());
        List<ContactResponse> pageContent = (start <= end && start < sorted.size())
                ? sorted.subList(start, end).stream().map(this::toContactResponse).toList()
                : List.of();

        return new PageImpl<>(pageContent, pageable, sorted.size());
    }

    private LocalDate getNextFollowUpDate(UUID contactId) {
        List<FollowUp> followUps = followUpRepository.findByContactIdOrderByDueDateAsc(contactId);
        if (followUps.isEmpty()) return null;
        return followUps.stream()
                .filter(f -> !Boolean.TRUE.equals(f.getIsDone()))
                .filter(f -> f.getDueDate() != null)
                .map(FollowUp::getDueDate)
                .findFirst()
                .orElse(null);
    }

    @Override
    @Transactional(readOnly = true)
    public ContactLookupsResponse getContactLookups() {
        List<String> countries = accountRepository.findAll().stream()
                .map(Account::getCountry)
                .filter(c -> c != null && !c.isBlank())
                .distinct()
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .toList();
        if (countries.isEmpty()) {
            countries = List.of(
                    "Hong Kong",
                    "Indonesia",
                    "Myanmar",
                    "South Korea",
                    "Thailand",
                    "Vietnam"
            );
        }

        List<String> departments = List.of(
                "Executive Office",
                "Corporate Strategy & M&A",
                "Operations",
                "Regulatory Affairs & Compliance",
                "Corporate Development",
                "Finance & Accounting",
                "Procurement & Supply Chain",
                "Research & Development (R&D)",
                "Commercial & Sales",
                "Quality Assurance & Safety"
        );

        return new ContactLookupsResponse(countries, departments);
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
        List<FileEntity> linkedFiles = fileRepository.findByContactId(id);
        for (FileEntity f : linkedFiles) {
            f.setContact(null);
            fileRepository.save(f);
        }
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

