package com.rin.sagasia.service.impl;

import org.springframework.data.domain.PageRequest;
import com.rin.sagasia.dto.BusinessLineOptionResponse;
import com.rin.sagasia.repository.spec.AccountSpecifications;
import com.rin.sagasia.dto.AccountContactResponse;
import com.rin.sagasia.dto.AccountDealResponse;
import com.rin.sagasia.dto.AccountImportPayload;
import com.rin.sagasia.dto.AccountImportResponse;
import com.rin.sagasia.dto.AccountImportRowPayload;
import com.rin.sagasia.dto.AccountImportRowResult;
import com.rin.sagasia.dto.AccountLookupsResponse;
import com.rin.sagasia.dto.AccountNoteResponse;
import com.rin.sagasia.dto.AccountResponse;
import com.rin.sagasia.dto.ContactLookupsResponse;
import com.rin.sagasia.dto.CreateAccountNoteRequest;
import com.rin.sagasia.dto.CreateAccountRequest;
import com.rin.sagasia.dto.FieldValidationError;
import com.rin.sagasia.dto.LookupOptionResponse;
import com.rin.sagasia.dto.NextActionInfo;
import com.rin.sagasia.dto.SubCategoryOptionResponse;
import com.rin.sagasia.dto.UpdateAccountRequest;
import com.rin.sagasia.entity.Account;
import com.rin.sagasia.entity.AccountNote;
import com.rin.sagasia.entity.BusinessLine;
import com.rin.sagasia.entity.Category;
import com.rin.sagasia.entity.Contact;
import com.rin.sagasia.entity.FileEntity;
import com.rin.sagasia.entity.FollowUp;
import com.rin.sagasia.entity.Service;
import com.rin.sagasia.entity.SubCategory;
import com.rin.sagasia.entity.User;
import com.rin.sagasia.enums.AccountStatus;
import com.rin.sagasia.enums.CommonStatus;
import com.rin.sagasia.enums.DealSide;
import com.rin.sagasia.enums.Role;
import com.rin.sagasia.enums.Tier;
import com.rin.sagasia.enums.UserStatus;
import com.rin.sagasia.exception.BusinessConflictException;
import com.rin.sagasia.exception.FieldValidationException;
import com.rin.sagasia.exception.ResourceNotFoundException;
import com.rin.sagasia.repository.AccountNoteRepository;
import com.rin.sagasia.repository.AccountRepository;
import com.rin.sagasia.repository.BusinessLineRepository;
import com.rin.sagasia.repository.CategoryRepository;
import com.rin.sagasia.repository.ContactRepository;
import com.rin.sagasia.repository.FileRepository;
import com.rin.sagasia.repository.FollowUpRepository;
import com.rin.sagasia.repository.OpportunityRepository;
import com.rin.sagasia.repository.ServiceRepository;
import com.rin.sagasia.repository.SubCategoryRepository;
import com.rin.sagasia.repository.UserRepository;
import com.rin.sagasia.security.OwnershipPolicy;
import com.rin.sagasia.security.UserPrincipal;
import com.rin.sagasia.service.AccountService;
import com.rin.sagasia.util.ExcelHelper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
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
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@org.springframework.stereotype.Service
@RequiredArgsConstructor
public class AccountServiceImpl implements AccountService {

    private final AccountRepository accountRepository;
    private final CategoryRepository categoryRepository;
    private final SubCategoryRepository subCategoryRepository;
    private final ServiceRepository serviceRepository;
    private final UserRepository userRepository;
    private final ContactRepository contactRepository;
    private final FollowUpRepository followUpRepository;
    private final AccountNoteRepository accountNoteRepository;
    private final OpportunityRepository opportunityRepository;
    private final BusinessLineRepository businessLineRepository;
    private final FileRepository fileRepository;

    @Override
    @Transactional
    public AccountResponse createAccount(CreateAccountRequest request, UserPrincipal principal) {
        User actor = requireActor(principal);
        Account account = Account.builder()
                .name(request.name().trim())
                .businessLine(request.businessLine())
                .country(request.country())
                .websiteUrl(request.websiteUrl())
                .tier(request.tier())
                .status(request.status() != null ? request.status() : AccountStatus.ACTIVE)
                .dealSide(request.dealSide())
                .sourceRef(request.sourceRef())
                .contactMapping(request.contactMapping())
                .fundInfo(request.fundInfo())
                .note(request.note())
                // Audit fields always come from the signed-in user; the request's values are ignored.
                .createdByUser(actor)
                .createdDate(LocalDate.now())
                .updatedByUser(actor)
                .updatedDate(LocalDate.now())
                .build();

        applyBusinessLine(account, request.businessLineId(), request.businessLine(), request.dealSide());
        applyStage(account, request.stage());

        if (request.categoryId() != null) {
            Category category = categoryRepository.findById(request.categoryId())
                    .orElseThrow(() -> new ResourceNotFoundException("Category not found with id: " + request.categoryId()));
            account.setCategory(category);
        }

        if (request.subCategoryId() != null) {
            SubCategory subCategory = subCategoryRepository.findById(request.subCategoryId())
                    .orElseThrow(() -> new ResourceNotFoundException("SubCategory not found with id: " + request.subCategoryId()));
            account.setSubCategory(subCategory);
        }

        if (request.serviceId() != null) {
            Service service = serviceRepository.findById(request.serviceId())
                    .orElseThrow(() -> new ResourceNotFoundException("Service not found with id: " + request.serviceId()));
            account.setService(service);
        }

        // Members own what they create; Admins may give it to themselves or their team.
        User owner = request.ownerId() != null ? findOwner(request.ownerId())
                : (principal.getRole() == Role.MEMBER ? actor : null);
        OwnershipPolicy.require(OwnershipPolicy.canAssignOwner(principal, null, owner),
                "You can't give an account to that owner.");
        account.setOwner(owner);

        Account saved = accountRepository.save(account);
        return toAccountResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AccountResponse> getAllAccounts(Pageable pageable) {
        return getAllAccounts(null, null, null, null, null, null, null, null, null, null, null, null, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AccountResponse> getAllAccounts(
            String q,
            String stage,
            String businessLine,
            UUID businessLineId,
            UUID categoryId,
            UUID subCategoryId,
            UUID serviceId,
            Tier tier,
            DealSide dealSide,
            UUID ownerId,
            String country,
            AccountStatus status,
            Pageable pageable) {
        AccountSpecifications.Filter filter = new AccountSpecifications.Filter(
                q, stage, businessLine, businessLineId, categoryId, subCategoryId, serviceId,
                tier, dealSide, ownerId, country, status);
        // Filter, sort and page in SQL; the Specification carries the ORDER BY.
        Page<Account> page = accountRepository.findAll(
                AccountSpecifications.matching(filter, pageable.getSort()),
                PageRequest.of(pageable.getPageNumber(), pageable.getPageSize()));
        return new PageImpl<>(toAccountResponses(page.getContent()), pageable, page.getTotalElements());
    }

    @Override
    @Transactional(readOnly = true)
    public List<AccountResponse> getAccountsByOwner(UUID ownerId) {
        return toAccountResponses(accountRepository.findByOwnerId(ownerId));
    }

    @Override
    @Transactional(readOnly = true)
    public AccountLookupsResponse getAccountLookups(UserPrincipal principal) {
        List<String> businessLines = businessLineRepository.findByStatusOrderByNameAsc(CommonStatus.ACTIVE)
                .stream()
                .map(BusinessLine::getName)
                .toList();
        if (businessLines.isEmpty()) {
            businessLines = List.of(
                    "Strategy & Growth",
                    "Financial / M&A",
                    "Digital Transformation",
                    "Operational Transformation",
                    "Customized Services"
            );
        }

        List<LookupOptionResponse> categories = categoryRepository.findByStatusOrderByNameAsc(CommonStatus.ACTIVE)
                .stream()
                .map(c -> new LookupOptionResponse(c.getId().toString(), c.getName()))
                .toList();

        List<SubCategoryOptionResponse> subCategories = subCategoryRepository.findByStatusOrderByNameAsc(CommonStatus.ACTIVE)
                .stream()
                .map(sc -> new SubCategoryOptionResponse(sc.getId().toString(), sc.getCategory().getId().toString(), sc.getName()))
                .toList();

        List<LookupOptionResponse> services = serviceRepository.findByStatusOrderByNameAsc(CommonStatus.ACTIVE)
                .stream()
                .map(s -> new LookupOptionResponse(s.getId().toString(), s.getName()))
                .toList();

        List<Map<String, Object>> owners;
        if (principal != null && principal.getRole() == Role.MEMBER) {
            Map<String, Object> selfMap = new HashMap<>();
            selfMap.put("id", principal.getId().toString());
            selfMap.put("name", principal.getName());
            selfMap.put("code", principal.getName() != null && principal.getName().length() >= 2 ? principal.getName().substring(0, 2).toUpperCase() : "ME");
            selfMap.put("photoUrl", null);
            owners = List.of(selfMap);
        } else {
            // Leave-only users (SPEC.md, section 10) can't own CRM records.
            owners = userRepository.findByStatusOrderByNameAsc(UserStatus.ACTIVE)
                    .stream()
                    .filter(User::hasCrmAccess)
                    .map(u -> {
                        Map<String, Object> map = new HashMap<>();
                        map.put("id", u.getId().toString());
                        map.put("name", u.getName());
                        map.put("code", u.getCode() != null ? u.getCode() : (u.getName().length() >= 2 ? u.getName().substring(0, 2).toUpperCase() : u.getName().toUpperCase()));
                        String username = u.getUsername() != null && !u.getUsername().isBlank()
                                ? u.getUsername()
                                : (u.getDisplayName() != null && !u.getDisplayName().isBlank()
                                ? u.getDisplayName()
                                : (u.getEmail() != null && u.getEmail().contains("@")
                                ? u.getEmail().substring(0, u.getEmail().indexOf('@'))
                                : u.getName().toLowerCase().replace(" ", ".")));
                        map.put("username", username);
                        map.put("photoUrl", u.getPhotoUrl());
                        return map;
                    })
                    .toList();
        }

        List<String> tiers = List.of("TIER_1", "TIER_2", "TIER_3");
        List<String> dealSides = List.of("BUY_SIDE", "SELL_SIDE");
        List<String> countries = List.of(
                "Thailand", "Singapore", "United States", "United Kingdom",
                "Switzerland", "Germany", "Japan", "France", "Australia", "Canada"
        );
        List<String> statuses = List.of("ACTIVE", "INACTIVE");

        return new AccountLookupsResponse(
                businessLines,
                categories,
                subCategories,
                services,
                owners,
                tiers,
                dealSides,
                countries,
                statuses
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<AccountContactResponse> getAccountContacts(UUID accountId) {
        List<Contact> contacts = contactRepository.findByCompanyId(accountId);
        // Next due date for every contact in one grouped query, not one query per contact.
        Map<UUID, LocalDate> nextDue = new HashMap<>();
        if (!contacts.isEmpty()) {
            for (Object[] row : followUpRepository.findNextDueDateByContactIds(contacts.stream().map(Contact::getId).toList())) {
                nextDue.put((UUID) row[0], (LocalDate) row[1]);
            }
        }
        return contacts.stream().map(c -> {
            LocalDate nextFollowUpDate = nextDue.get(c.getId());

            return new AccountContactResponse(
                    c.getId().toString(),
                    accountId.toString(),
                    c.getName(),
                    c.getTargetRole() != null ? c.getTargetRole() : "",
                    c.getTier() != null ? c.getTier().name() : "TIER_2",
                    c.getRelationshipStatus() != null ? c.getRelationshipStatus().name() : "WARM",
                    c.getNextStep() != null ? c.getNextStep() : "",
                    nextFollowUpDate,
                    c.getEmail() != null ? c.getEmail() : "",
                    Boolean.TRUE.equals(c.getIsClosed())
            );
        }).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AccountNoteResponse> getAccountNotes(UUID accountId) {
        return accountNoteRepository.findByAccountIdOrderByCreatedDateDesc(accountId)
                .stream()
                .map(n -> new AccountNoteResponse(
                        n.getId().toString(),
                        n.getAccount().getId().toString(),
                        n.getAuthorName(),
                        n.getCreatedDate(),
                        n.getText()
                ))
                .toList();
    }

    @Override
    @Transactional
    public AccountNoteResponse addAccountNote(UUID accountId, String text, UserPrincipal principal) {
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found with id: " + accountId));

        String authorName = principal != null && principal.getName() != null
                ? principal.getName()
                : "System User";

        AccountNote note = AccountNote.builder()
                .account(account)
                .authorName(authorName)
                .createdDate(LocalDate.now())
                .text(text)
                .build();

        AccountNote saved = accountNoteRepository.save(note);
        return new AccountNoteResponse(
                saved.getId().toString(),
                saved.getAccount().getId().toString(),
                saved.getAuthorName(),
                saved.getCreatedDate(),
                saved.getText()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<AccountDealResponse> getAccountDeals(UUID accountId) {
        if (!accountRepository.existsById(accountId)) {
            throw new ResourceNotFoundException("Account not found with id: " + accountId);
        }
        return opportunityRepository.findByAccountIdOrderByExpectedCloseDateAsc(accountId).stream()
                .map(opp -> new AccountDealResponse(
                        opp.getId().toString(),
                        opp.getAccount().getId().toString(),
                        opp.getName(),
                        opp.getStage().name(),
                        opp.getFinalValue() != null ? opp.getFinalValue().longValue() : (opp.getEstimatedValue() != null ? opp.getEstimatedValue().longValue() : 0L)
                ))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public AccountResponse getAccountById(UUID id) {
        Account account = accountRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found with id: " + id));
        return toAccountResponse(account);
    }

    @Override
    @Transactional
    public AccountResponse updateAccount(UUID id, UpdateAccountRequest request, UserPrincipal principal) {
        Account account = accountRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found with id: " + id));
        User actor = requireActor(principal);
        OwnershipPolicy.require(OwnershipPolicy.canEditAccount(principal, account.getOwner()),
                "You can only edit accounts you own.");
        User newOwner = request.ownerId() != null ? findOwner(request.ownerId()) : null;
        OwnershipPolicy.require(OwnershipPolicy.canAssignOwner(principal, account.getOwner(), newOwner),
                "You can't give this account to that owner.");

        account.setName(request.name().trim());
        account.setBusinessLine(request.businessLine());
        account.setCountry(request.country());
        account.setWebsiteUrl(request.websiteUrl());
        account.setTier(request.tier());
        if (request.status() != null) {
            account.setStatus(request.status());
        }
        account.setDealSide(request.dealSide());
        account.setSourceRef(request.sourceRef());
        account.setContactMapping(request.contactMapping());
        account.setFundInfo(request.fundInfo());
        account.setNote(request.note());
        account.setUpdatedDate(LocalDate.now());
        account.setUpdatedByUser(actor);

        applyBusinessLine(account, request.businessLineId(), request.businessLine(), request.dealSide());
        applyStage(account, request.stage());

        if (request.categoryId() != null) {
            Category category = categoryRepository.findById(request.categoryId())
                    .orElseThrow(() -> new ResourceNotFoundException("Category not found with id: " + request.categoryId()));
            account.setCategory(category);
        } else {
            account.setCategory(null);
        }

        if (request.subCategoryId() != null) {
            SubCategory subCategory = subCategoryRepository.findById(request.subCategoryId())
                    .orElseThrow(() -> new ResourceNotFoundException("SubCategory not found with id: " + request.subCategoryId()));
            account.setSubCategory(subCategory);
        } else {
            account.setSubCategory(null);
        }

        if (request.serviceId() != null) {
            Service service = serviceRepository.findById(request.serviceId())
                    .orElseThrow(() -> new ResourceNotFoundException("Service not found with id: " + request.serviceId()));
            account.setService(service);
        } else {
            account.setService(null);
        }

        account.setOwner(newOwner);

        Account updated = accountRepository.save(account);
        return toAccountResponse(updated);
    }

    @Override
    @Transactional
    public void deleteAccount(UUID id, UserPrincipal principal) {
        Account account = accountRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found with id: " + id));

        OwnershipPolicy.require(OwnershipPolicy.canDeleteAccount(principal),
                "Only Admins can delete accounts.");

        // Guard: block if account still has contacts
        long contactCount = contactRepository.countByCompanyId(id);
        if (contactCount > 0) {
            throw new BusinessConflictException("id", account.getName() + " cannot be deleted while it still has contacts.");
        }
        // Guard: block if account still has deals (opportunities)
        long dealCount = opportunityRepository.countByAccountId(id);
        if (dealCount > 0) {
            throw new BusinessConflictException("id", account.getName() + " cannot be deleted while it still has deals.");
        }
        List<FileEntity> linkedFiles = fileRepository.findByAccountId(id);
        for (FileEntity f : linkedFiles) {
            f.setAccount(null);
            fileRepository.save(f);
        }
        accountRepository.delete(account);
    }

    private User requireActor(UserPrincipal principal) {
        if (principal == null) {
            throw new AccessDeniedException("Sign in to change accounts.");
        }
        return userRepository.findById(principal.getId())
                .orElseThrow(() -> new AccessDeniedException("Your account no longer exists."));
    }

    private User findOwner(UUID ownerId) {
        return userRepository.findById(ownerId)
                .orElseThrow(() -> new ResourceNotFoundException("Owner (User) not found with id: " + ownerId));
    }

    private AccountResponse toAccountResponse(Account account) {
        return toAccountResponses(List.of(account)).get(0);
    }

    /**
     * Maps a page of accounts. The contact, note and deal counts and each account's next
     * open follow-up come from four grouped queries for the whole page, not four per row.
     */
    private List<AccountResponse> toAccountResponses(List<Account> accounts) {
        if (accounts.isEmpty()) {
            return List.of();
        }
        List<UUID> ids = accounts.stream().map(Account::getId).toList();
        Map<UUID, Long> contactCounts = toCountMap(contactRepository.countByCompanyIds(ids));
        Map<UUID, Long> noteCounts = toCountMap(accountNoteRepository.countByAccountIds(ids));
        Map<UUID, Long> dealCounts = toCountMap(opportunityRepository.countByAccountIds(ids));
        Map<UUID, FollowUp> nextFollowUps = new HashMap<>();
        for (FollowUp f : followUpRepository.findOpenDatedByCompanyIds(ids)) {
            // Earliest first, so the first one seen per account is its next action.
            nextFollowUps.putIfAbsent(f.getContact().getCompany().getId(), f);
        }
        return accounts.stream()
                .map(a -> toAccountResponse(a,
                        contactCounts.getOrDefault(a.getId(), 0L).intValue(),
                        noteCounts.getOrDefault(a.getId(), 0L).intValue(),
                        dealCounts.getOrDefault(a.getId(), 0L).intValue(),
                        nextFollowUps.get(a.getId())))
                .toList();
    }

    private static Map<UUID, Long> toCountMap(List<Object[]> rows) {
        Map<UUID, Long> counts = new HashMap<>();
        for (Object[] row : rows) {
            counts.put((UUID) row[0], ((Number) row[1]).longValue());
        }
        return counts;
    }

    private AccountResponse toAccountResponse(Account account, int contactCount, int noteCount, int dealCount,
                                              FollowUp nextFollowUp) {
        LocalDate nextFollowUpDate = null;
        NextActionInfo nextAction = null;
        if (nextFollowUp != null) {
            nextFollowUpDate = nextFollowUp.getDueDate();
            String contactName = nextFollowUp.getContact() != null ? nextFollowUp.getContact().getName() : null;
            nextAction = new NextActionInfo(nextFollowUp.getAction(), nextFollowUp.getDueDate(), contactName);
        }

        return new AccountResponse(
                account.getId(),
                account.getName(),
                businessLineSummary(account),
                account.getCountry(),
                account.getWebsiteUrl(),
                account.getCategory() != null ? account.getCategory().getId() : null,
                account.getCategory() != null ? account.getCategory().getName() : null,
                account.getSubCategory() != null ? account.getSubCategory().getId() : null,
                account.getSubCategory() != null ? account.getSubCategory().getName() : null,
                account.getTier(),
                account.getOwner() != null ? account.getOwner().getId() : null,
                account.getOwner() != null ? account.getOwner().getName() : null,
                account.getStatus(),
                account.getDealSide(),
                account.getService() != null ? account.getService().getId() : null,
                account.getService() != null ? account.getService().getName() : null,
                account.getSourceRef(),
                account.getContactMapping(),
                account.getFundInfo(),
                account.getNote(),
                account.getCreatedByUser() != null ? account.getCreatedByUser().getId() : null,
                account.getCreatedByUser() != null ? account.getCreatedByUser().getName() : null,
                account.getCreatedDate(),
                account.getUpdatedByUser() != null ? account.getUpdatedByUser().getId() : null,
                account.getUpdatedByUser() != null ? account.getUpdatedByUser().getName() : null,
                account.getUpdatedDate(),
                account.getCreatedAt(),
                account.getUpdatedAt(),
                contactCount,
                noteCount,
                dealCount,
                nextFollowUpDate,
                nextAction,
                account.getBusinessLineEntity() != null ? account.getBusinessLineEntity().getId() : null,
                account.getStage()
        );
    }

    /** The Service as the frontend reads it; old accounts may only have the legacy name. */
    private static BusinessLineOptionResponse businessLineSummary(Account account) {
        BusinessLine bl = account.getBusinessLineEntity();
        if (bl != null) {
            return new BusinessLineOptionResponse(bl.getId(), bl.getName(), bl.getHasDealSide(), bl.getUsesFaPipeline());
        }
        if (account.getBusinessLine() != null && !account.getBusinessLine().isBlank()) {
            return new BusinessLineOptionResponse(null, account.getBusinessLine(), false, false);
        }
        return null;
    }

    /**
     * Sets the account's Service. The form sends its id; imports and older clients send the
     * name. Also enforces the Service's deal-side rule.
     */
    private void applyBusinessLine(Account account, UUID businessLineId, String businessLineName, DealSide dealSide) {
        BusinessLine bl = null;
        if (businessLineId != null) {
            bl = businessLineRepository.findById(businessLineId)
                    .orElseThrow(() -> new FieldValidationException("businessLineId", "Service not found."));
        } else if (businessLineName != null && !businessLineName.isBlank()) {
            bl = businessLineRepository.findByNameIgnoreCase(businessLineName.trim()).orElse(null);
        }
        account.setBusinessLineEntity(bl);
        account.setBusinessLine(bl != null ? bl.getName()
                : (businessLineName != null && !businessLineName.isBlank() ? businessLineName.trim() : null));
        if (bl != null) {
            if (Boolean.TRUE.equals(bl.getHasDealSide()) && dealSide == null) {
                throw new FieldValidationException("dealSide", "Deal side is required for this business line");
            }
            if (!Boolean.TRUE.equals(bl.getHasDealSide()) && dealSide != null) {
                throw new FieldValidationException("dealSide", "Deal side is not allowed for this business line");
            }
        }
    }

    /** Stage is PRELIMINARY or INTERVIEWED; null leaves it as it is. */
    private static void applyStage(Account account, String stage) {
        if (stage == null || stage.isBlank()) {
            return;
        }
        String value = stage.trim().toUpperCase();
        if (!value.equals("PRELIMINARY") && !value.equals("INTERVIEWED")) {
            throw new FieldValidationException("stage", "Stage must be PRELIMINARY or INTERVIEWED.");
        }
        account.setStage(value);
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
    public byte[] exportAccounts(
            String q,
            String stage,
            String businessLine,
            UUID businessLineId,
            UUID categoryId,
            UUID subCategoryId,
            UUID serviceId,
            Tier tier,
            DealSide dealSide,
            UUID ownerId,
            String country,
            AccountStatus status,
            String sort,
            String format,
            UserPrincipal principal) {
        AccountSpecifications.Filter filter = new AccountSpecifications.Filter(
                q, stage, businessLine, businessLineId, categoryId, subCategoryId, serviceId,
                tier, dealSide, ownerId, country, status);
        // Count first, so an over-limit export is refused before any rows are loaded.
        if (accountRepository.count(AccountSpecifications.matching(filter, Sort.unsorted())) > 10000) {
            throw new FieldValidationException("export", "Export limit exceeded. Maximum 10,000 accounts can be exported at once. Please narrow your filters.");
        }
        String sortParam = (sort != null && !sort.isBlank()) ? sort : "updatedDate,desc";
        String[] sortParts = sortParam.split(",");
        Sort exportSort = Sort.by(
                sortParts.length > 1 && sortParts[1].trim().equalsIgnoreCase("desc") ? Sort.Direction.DESC : Sort.Direction.ASC,
                sortParts[0].trim());
        List<Account> sorted = accountRepository.findAll(AccountSpecifications.matching(filter, exportSort));

        if ("csv".equalsIgnoreCase(format)) {
            StringBuilder sb = new StringBuilder();
            sb.append('\uFEFF');
            sb.append("Name,Service,Category,Sub-category,Industry,Tier,Owner username,Deal side,Country,Website,Source reference,Status,Note,Created date,Updated date\r\n");
            for (Account a : sorted) {
                sb.append(escapeCsv(a.getName())).append(",");
                sb.append(escapeCsv(a.getBusinessLineEntity() != null ? a.getBusinessLineEntity().getName() : a.getBusinessLine())).append(",");
                sb.append(escapeCsv(a.getCategory() != null ? a.getCategory().getName() : "")).append(",");
                sb.append(escapeCsv(a.getSubCategory() != null ? a.getSubCategory().getName() : "")).append(",");
                sb.append(escapeCsv(a.getService() != null ? a.getService().getName() : "")).append(",");
                sb.append(escapeCsv(a.getTier() != null ? a.getTier().name() : "")).append(",");
                sb.append(escapeCsv(a.getOwner() != null ? (a.getOwner().getUsername() != null ? a.getOwner().getUsername() : a.getOwner().getName()) : "")).append(",");
                sb.append(escapeCsv(a.getDealSide() != null ? a.getDealSide().name() : "")).append(",");
                sb.append(escapeCsv(a.getCountry())).append(",");
                sb.append(escapeCsv(a.getWebsiteUrl())).append(",");
                sb.append(escapeCsv(a.getSourceRef())).append(",");
                sb.append(escapeCsv(a.getStatus() != null ? a.getStatus().name() : "")).append(",");
                sb.append(escapeCsv(a.getNote())).append(",");
                sb.append(escapeCsv(a.getCreatedDate())).append(",");
                sb.append(escapeCsv(a.getUpdatedDate())).append("\r\n");
            }
            return sb.toString().getBytes(StandardCharsets.UTF_8);
        }

        List<String> headers = List.of(
                "Name", "Service", "Category", "Sub-category", "Industry", "Tier",
                "Owner username", "Deal side", "Country", "Website", "Source reference",
                "Status", "Note", "Created date", "Updated date"
        );
        List<List<String>> rows = new ArrayList<>();
        for (Account a : sorted) {
            rows.add(List.of(
                    a.getName() != null ? a.getName() : "",
                    a.getBusinessLineEntity() != null ? a.getBusinessLineEntity().getName() : (a.getBusinessLine() != null ? a.getBusinessLine() : ""),
                    a.getCategory() != null ? a.getCategory().getName() : "",
                    a.getSubCategory() != null ? a.getSubCategory().getName() : "",
                    a.getService() != null ? a.getService().getName() : "",
                    a.getTier() != null ? a.getTier().name() : "",
                    a.getOwner() != null ? (a.getOwner().getUsername() != null ? a.getOwner().getUsername() : a.getOwner().getName()) : "",
                    a.getDealSide() != null ? a.getDealSide().name() : "",
                    a.getCountry() != null ? a.getCountry() : "",
                    a.getWebsiteUrl() != null ? a.getWebsiteUrl() : "",
                    a.getSourceRef() != null ? a.getSourceRef() : "",
                    a.getStatus() != null ? a.getStatus().name() : "",
                    a.getNote() != null ? a.getNote() : "",
                    a.getCreatedDate() != null ? a.getCreatedDate().toString() : "",
                    a.getUpdatedDate() != null ? a.getUpdatedDate().toString() : ""
            ));
        }
        try {
            return ExcelHelper.createXlsx("Accounts", headers, rows);
        } catch (Exception e) {
            throw new RuntimeException("Failed to generate Excel export: " + e.getMessage(), e);
        }
    }

    @Override
    @Transactional
    public AccountImportResponse importAccounts(AccountImportPayload payload, UserPrincipal principal) {
        if (payload == null || payload.rows() == null) {
            return new AccountImportResponse(0, 0, 0, 0, List.of());
        }
        if (payload.rows().size() > 500) {
            throw new FieldValidationException("rows", "Import limit exceeded. Maximum 500 accounts can be imported at once.");
        }
        boolean isCommit = "COMMIT".equalsIgnoreCase(payload.mode());
        boolean skipDuplicates = !"ALLOW".equalsIgnoreCase(payload.duplicatePolicy());

        Set<String> existingNames = accountRepository.findAll().stream()
                .map(a -> a.getName() != null ? a.getName().trim().toLowerCase() : "")
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toSet());
        Set<String> seenBatchNames = new HashSet<>();
        Map<UUID, User> importOwners = new HashMap<>();

        List<AccountImportRowResult> results = new ArrayList<>();
        int created = 0;
        int skipped = 0;
        int failed = 0;

        for (AccountImportRowPayload row : payload.rows()) {
            int rowNum = row.rowNumber() != null ? row.rowNumber() : (results.size() + 2);
            List<FieldValidationError> errors = new ArrayList<>();

            if (row.name() == null || row.name().isBlank()) {
                errors.add(new FieldValidationError("name", "Account name is required"));
            } else if (row.name().trim().length() > 200) {
                errors.add(new FieldValidationError("name", "Account name must not exceed 200 characters"));
            }

            String normName = (row.name() != null) ? row.name().trim().toLowerCase() : "";
            if (skipDuplicates && !normName.isEmpty()) {
                if (existingNames.contains(normName) || seenBatchNames.contains(normName)) {
                    skipped++;
                    results.add(new AccountImportRowResult(rowNum, "SKIPPED", null, List.of()));
                    continue;
                }
            }
            if (!normName.isEmpty()) {
                seenBatchNames.add(normName);
            }

            UUID effectiveOwnerId = row.ownerId();
            if (effectiveOwnerId == null && principal != null && principal.getRole() == Role.MEMBER) {
                effectiveOwnerId = principal.getId();
            }
            if (effectiveOwnerId != null && principal != null) {
                User rowOwner = importOwners.computeIfAbsent(effectiveOwnerId, k -> userRepository.findById(k).orElse(null));
                if (rowOwner != null && !OwnershipPolicy.canAssignOwner(principal, null, rowOwner)) {
                    errors.add(new FieldValidationError("ownerId", principal.getRole() == Role.MEMBER
                            ? "Only an admin can assign other owners"
                            : "Admins can only assign themselves or their own team"));
                }
            }

            String rawBlName = row.getBusinessLineName();
            BusinessLine blEntity = null;
            if (row.businessLineId() != null) {
                blEntity = businessLineRepository.findById(row.businessLineId()).orElse(null);
            } else if (rawBlName != null && !rawBlName.isBlank()) {
                blEntity = businessLineRepository.findByNameIgnoreCase(rawBlName.trim()).orElse(null);
            }
            if (blEntity != null && blEntity.getStatus() == CommonStatus.INACTIVE) {
                errors.add(new FieldValidationError("businessLine", "Must match an active service name"));
            } else if (blEntity != null) {
                if (Boolean.TRUE.equals(blEntity.getHasDealSide()) && row.dealSide() == null) {
                    errors.add(new FieldValidationError("dealSide", "Deal side is required for service \"" + blEntity.getName() + "\""));
                } else if (!Boolean.TRUE.equals(blEntity.getHasDealSide()) && row.dealSide() != null) {
                    errors.add(new FieldValidationError("dealSide", "Deal side is not allowed for service \"" + blEntity.getName() + "\""));
                }
            }

            if (!errors.isEmpty()) {
                failed++;
                results.add(new AccountImportRowResult(rowNum, "ERROR", null, errors));
                continue;
            }

            if (isCommit) {
                CreateAccountRequest req = new CreateAccountRequest(
                        row.name().trim(),
                        blEntity != null ? blEntity.getName() : rawBlName,
                        row.country(),
                        row.websiteUrl(),
                        row.categoryId(),
                        row.subCategoryId(),
                        row.tier(),
                        effectiveOwnerId,
                        row.status() != null ? row.status() : AccountStatus.ACTIVE,
                        row.dealSide(),
                        row.serviceId(),
                        row.sourceRef(),
                        null,
                        null,
                        row.note(),
                        principal != null ? principal.getId() : null,
                        LocalDate.now(),
                        principal != null ? principal.getId() : null,
                        LocalDate.now()
                );
                try {
                    AccountResponse createdAcc = createAccount(req, principal);
                    created++;
                    results.add(new AccountImportRowResult(rowNum, "CREATED", createdAcc.id(), List.of()));
                } catch (Exception ex) {
                    failed++;
                    results.add(new AccountImportRowResult(rowNum, "ERROR", null, List.of(new FieldValidationError("general", ex.getMessage()))));
                }
            } else {
                results.add(new AccountImportRowResult(rowNum, "VALID", null, List.of()));
            }
        }
        return new AccountImportResponse(payload.rows().size(), created, skipped, failed, results);
    }

    @Override
    @Transactional
    public AccountImportResponse importAccountsFile(MultipartFile file, String mode, String duplicatePolicy, UserPrincipal principal) {
        if (file == null || file.isEmpty()) {
            return new AccountImportResponse(0, 0, 0, 0, List.of());
        }
        List<List<String>> sheetRows;
        try {
            sheetRows = ExcelHelper.readSpreadsheet(file.getInputStream(), file.getOriginalFilename(), 500);
        } catch (Exception e) {
            throw new FieldValidationException("file", "Failed to parse spreadsheet file: " + e.getMessage());
        }
        if (sheetRows.isEmpty()) {
            return new AccountImportResponse(0, 0, 0, 0, List.of());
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

        Map<String, UUID> catMap = categoryRepository.findAll().stream()
                .filter(c -> c.getName() != null)
                .collect(Collectors.toMap(c -> c.getName().trim().toLowerCase(), Category::getId, (e, r) -> e));

        Map<String, UUID> subCatMap = subCategoryRepository.findAll().stream()
                .filter(s -> s.getName() != null)
                .collect(Collectors.toMap(s -> s.getName().trim().toLowerCase(), SubCategory::getId, (e, r) -> e));

        Map<String, UUID> serviceMap = serviceRepository.findAll().stream()
                .filter(s -> s.getName() != null)
                .collect(Collectors.toMap(s -> s.getName().trim().toLowerCase(), Service::getId, (e, r) -> e));

        Map<String, BusinessLine> blMap = businessLineRepository.findAll().stream()
                .filter(b -> b.getName() != null)
                .collect(Collectors.toMap(b -> b.getName().trim().toLowerCase(), b -> b, (e, r) -> e));

        Map<String, UUID> userMap = userRepository.findAll().stream()
                .filter(User::hasCrmAccess)   // leave-only users can't own imported accounts
                .collect(Collectors.toMap(
                        u -> (u.getUsername() != null ? u.getUsername().trim().toLowerCase() : u.getName().trim().toLowerCase()),
                        User::getId,
                        (e, r) -> e
                ));

        List<AccountImportRowPayload> rows = new ArrayList<>();
        for (int r = 1; r < sheetRows.size(); r++) {
            List<String> row = sheetRows.get(r);
            if (row.stream().allMatch(s -> s == null || s.trim().isEmpty())) {
                continue;
            }

            String name = getFieldVal(row, colIndexMap, "name", "accountname", "company", "companyname", "organization", "clientname");
            String blStr = getFieldVal(row, colIndexMap, "service", "businessline", "lineofbusiness", "division", "sector");
            String catStr = getFieldVal(row, colIndexMap, "category", "categoryname", "industrycategory");
            String subCatStr = getFieldVal(row, colIndexMap, "subcategory", "subindustry", "subsegment");
            String serviceStr = getFieldVal(row, colIndexMap, "industry", "industryname", "services");
            String tierStr = getFieldVal(row, colIndexMap, "tier", "accounttier", "prioritytier", "segmenttier", "rank");
            String ownerStr = getFieldVal(row, colIndexMap, "ownerusername", "owner", "assignedowner", "accountowner", "username");
            String dealSideStr = getFieldVal(row, colIndexMap, "dealside", "side", "advisoryside");
            String country = getFieldVal(row, colIndexMap, "country", "nation", "region", "location");
            String websiteUrl = getFieldVal(row, colIndexMap, "website", "websiteurl", "web", "url", "domain", "homepage");
            String sourceRef = getFieldVal(row, colIndexMap, "sourcereference", "source", "sourceref", "referral", "origin", "leadsource");
            String note = getFieldVal(row, colIndexMap, "note", "notes", "comment", "comments", "description", "remarks");
            String statusStr = getFieldVal(row, colIndexMap, "status", "accountstatus", "state");

            UUID categoryId = catStr != null ? catMap.get(catStr.toLowerCase()) : null;
            UUID subCategoryId = subCatStr != null ? subCatMap.get(subCatStr.toLowerCase()) : null;
            UUID serviceId = serviceStr != null ? serviceMap.get(serviceStr.toLowerCase()) : null;
            BusinessLine blEntity = blStr != null ? blMap.get(blStr.toLowerCase()) : null;
            UUID businessLineId = blEntity != null ? blEntity.getId() : null;
            UUID ownerId = ownerStr != null ? userMap.get(ownerStr.toLowerCase()) : null;

            Tier tier = parseTier(tierStr);
            DealSide dealSide = parseDealSide(dealSideStr);
            AccountStatus status = parseAccountStatus(statusStr);

            rows.add(new AccountImportRowPayload(
                    r + 1,
                    name,
                    blEntity != null ? blEntity.getName() : blStr,
                    businessLineId,
                    categoryId,
                    subCategoryId,
                    serviceId,
                    tier,
                    ownerId,
                    dealSide,
                    country,
                    websiteUrl,
                    sourceRef,
                    note,
                    status
            ));
        }

        return importAccounts(new AccountImportPayload(mode, duplicatePolicy, rows), principal);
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

    private static DealSide parseDealSide(String s) {
        if (s == null || s.isBlank()) return null;
        String lower = s.trim().toLowerCase();
        if (lower.contains("buy")) return DealSide.BUY_SIDE;
        if (lower.contains("sell")) return DealSide.SELL_SIDE;
        return null;
    }

    private static AccountStatus parseAccountStatus(String s) {
        if (s == null || s.isBlank()) return AccountStatus.ACTIVE;
        String lower = s.trim().toLowerCase();
        if (lower.contains("inactive")) return AccountStatus.INACTIVE;
        return AccountStatus.ACTIVE;
    }
}
