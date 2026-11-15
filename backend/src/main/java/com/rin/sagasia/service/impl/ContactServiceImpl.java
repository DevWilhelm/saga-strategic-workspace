package com.rin.sagasia.service.impl;

import com.rin.sagasia.dto.ContactImportError;
import com.rin.sagasia.dto.ContactImportPayload;
import com.rin.sagasia.dto.ContactImportResponse;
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
import com.rin.sagasia.enums.Role;
import com.rin.sagasia.enums.Tier;
import com.rin.sagasia.exception.BusinessConflictException;
import com.rin.sagasia.exception.FieldValidationException;
import com.rin.sagasia.exception.ResourceNotFoundException;
import com.rin.sagasia.repository.AccountRepository;
import com.rin.sagasia.repository.ContactRepository;
import com.rin.sagasia.repository.FileRepository;
import com.rin.sagasia.repository.FollowUpRepository;
import com.rin.sagasia.repository.UserRepository;
import com.rin.sagasia.security.UserPrincipal;
import com.rin.sagasia.service.ContactService;
import com.rin.sagasia.util.ExcelHelper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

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
                .status(request.status() != null ? request.status() : ContactStatus.ACTIVE)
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
    public void deleteContact(UUID id, UserPrincipal principal) {
        Contact contact = contactRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Contact not found with id: " + id));

        // Permission check: only associated owner, admin, or systemadmin (super admin) can delete
        if (principal != null) {
            boolean isSuperAdmin = principal.getRole() == Role.SUPER_ADMIN;
            boolean isAdmin = principal.getRole() == Role.ADMIN;
            boolean isOwner = contact.getOwner() != null && principal.getId().equals(contact.getOwner().getId());

            if (!isSuperAdmin && !isAdmin && !isOwner) {
                throw new AccessDeniedException("You do not have permission to delete this contact. Only its associated owner, an admin, or a system admin can delete it.");
            }
        }

        // Guard: block if contact has open (undone) follow-ups
        long openFollowUps = followUpRepository.countByContactIdAndIsDoneFalse(id);
        if (openFollowUps > 0) {
            throw new BusinessConflictException("id", contact.getName() + " has open follow-ups. Complete or delete them first.");
        }
        List<FileEntity> linkedFiles = fileRepository.findByContactId(id);
        for (FileEntity f : linkedFiles) {
            f.setContact(null);
            fileRepository.save(f);
        }
        contactRepository.delete(contact);
    }

    @Override
    @Transactional
    public void deleteContact(UUID id) {
        deleteContact(id, null);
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

    @Override
    @Transactional
    public ContactImportResponse importContacts(ContactImportPayload payload, UserPrincipal principal) {
        if (payload == null || payload.contacts() == null) {
            return new ContactImportResponse("COMMIT", 0, 0, 0, 0, List.of());
        }
        if (payload.contacts().size() > 500) {
            throw new FieldValidationException("contacts", "Import limit exceeded. Maximum 500 contacts can be imported at once.");
        }
        String mode = payload.mode() != null ? payload.mode() : "COMMIT";
        boolean isCommit = "COMMIT".equalsIgnoreCase(mode);
        boolean skipDuplicates = !"ALLOW".equalsIgnoreCase(payload.duplicatePolicy());

        List<Contact> allExisting = contactRepository.findAll();
        Set<String> existingEmails = new HashSet<>();
        Set<String> existingNameAndCompany = new HashSet<>();
        for (Contact c : allExisting) {
            if (c.getEmail() != null && !c.getEmail().isBlank()) {
                existingEmails.add(c.getEmail().trim().toLowerCase());
            }
            if (c.getName() != null && !c.getName().isBlank()) {
                String compId = c.getCompany() != null ? c.getCompany().getId().toString() : "";
                existingNameAndCompany.add(c.getName().trim().toLowerCase() + "::" + compId);
            }
        }

        Set<String> seenBatchEmails = new HashSet<>();
        Set<String> seenBatchNameAndCompany = new HashSet<>();

        List<ContactImportError> errors = new ArrayList<>();
        int createdCount = 0;
        int skippedCount = 0;
        int failedCount = 0;

        for (int i = 0; i < payload.contacts().size(); i++) {
            CreateContactRequest row = payload.contacts().get(i);
            int rowNum = i + 2;

            if (row == null || row.name() == null || row.name().isBlank()) {
                failedCount++;
                errors.add(new ContactImportError(rowNum, "name", "Contact name is required", null));
                continue;
            }

            UUID effectiveOwnerId = row.ownerId();
            if (principal != null && principal.getRole() == Role.MEMBER) {
                if (effectiveOwnerId != null && !effectiveOwnerId.equals(principal.getId())) {
                    failedCount++;
                    errors.add(new ContactImportError(rowNum, "ownerId", "Only an admin can assign other owners", null));
                    continue;
                } else {
                    effectiveOwnerId = principal.getId();
                }
            }

            String emailNorm = (row.email() != null && !row.email().isBlank()) ? row.email().trim().toLowerCase() : null;
            String nameNorm = row.name().trim().toLowerCase();
            String compIdStr = row.companyId() != null ? row.companyId().toString() : "";
            String nameAndComp = nameNorm + "::" + compIdStr;

            boolean isDuplicate = false;
            if (emailNorm != null && (existingEmails.contains(emailNorm) || seenBatchEmails.contains(emailNorm))) {
                isDuplicate = true;
            }
            if (existingNameAndCompany.contains(nameAndComp) || seenBatchNameAndCompany.contains(nameAndComp)) {
                isDuplicate = true;
            }

            if (isDuplicate) {
                if (skipDuplicates) {
                    skippedCount++;
                    continue;
                }
            }

            if (emailNorm != null) {
                seenBatchEmails.add(emailNorm);
            }
            seenBatchNameAndCompany.add(nameAndComp);

            if (isCommit) {
                CreateContactRequest req = new CreateContactRequest(
                        row.name().trim(),
                        row.companyId(),
                        row.targetRole(),
                        row.personaCategory(),
                        row.roleKeyword(),
                        row.tier() != null ? row.tier() : Tier.TIER_2,
                        row.linkedinSearchName(),
                        row.linkedinProfileUrl(),
                        row.email(),
                        row.getEffectivePhone(),
                        row.targetAngle(),
                        row.status() != null ? row.status() : ContactStatus.ACTIVE,
                        row.nextStep(),
                        effectiveOwnerId,
                        row.note(),
                        row.relationshipStatus() != null ? row.relationshipStatus() : RelationshipStatus.WARM,
                        row.isClosed() != null ? row.isClosed() : false,
                        row.remark(),
                        principal != null ? principal.getId() : null,
                        LocalDate.now(),
                        principal != null ? principal.getId() : null,
                        LocalDate.now()
                );
                try {
                    createContact(req);
                    createdCount++;
                } catch (Exception ex) {
                    failedCount++;
                    errors.add(new ContactImportError(rowNum, "general", ex.getMessage(), null));
                }
            } else {
                createdCount++;
            }
        }

        return new ContactImportResponse(
                mode,
                payload.contacts().size(),
                createdCount,
                skippedCount,
                failedCount,
                errors
        );
    }

    private String escapeCsv(Object val) {
        if (val == null) return "";
        String s = String.valueOf(val);
        if (!s.isEmpty() && (s.startsWith("=") || s.startsWith("+") || s.startsWith("-") || s.startsWith("@"))) {
            s = "'" + s;
        }
        if (s.contains(",") || s.contains("\"") || s.contains("\n") || s.contains("\r")) {
            return "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] exportContacts(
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
            UserPrincipal principal) {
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

        if (filtered.size() > 10000) {
            throw new FieldValidationException("export", "Export limit exceeded. Maximum 10,000 contacts can be exported at once. Please narrow your filters.");
        }

        List<Contact> sorted = new ArrayList<>(filtered);
        String sortParam = (sort != null && !sort.isBlank()) ? sort : "updatedDate,desc";
        String[] sortParts = sortParam.split(",");
        String sortField = sortParts[0].trim().toLowerCase();
        boolean isDesc = sortParts.length > 1 && sortParts[1].trim().equalsIgnoreCase("desc");

        Comparator<Contact> comp = switch (sortField) {
            case "createddate", "createdat" -> Comparator.comparing(Contact::getCreatedDate, Comparator.nullsLast(Comparator.naturalOrder()));
            case "updateddate", "updatedat" -> Comparator.comparing(Contact::getUpdatedDate, Comparator.nullsLast(Comparator.naturalOrder()));
            case "tier" -> Comparator.comparing(c -> c.getTier() != null ? c.getTier().name() : "", String.CASE_INSENSITIVE_ORDER);
            case "relationshipstatus" -> Comparator.comparing(c -> c.getRelationshipStatus() != null ? c.getRelationshipStatus().name() : "", String.CASE_INSENSITIVE_ORDER);
            case "status" -> Comparator.comparing(c -> c.getStatus() != null ? c.getStatus().name() : "", String.CASE_INSENSITIVE_ORDER);
            case "stage" -> Comparator.comparing(c -> c.getStage() != null ? c.getStage() : "", String.CASE_INSENSITIVE_ORDER);
            case "companyname", "company" -> Comparator.comparing(c -> (c.getCompany() != null && c.getCompany().getName() != null) ? c.getCompany().getName() : "", String.CASE_INSENSITIVE_ORDER);
            default -> Comparator.comparing(c -> c.getName() != null ? c.getName() : "", String.CASE_INSENSITIVE_ORDER);
        };
        if (isDesc) {
            comp = comp.reversed();
        }
        sorted.sort(comp);

        if ("csv".equalsIgnoreCase(format)) {
            StringBuilder sb = new StringBuilder();
            sb.append('\uFEFF');
            sb.append("Name,Company,Stage,Country,Department,Target role,Persona category,Role keyword,Tier,LinkedIn search name,LinkedIn profile URL,Email,Phone,Target angle,Status,Next step,Owner username,Relationship status,Closed,Note,Remark,Next follow-up,Created date,Updated date\r\n");
            for (Contact c : sorted) {
                LocalDate nextDue = getNextFollowUpDate(c.getId());
                sb.append(escapeCsv(c.getName())).append(",");
                sb.append(escapeCsv(c.getCompany() != null ? c.getCompany().getName() : "")).append(",");
                sb.append(escapeCsv(c.getStage())).append(",");
                sb.append(escapeCsv(c.getCompany() != null ? c.getCompany().getCountry() : "")).append(",");
                sb.append(escapeCsv(c.getPersonaCategory() != null ? c.getPersonaCategory() : (c.getTargetRole() != null ? c.getTargetRole() : ""))).append(",");
                sb.append(escapeCsv(c.getTargetRole())).append(",");
                sb.append(escapeCsv(c.getPersonaCategory())).append(",");
                sb.append(escapeCsv(c.getRoleKeyword())).append(",");
                sb.append(escapeCsv(c.getTier() != null ? c.getTier().name() : "")).append(",");
                sb.append(escapeCsv(c.getLinkedinSearchName())).append(",");
                sb.append(escapeCsv(c.getLinkedinProfileUrl())).append(",");
                sb.append(escapeCsv(c.getEmail())).append(",");
                sb.append(escapeCsv(c.getEffectivePhone())).append(",");
                sb.append(escapeCsv(c.getTargetAngle())).append(",");
                sb.append(escapeCsv(c.getStatus() != null ? c.getStatus().name() : "")).append(",");
                sb.append(escapeCsv(c.getNextStep())).append(",");
                sb.append(escapeCsv(c.getOwner() != null ? (c.getOwner().getUsername() != null ? c.getOwner().getUsername() : c.getOwner().getName()) : "")).append(",");
                sb.append(escapeCsv(c.getRelationshipStatus() != null ? c.getRelationshipStatus().name() : "")).append(",");
                sb.append(escapeCsv(Boolean.TRUE.equals(c.getIsClosed()) ? "Yes" : "No")).append(",");
                sb.append(escapeCsv(c.getNote())).append(",");
                sb.append(escapeCsv(c.getRemark())).append(",");
                sb.append(escapeCsv(nextDue != null ? nextDue.toString() : "")).append(",");
                sb.append(escapeCsv(c.getCreatedDate())).append(",");
                sb.append(escapeCsv(c.getUpdatedDate())).append("\r\n");
            }
            return sb.toString().getBytes(StandardCharsets.UTF_8);
        }

        List<String> headers = List.of(
                "Name", "Company", "Stage", "Country", "Department", "Target role",
                "Persona category", "Role keyword", "Tier", "LinkedIn search name", "LinkedIn profile URL",
                "Email", "Phone", "Target angle", "Status", "Next step", "Owner username",
                "Relationship status", "Closed", "Note", "Remark", "Next follow-up", "Created date", "Updated date"
        );
        List<List<String>> rows = new ArrayList<>();
        for (Contact c : sorted) {
            LocalDate nextDue = getNextFollowUpDate(c.getId());
            rows.add(List.of(
                    c.getName() != null ? c.getName() : "",
                    c.getCompany() != null && c.getCompany().getName() != null ? c.getCompany().getName() : "",
                    c.getStage() != null ? c.getStage() : "",
                    c.getCompany() != null && c.getCompany().getCountry() != null ? c.getCompany().getCountry() : "",
                    c.getPersonaCategory() != null ? c.getPersonaCategory() : (c.getTargetRole() != null ? c.getTargetRole() : ""),
                    c.getTargetRole() != null ? c.getTargetRole() : "",
                    c.getPersonaCategory() != null ? c.getPersonaCategory() : "",
                    c.getRoleKeyword() != null ? c.getRoleKeyword() : "",
                    c.getTier() != null ? c.getTier().name() : "",
                    c.getLinkedinSearchName() != null ? c.getLinkedinSearchName() : "",
                    c.getLinkedinProfileUrl() != null ? c.getLinkedinProfileUrl() : "",
                    c.getEmail() != null ? c.getEmail() : "",
                    c.getEffectivePhone() != null ? c.getEffectivePhone() : "",
                    c.getTargetAngle() != null ? c.getTargetAngle() : "",
                    c.getStatus() != null ? c.getStatus().name() : "",
                    c.getNextStep() != null ? c.getNextStep() : "",
                    c.getOwner() != null ? (c.getOwner().getUsername() != null ? c.getOwner().getUsername() : c.getOwner().getName()) : "",
                    c.getRelationshipStatus() != null ? c.getRelationshipStatus().name() : "",
                    Boolean.TRUE.equals(c.getIsClosed()) ? "Yes" : "No",
                    c.getNote() != null ? c.getNote() : "",
                    c.getRemark() != null ? c.getRemark() : "",
                    nextDue != null ? nextDue.toString() : "",
                    c.getCreatedDate() != null ? c.getCreatedDate().toString() : "",
                    c.getUpdatedDate() != null ? c.getUpdatedDate().toString() : ""
            ));
        }
        try {
            return ExcelHelper.createXlsx("Contacts", headers, rows);
        } catch (Exception e) {
            throw new RuntimeException("Failed to generate Excel export: " + e.getMessage(), e);
        }
    }

    @Override
    @Transactional
    public ContactImportResponse importContactsFile(MultipartFile file, String mode, String duplicatePolicy, UserPrincipal principal) {
        if (file == null || file.isEmpty()) {
            return new ContactImportResponse(mode != null ? mode : "COMMIT", 0, 0, 0, 0, List.of());
        }
        List<List<String>> sheetRows;
        try {
            sheetRows = ExcelHelper.readSpreadsheet(file.getInputStream(), file.getOriginalFilename());
        } catch (Exception e) {
            throw new FieldValidationException("file", "Failed to parse spreadsheet file: " + e.getMessage());
        }
        if (sheetRows.isEmpty()) {
            return new ContactImportResponse(mode != null ? mode : "COMMIT", 0, 0, 0, 0, List.of());
        }

        List<String> headerRow = sheetRows.get(0);
        Map<String, Integer> colIndexMap = new HashMap<>();
        for (int i = 0; i < headerRow.size(); i++) {
            String h = headerRow.get(i);
            if (h != null) {
                String norm = h.toLowerCase().replace("*", "").replace(" ", "").replace("_", "").replace("-", "").replace("/", "").trim();
                colIndexMap.put(norm, i);
            }
        }

        Map<String, UUID> companyMap = accountRepository.findAll().stream()
                .filter(a -> a.getName() != null)
                .collect(Collectors.toMap(a -> a.getName().trim().toLowerCase(), Account::getId, (e, r) -> e));

        Map<String, UUID> userMap = userRepository.findAll().stream()
                .collect(Collectors.toMap(
                        u -> (u.getUsername() != null ? u.getUsername().trim().toLowerCase() : u.getName().trim().toLowerCase()),
                        User::getId,
                        (e, r) -> e
                ));

        List<CreateContactRequest> contacts = new ArrayList<>();
        for (int r = 1; r < sheetRows.size(); r++) {
            List<String> row = sheetRows.get(r);
            if (row.stream().allMatch(s -> s == null || s.trim().isEmpty())) {
                continue;
            }

            String name = getFieldVal(row, colIndexMap, "name", "contactname", "fullname", "contact_name", "executive");
            String compName = getFieldVal(row, colIndexMap, "company", "companyname", "account", "accountname", "organization");
            String stage = getFieldVal(row, colIndexMap, "stage", "contactstage", "lifecyclestage");
            String country = getFieldVal(row, colIndexMap, "country", "region", "nation", "location");
            String department = getFieldVal(row, colIndexMap, "department", "dept", "division", "unit");
            String targetRole = getFieldVal(row, colIndexMap, "targetrole", "role", "title", "jobtitle");
            String personaCategory = getFieldVal(row, colIndexMap, "personacategory", "persona", "category");
            String roleKeyword = getFieldVal(row, colIndexMap, "rolekeyword", "keyword");
            String tierStr = getFieldVal(row, colIndexMap, "tier", "priority", "prioritytier", "contacttier");
            String linkedinSearchName = getFieldVal(row, colIndexMap, "linkedinsearchname", "linkedinname", "linkedinhandle");
            String linkedinProfileUrl = getFieldVal(row, colIndexMap, "linkedinprofileurl", "linkedin", "linkedinurl");
            String email = getFieldVal(row, colIndexMap, "email", "emailaddress", "mail");
            String phoneNo = getFieldVal(row, colIndexMap, "phone", "phoneno", "phonenumber", "telephone", "mobile");
            String targetAngle = getFieldVal(row, colIndexMap, "targetangle", "angle", "hook", "thesis");
            String statusStr = getFieldVal(row, colIndexMap, "status", "contactstatus", "recordstatus");
            String nextStep = getFieldVal(row, colIndexMap, "nextstep", "actionobjective");
            String ownerStr = getFieldVal(row, colIndexMap, "ownerusername", "owner", "assignedto", "leadowner");
            String relStatusStr = getFieldVal(row, colIndexMap, "relationshipstatus", "relationship");
            String closedStr = getFieldVal(row, colIndexMap, "closed", "isclosed", "archived");
            String note = getFieldVal(row, colIndexMap, "note", "notes", "profilenote");
            String remark = getFieldVal(row, colIndexMap, "remark", "remarks", "internalremarks");

            UUID companyId = compName != null ? companyMap.get(compName.toLowerCase()) : null;
            UUID ownerId = ownerStr != null ? userMap.get(ownerStr.toLowerCase()) : null;

            Tier tier = parseTier(tierStr);
            ContactStatus status = parseContactStatus(statusStr);
            RelationshipStatus relationshipStatus = parseRelationshipStatus(relStatusStr);
            Boolean isClosed = parseBoolean(closedStr);

            contacts.add(new CreateContactRequest(
                    name,
                    companyId,
                    targetRole,
                    personaCategory,
                    roleKeyword,
                    tier,
                    linkedinSearchName,
                    linkedinProfileUrl,
                    email,
                    phoneNo,
                    targetAngle,
                    status,
                    nextStep,
                    ownerId,
                    note,
                    relationshipStatus,
                    isClosed,
                    remark,
                    principal != null ? principal.getId() : null,
                    LocalDate.now(),
                    principal != null ? principal.getId() : null,
                    LocalDate.now()
            ));
        }

        return importContacts(new ContactImportPayload(mode, duplicatePolicy, contacts), principal);
    }

    private static String getFieldVal(List<String> row, Map<String, Integer> colMap, String... aliases) {
        for (String alias : aliases) {
            String norm = alias.toLowerCase().replace("*", "").replace(" ", "").replace("_", "").replace("-", "").replace("/", "").trim();
            Integer idx = colMap.get(norm);
            if (idx != null && idx >= 0 && idx < row.size()) {
                String val = row.get(idx);
                if (val != null && !val.trim().isEmpty()) {
                    return val.trim();
                }
            }
        }
        return null;
    }

    private static Tier parseTier(String s) {
        if (s == null || s.isBlank()) return Tier.TIER_2;
        String lower = s.trim().toLowerCase();
        if (lower.contains("1") || lower.contains("tier 1") || lower.contains("tier_1")) return Tier.TIER_1;
        if (lower.contains("2") || lower.contains("tier 2") || lower.contains("tier_2")) return Tier.TIER_2;
        if (lower.contains("3") || lower.contains("tier 3") || lower.contains("tier_3")) return Tier.TIER_3;
        return Tier.TIER_2;
    }

    private static ContactStatus parseContactStatus(String s) {
        if (s == null || s.isBlank()) return ContactStatus.ACTIVE;
        String lower = s.trim().toLowerCase();
        if (lower.contains("inactive")) return ContactStatus.INACTIVE;
        return ContactStatus.ACTIVE;
    }

    private static RelationshipStatus parseRelationshipStatus(String s) {
        if (s == null || s.isBlank()) return RelationshipStatus.WARM;
        String lower = s.trim().toLowerCase();
        if (lower.contains("hot")) return RelationshipStatus.HOT;
        if (lower.contains("cold")) return RelationshipStatus.COLD;
        return RelationshipStatus.WARM;
    }

    private static Boolean parseBoolean(String s) {
        if (s == null || s.isBlank()) return false;
        String lower = s.trim().toLowerCase();
        return lower.equals("yes") || lower.equals("true") || lower.equals("1");
    }
}

