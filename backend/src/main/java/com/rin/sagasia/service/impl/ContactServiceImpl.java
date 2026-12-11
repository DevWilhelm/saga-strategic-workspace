package com.rin.sagasia.service.impl;

import org.springframework.data.domain.PageRequest;
import com.rin.sagasia.repository.spec.ContactSpecifications;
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
import com.rin.sagasia.repository.OpportunityRepository;
import com.rin.sagasia.repository.UserRepository;
import com.rin.sagasia.security.OwnershipPolicy;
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
    private final OpportunityRepository opportunityRepository;

    @Override
    @Transactional
    public ContactResponse createContact(CreateContactRequest request, UserPrincipal principal) {
        User actor = requireActor(principal);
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
                .country(trimToNull(request.country()))
                .department(trimToNull(request.department()))
                .interviewDate(request.interviewDate())
                // Audit fields always come from the signed-in user; the request's values are ignored.
                .createdByUser(actor)
                .createdDate(LocalDate.now())
                .updatedByUser(actor)
                .updatedDate(LocalDate.now())
                .build();
        String stage = normalizeStage(request.stage());
        if (stage != null) {
            contact.setStage(stage);
        }

        if (request.companyId() != null) {
            Account company = accountRepository.findById(request.companyId())
                    .orElseThrow(() -> new ResourceNotFoundException("Company (Account) not found with id: " + request.companyId()));
            contact.setCompany(company);
        }

        // Members own what they create; Admins may give it to themselves or their team.
        User owner = request.ownerId() != null ? findOwner(request.ownerId())
                : (principal.getRole() == Role.MEMBER ? actor : null);
        OwnershipPolicy.require(OwnershipPolicy.canAssignOwner(principal, null, owner),
                "You can't give a contact to that owner.");
        contact.setOwner(owner);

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
        ContactSpecifications.Filter filter = new ContactSpecifications.Filter(
                q, companyId, stage, country, department, tier, relationshipStatus, status, ownerId, closed, followUp);
        // Filter, sort and page in SQL; the follow-up schedule filter is a subquery, not a query per contact.
        Page<Contact> page = contactRepository.findAll(
                ContactSpecifications.matching(filter, pageable.getSort(), LocalDate.now()),
                PageRequest.of(pageable.getPageNumber(), pageable.getPageSize()));
        return new PageImpl<>(toContactResponses(page.getContent()), pageable, page.getTotalElements());
    }


    @Override
    @Transactional(readOnly = true)
    public ContactLookupsResponse getContactLookups() {
        List<String> countries = accountRepository.findDistinctCountries().stream()
                .filter(c -> c != null && !c.isBlank())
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
        return toContactResponses(contactRepository.findByCompanyId(companyId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ContactResponse> getContactsByOwner(UUID ownerId) {
        return toContactResponses(contactRepository.findByOwnerId(ownerId));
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
    public ContactResponse updateContact(UUID id, UpdateContactRequest request, UserPrincipal principal) {
        Contact contact = contactRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Contact not found with id: " + id));
        User actor = requireActor(principal);
        OwnershipPolicy.require(OwnershipPolicy.canManage(principal, contact.getOwner()),
                "You can only edit contacts you or your team own.");
        User newOwner = request.ownerId() != null ? findOwner(request.ownerId()) : null;
        OwnershipPolicy.require(OwnershipPolicy.canAssignOwner(principal, contact.getOwner(), newOwner),
                "You can't give this contact to that owner.");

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
        String stage = normalizeStage(request.stage());
        if (stage != null) {
            contact.setStage(stage);
        }
        contact.setCountry(trimToNull(request.country()));
        contact.setDepartment(trimToNull(request.department()));
        contact.setInterviewDate(request.interviewDate());
        contact.setUpdatedDate(LocalDate.now());
        contact.setUpdatedByUser(actor);

        if (request.companyId() != null) {
            Account company = accountRepository.findById(request.companyId())
                    .orElseThrow(() -> new ResourceNotFoundException("Company (Account) not found with id: " + request.companyId()));
            contact.setCompany(company);
        } else {
            contact.setCompany(null);
        }

        contact.setOwner(newOwner);

        Contact updated = contactRepository.save(contact);
        return toContactResponse(updated);
    }

    @Override
    @Transactional
    public ContactResponse setContactClosed(UUID id, boolean closed, UserPrincipal principal) {
        Contact contact = contactRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Contact not found with id: " + id));
        User actor = requireActor(principal);
        OwnershipPolicy.require(OwnershipPolicy.canManage(principal, contact.getOwner()),
                "You can only close or reopen contacts you or your team own.");
        contact.setIsClosed(closed);
        contact.setUpdatedByUser(actor);
        contact.setUpdatedDate(LocalDate.now());
        return toContactResponse(contactRepository.save(contact));
    }

    @Override
    @Transactional
    public void deleteContact(UUID id, UserPrincipal principal) {
        Contact contact = contactRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Contact not found with id: " + id));

        OwnershipPolicy.require(OwnershipPolicy.canDeleteContact(principal, contact.getOwner()),
                principal != null && principal.getRole() == Role.MEMBER
                        ? "Members can't delete contacts."
                        : "Admins can only delete their own or their team's contacts.");

        // Explicit checks, so the user sees what blocks the delete instead of a database error.
        long deals = opportunityRepository.countByContactId(id);
        if (deals > 0) {
            throw new BusinessConflictException("id", contact.getName() + " is on " + plural(deals, "deal")
                    + ". Move or delete those deals first, or close the contact instead.");
        }
        long openFollowUps = followUpRepository.countByContactIdAndIsDoneFalse(id);
        if (openFollowUps > 0) {
            throw new BusinessConflictException("id", contact.getName() + " has " + plural(openFollowUps, "open follow-up")
                    + ". Complete or delete them first.");
        }
        long pastFollowUps = followUpRepository.countByContactId(id);
        if (pastFollowUps > 0) {
            throw new BusinessConflictException("id", contact.getName() + " has " + plural(pastFollowUps, "completed follow-up")
                    + " in their history. Close the contact instead, so the history is kept.");
        }
        List<FileEntity> linkedFiles = fileRepository.findByContactId(id);
        for (FileEntity f : linkedFiles) {
            f.setContact(null);
            fileRepository.save(f);
        }
        contactRepository.delete(contact);
    }

    private User requireActor(UserPrincipal principal) {
        if (principal == null) {
            throw new AccessDeniedException("Sign in to change contacts.");
        }
        return userRepository.findById(principal.getId())
                .orElseThrow(() -> new AccessDeniedException("Your account no longer exists."));
    }

    private User findOwner(UUID ownerId) {
        return userRepository.findById(ownerId)
                .orElseThrow(() -> new ResourceNotFoundException("Owner (User) not found with id: " + ownerId));
    }

    /** PRELIMINARY or INTERVIEWED in upper case, null when not given; anything else is a field error. */
    private static String normalizeStage(String stage) {
        if (stage == null || stage.isBlank()) {
            return null;
        }
        String upper = stage.trim().toUpperCase(java.util.Locale.ROOT);
        if (!upper.equals("PRELIMINARY") && !upper.equals("INTERVIEWED")) {
            throw new FieldValidationException("stage", "Stage must be PRELIMINARY or INTERVIEWED");
        }
        return upper;
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static String plural(long count, String noun) {
        return count + " " + noun + (count == 1 ? "" : "s");
    }

    /** A contact's own country, or its company's when it has none. */
    private static String countryOf(Contact c) {
        if (c.getCountry() != null && !c.getCountry().isBlank()) {
            return c.getCountry();
        }
        return c.getCompany() != null && c.getCompany().getCountry() != null ? c.getCompany().getCountry() : "";
    }

    private static String departmentOf(Contact c) {
        return c.getDepartment() != null ? c.getDepartment() : "";
    }

    private record FollowUpSummary(LocalDate nextDue, long count, LocalDate lastContacted, String nextAction) {
        static final FollowUpSummary NONE = new FollowUpSummary(null, 0, null, null);
    }

    private ContactResponse toContactResponse(Contact contact) {
        return toContactResponses(List.of(contact)).get(0);
    }

    /** Maps a page of contacts; each one's next due date comes from one grouped query for the page. */
    private List<ContactResponse> toContactResponses(List<Contact> contacts) {
        if (contacts.isEmpty()) {
            return List.of();
        }
        List<UUID> ids = contacts.stream().map(Contact::getId).toList();
        // The next open follow-up's action, so the "next action" text matches the next due date.
        Map<UUID, String> nextActions = new HashMap<>();
        for (FollowUp f : followUpRepository.findOpenDatedByContactIds(ids)) {
            nextActions.putIfAbsent(f.getContact().getId(), f.getAction());
        }
        Map<UUID, FollowUpSummary> summaries = new HashMap<>();
        for (Object[] row : followUpRepository.summarizeByContactIds(ids)) {
            UUID contactId = (UUID) row[0];
            summaries.put(contactId, new FollowUpSummary((LocalDate) row[1], ((Number) row[2]).longValue(),
                    (LocalDate) row[3], nextActions.get(contactId)));
        }
        return contacts.stream()
                .map(c -> toContactResponse(c, summaries.getOrDefault(c.getId(), FollowUpSummary.NONE)))
                .toList();
    }

    /** contactId -> earliest due date among that contact's open follow-ups. */
    private Map<UUID, LocalDate> nextDueDates(List<UUID> contactIds) {
        Map<UUID, LocalDate> result = new HashMap<>();
        if (contactIds.isEmpty()) {
            return result;
        }
        for (Object[] row : followUpRepository.findNextDueDateByContactIds(contactIds)) {
            result.put((UUID) row[0], (LocalDate) row[1]);
        }
        return result;
    }

    private ContactResponse toContactResponse(Contact contact, FollowUpSummary followUps) {
        User owner = contact.getOwner();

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
                followUps.nextDue(),
                contact.getStage(),
                contact.getCountry(),
                contact.getDepartment(),
                contact.getInterviewDate(),
                owner != null ? owner.getCode() : null,
                owner != null ? owner.getManagerId() : null,
                followUps.count(),
                followUps.lastContacted(),
                followUps.nextAction()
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
        Map<UUID, User> importOwners = new HashMap<>();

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
            if (effectiveOwnerId == null && principal != null && principal.getRole() == Role.MEMBER) {
                effectiveOwnerId = principal.getId();
            }
            if (effectiveOwnerId != null && principal != null) {
                User rowOwner = importOwners.computeIfAbsent(effectiveOwnerId, k -> userRepository.findById(k).orElse(null));
                if (rowOwner != null && !OwnershipPolicy.canAssignOwner(principal, null, rowOwner)) {
                    failedCount++;
                    errors.add(new ContactImportError(rowNum, "ownerId", principal.getRole() == Role.MEMBER
                            ? "Only an admin can assign other owners"
                            : "Admins can only assign themselves or their own team", null));
                    continue;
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
                CreateContactRequest req = row.withOwnerId(effectiveOwnerId);
                try {
                    createContact(req, principal);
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
        ContactSpecifications.Filter filter = new ContactSpecifications.Filter(
                q, companyId, stage, country, department, tier, relationshipStatus, status, ownerId, closed, followUp);
        LocalDate today = LocalDate.now();
        // Count first, so an over-limit export is refused before any rows are loaded.
        if (contactRepository.count(ContactSpecifications.matching(filter, Sort.unsorted(), today)) > 10000) {
            throw new FieldValidationException("export", "Export limit exceeded. Maximum 10,000 contacts can be exported at once. Please narrow your filters.");
        }
        String sortParam = (sort != null && !sort.isBlank()) ? sort : "updatedDate,desc";
        String[] sortParts = sortParam.split(",");
        Sort exportSort = Sort.by(
                sortParts.length > 1 && sortParts[1].trim().equalsIgnoreCase("desc") ? Sort.Direction.DESC : Sort.Direction.ASC,
                sortParts[0].trim());
        List<Contact> sorted = contactRepository.findAll(ContactSpecifications.matching(filter, exportSort, today));
        Map<UUID, LocalDate> exportNextDue = new HashMap<>();
        // Batches of 1,000 ids keep the IN (...) list within database limits.
        for (int i = 0; i < sorted.size(); i += 1000) {
            exportNextDue.putAll(nextDueDates(
                    sorted.subList(i, Math.min(i + 1000, sorted.size())).stream().map(Contact::getId).toList()));
        }

        if ("csv".equalsIgnoreCase(format)) {
            StringBuilder sb = new StringBuilder();
            sb.append('\uFEFF');
            sb.append("Name,Company,Stage,Country,Department,Target role,Persona category,Role keyword,Tier,LinkedIn search name,LinkedIn profile URL,Email,Phone,Target angle,Status,Next step,Owner username,Relationship status,Closed,Note,Remark,Next follow-up,Created date,Updated date\r\n");
            for (Contact c : sorted) {
                LocalDate nextDue = exportNextDue.get(c.getId());
                sb.append(escapeCsv(c.getName())).append(",");
                sb.append(escapeCsv(c.getCompany() != null ? c.getCompany().getName() : "")).append(",");
                sb.append(escapeCsv(c.getStage())).append(",");
                sb.append(escapeCsv(countryOf(c))).append(",");
                sb.append(escapeCsv(departmentOf(c))).append(",");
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
            LocalDate nextDue = exportNextDue.get(c.getId());
            rows.add(List.of(
                    c.getName() != null ? c.getName() : "",
                    c.getCompany() != null && c.getCompany().getName() != null ? c.getCompany().getName() : "",
                    c.getStage() != null ? c.getStage() : "",
                    countryOf(c),
                    departmentOf(c),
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
            sheetRows = ExcelHelper.readSpreadsheet(file.getInputStream(), file.getOriginalFilename(), 500);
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
                .filter(User::hasCrmAccess)   // leave-only users can't own imported contacts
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
            String interviewDateStr = getFieldVal(row, colIndexMap, "interviewdate", "dateinterviewed", "interviewed");

            UUID companyId = compName != null ? companyMap.get(compName.toLowerCase()) : null;
            UUID ownerId = ownerStr != null ? userMap.get(ownerStr.toLowerCase()) : null;

            Tier tier = parseTier(tierStr);
            ContactStatus status = parseContactStatus(statusStr);
            RelationshipStatus relationshipStatus = parseRelationshipStatus(relStatusStr);
            Boolean isClosed = parseBoolean(closedStr);
            LocalDate interviewDate = parseDate(interviewDateStr);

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
                    LocalDate.now(),
                    stage,
                    country,
                    department,
                    interviewDate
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

    /** ISO dates (2026-10-24) or day/month/year (24/10/2026); anything else is left empty. */
    private static LocalDate parseDate(String s) {
        if (s == null || s.isBlank()) return null;
        String v = s.trim();
        try {
            return LocalDate.parse(v.length() > 10 ? v.substring(0, 10) : v);
        } catch (java.time.format.DateTimeParseException ignored) {
            // fall through
        }
        try {
            return LocalDate.parse(v, java.time.format.DateTimeFormatter.ofPattern("d/M/uuuu"));
        } catch (java.time.format.DateTimeParseException ignored) {
            return null;
        }
    }

    private static Boolean parseBoolean(String s) {
        if (s == null || s.isBlank()) return false;
        String lower = s.trim().toLowerCase();
        return lower.equals("yes") || lower.equals("true") || lower.equals("1");
    }
}

