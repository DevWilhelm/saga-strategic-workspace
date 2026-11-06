package com.rin.sagasia.service.impl;

import com.rin.sagasia.dto.*;
import com.rin.sagasia.entity.*;
import com.rin.sagasia.entity.Service;
import com.rin.sagasia.enums.*;
import com.rin.sagasia.exception.BusinessConflictException;
import com.rin.sagasia.exception.BusinessRuleException;
import com.rin.sagasia.exception.FieldValidationException;
import com.rin.sagasia.exception.ResourceNotFoundException;
import com.rin.sagasia.repository.*;
import com.rin.sagasia.security.UserPrincipal;
import com.rin.sagasia.service.OpportunityService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

@org.springframework.stereotype.Service
@RequiredArgsConstructor
public class OpportunityServiceImpl implements OpportunityService {

    private static final String SETTING_USD_TO_THB = "USD_TO_THB";
    private static final BigDecimal DEFAULT_RATE = new BigDecimal("33.0");
    private static final List<OpportunityStage> OPEN_STAGES = List.of(
            OpportunityStage.QUALIFIED,
            OpportunityStage.PROPOSAL,
            OpportunityStage.NEGOTIATION
    );

    private final OpportunityRepository opportunityRepository;
    private final OpportunityStageHistoryRepository opportunityStageHistoryRepository;
    private final AppSettingRepository appSettingRepository;
    private final AccountRepository accountRepository;
    private final ContactRepository contactRepository;
    private final BusinessLineRepository businessLineRepository;
    private final ServiceRepository serviceRepository;
    private final UserRepository userRepository;
    private final FollowUpRepository followUpRepository;

    @Override
    @Transactional(readOnly = true)
    public BigDecimal getUsdToThbRate() {
        return appSettingRepository.findByKey(SETTING_USD_TO_THB)
                .map(setting -> {
                    try {
                        return new BigDecimal(setting.getValue());
                    } catch (Exception e) {
                        return DEFAULT_RATE;
                    }
                })
                .orElse(DEFAULT_RATE);
    }

    @Override
    @Transactional(readOnly = true)
    public ExchangeRateResponse getExchangeRate() {
        return appSettingRepository.findByKey(SETTING_USD_TO_THB)
                .map(setting -> new ExchangeRateResponse(
                        Double.parseDouble(setting.getValue()),
                        setting.getUpdatedByUser() != null ? setting.getUpdatedByUser().getName() : "Administrator",
                        setting.getUpdatedDate() != null ? setting.getUpdatedDate() : LocalDate.of(2026, 10, 1)
                ))
                .orElseGet(() -> new ExchangeRateResponse(
                        DEFAULT_RATE.doubleValue(),
                        "Administrator",
                        LocalDate.of(2026, 10, 1)
                ));
    }

    @Override
    @Transactional
    public ExchangeRateResponse setExchangeRate(UpdateExchangeRateRequest request, UserPrincipal principal) {
        if (principal == null || (principal.getRole() != Role.ADMIN && principal.getRole() != Role.SUPER_ADMIN)) {
            throw new AccessDeniedException("You do not have permission to change the exchange rate.");
        }

        User user = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        double rounded = Math.round(request.usdToThb() * 10000.0) / 10000.0;
        AppSetting setting = appSettingRepository.findByKey(SETTING_USD_TO_THB)
                .orElseGet(() -> AppSetting.builder().key(SETTING_USD_TO_THB).build());

        setting.setValue(String.valueOf(rounded));
        setting.setUpdatedByUser(user);
        setting.setUpdatedDate(LocalDate.now());
        appSettingRepository.save(setting);

        return new ExchangeRateResponse(rounded, user.getName(), LocalDate.now());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<OpportunityResponse> getOpportunities(
            String q,
            OpportunityStage stage,
            String ownerId,
            UUID businessLineId,
            UUID serviceId,
            UUID accountId,
            UUID contactId,
            Integer closedWithinDays,
            Pageable pageable,
            UserPrincipal principal
    ) {
        List<Opportunity> allDeals = opportunityRepository.findAll();
        List<OpportunityResponse> filtered = filterDeals(allDeals, q, ownerId, businessLineId, serviceId, accountId, contactId, closedWithinDays, principal);

        if (stage != null) {
            filtered = filtered.stream()
                    .filter(o -> o.stage() == stage)
                    .collect(Collectors.toList());
        }

        // Apply sorting
        if (pageable.getSort().isSorted()) {
            Comparator<OpportunityResponse> comparator = buildComparator(pageable.getSort());
            filtered.sort(comparator);
        } else {
            filtered.sort(Comparator.comparing(OpportunityResponse::expectedCloseDate, Comparator.nullsLast(Comparator.naturalOrder())));
        }

        int start = (int) pageable.getOffset();
        int end = Math.min((start + pageable.getPageSize()), filtered.size());
        List<OpportunityResponse> pageContent = (start <= end && start < filtered.size())
                ? filtered.subList(start, end)
                : Collections.emptyList();

        return new PageImpl<>(pageContent, pageable, filtered.size());
    }

    @Override
    @Transactional(readOnly = true)
    public PipelineBoardResponse getBoard(
            String q,
            String ownerId,
            UUID businessLineId,
            UUID serviceId,
            UUID accountId,
            UUID contactId,
            Integer closedWithinDays,
            UserPrincipal principal
    ) {
        int window = (closedWithinDays != null && closedWithinDays > 0) ? closedWithinDays : 90;
        List<Opportunity> allDeals = opportunityRepository.findAll();
        List<OpportunityResponse> filtered = filterDeals(allDeals, q, ownerId, businessLineId, serviceId, accountId, contactId, window, principal);

        List<PipelineColumnResponse> columns = new ArrayList<>();
        for (OpportunityStage stage : OpportunityStage.values()) {
            List<OpportunityResponse> stageItems = filtered.stream()
                    .filter(o -> o.stage() == stage)
                    .sorted((a, b) -> {
                        if (stage.isOpen()) {
                            return Comparator.nullsLast(LocalDate::compareTo).compare(a.expectedCloseDate(), b.expectedCloseDate());
                        } else {
                            return Comparator.nullsLast(LocalDate::compareTo).reversed().compare(a.closedDate(), b.closedDate());
                        }
                    })
                    .collect(Collectors.toList());

            long count = stageItems.size();
            long value = Math.round(stageItems.stream().mapToDouble(o -> o.value().doubleValue()).sum());
            long weightedValue = Math.round(stageItems.stream().mapToDouble(o -> o.weightedValue().doubleValue()).sum());
            List<OpportunityResponse> displayItems = stageItems.stream().limit(50).collect(Collectors.toList());

            columns.add(new PipelineColumnResponse(stage, count, value, weightedValue, displayItems));
        }

        return new PipelineBoardResponse(columns);
    }

    @Override
    @Transactional(readOnly = true)
    public PipelineSummaryResponse getSummary(
            String q,
            String ownerId,
            UUID businessLineId,
            UUID serviceId,
            UUID accountId,
            UUID contactId,
            Integer closedWithinDays,
            UserPrincipal principal
    ) {
        int window = (closedWithinDays != null && closedWithinDays > 0) ? closedWithinDays : 90;
        List<Opportunity> allDeals = opportunityRepository.findAll();
        List<OpportunityResponse> filtered = filterDeals(allDeals, q, ownerId, businessLineId, serviceId, accountId, contactId, window, principal);

        List<OpportunityResponse> openDeals = filtered.stream()
                .filter(o -> o.stage().isOpen())
                .toList();

        long openCount = openDeals.size();
        long pipelineValue = Math.round(openDeals.stream().mapToDouble(o -> o.value().doubleValue()).sum());
        long weightedValue = Math.round(openDeals.stream().mapToDouble(o -> o.weightedValue().doubleValue()).sum());

        List<OpportunityResponse> wonDeals = filtered.stream()
                .filter(o -> o.stage() == OpportunityStage.WON)
                .toList();

        List<OpportunityResponse> lostDeals = filtered.stream()
                .filter(o -> o.stage() == OpportunityStage.LOST)
                .toList();

        long wonCount = wonDeals.size();
        long lostCount = lostDeals.size();
        long closedCount = wonCount + lostCount;
        Double winRate = (closedCount > 0)
                ? Math.round(((double) wonCount / closedCount * 100.0) * 10.0) / 10.0
                : null;

        long wonValue = Math.round(wonDeals.stream().mapToDouble(o -> o.value().doubleValue()).sum());
        Double averageDeal = (wonCount > 0)
                ? (double) Math.round((double) wonValue / wonCount)
                : null;

        Double averageCycleDays = null;
        if (wonCount > 0) {
            double totalCycleDays = 0;
            for (OpportunityResponse w : wonDeals) {
                if (w.createdDate() != null && w.closedDate() != null) {
                    totalCycleDays += Math.max(0, ChronoUnit.DAYS.between(w.createdDate(), w.closedDate()));
                }
            }
            averageCycleDays = (double) Math.round(totalCycleDays / wonCount);
        }

        long staleCount = openDeals.stream().filter(OpportunityResponse::isStale).count();

        return new PipelineSummaryResponse(
                openCount,
                pipelineValue,
                weightedValue,
                wonCount,
                lostCount,
                winRate,
                wonValue,
                averageDeal,
                averageCycleDays,
                staleCount,
                window
        );
    }

    @Override
    @Transactional(readOnly = true)
    public OpportunityResponse getOpportunityById(UUID id) {
        Opportunity opp = opportunityRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Opportunity not found with id: " + id));
        return toOpportunityResponse(opp);
    }

    @Override
    @Transactional
    public OpportunityResponse createOpportunity(CreateOpportunityRequest request, UserPrincipal principal) {
        Contact contact = contactRepository.findById(request.contactId())
                .orElseThrow(() -> new ResourceNotFoundException("Contact not found with id: " + request.contactId()));

        if (contact.getStage() != null && !"INTERVIEWED".equalsIgnoreCase(contact.getStage())) {
            throw new BusinessRuleException("Only interviewed contacts can move to the pipeline. Mark the contact as interviewed first.");
        }
        if (Boolean.TRUE.equals(contact.getIsClosed()) || contact.getStatus() != ContactStatus.ACTIVE) {
            throw new BusinessRuleException("This contact is closed or inactive. Reopen it before adding a deal.");
        }

        Account account = contact.getCompany();
        if (account == null || account.getStatus() != AccountStatus.ACTIVE) {
            throw new BusinessRuleException("This contact's account is inactive. Activate the account before adding a deal.");
        }

        UUID targetBlId = request.resolvedBusinessLineId();
        if (targetBlId == null) {
            throw new IllegalArgumentException("Choose the service they would buy.");
        }

        BusinessLine businessLine = businessLineRepository.findById(targetBlId).orElse(null);
        Service service = serviceRepository.findById(targetBlId).orElse(null);

        if (businessLine == null && service == null) {
            throw new ResourceNotFoundException("Service/Business line not found with id: " + targetBlId);
        }

        if (businessLine == null && account.getBusinessLineEntity() != null) {
            businessLine = account.getBusinessLineEntity();
        }
        if (businessLine == null && account.getBusinessLine() != null) {
            businessLine = businessLineRepository.findByNameIgnoreCase(account.getBusinessLine()).orElse(null);
        }
        if (service == null && account.getService() != null) {
            service = account.getService();
        }

        User currentUser = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (!canManageOwner(contact.getOwner(), currentUser)) {
            throw new AccessDeniedException("You can only add deals for contacts you manage.");
        }

        User owner = contact.getOwner();
        if (request.ownerId() != null) {
            User requestedOwner = userRepository.findById(request.ownerId())
                    .orElseThrow(() -> new ResourceNotFoundException("Owner not found with id: " + request.ownerId()));
            if (!requestedOwner.getId().equals(contact.getOwner().getId()) && !isAdmin(currentUser)) {
                throw new AccessDeniedException("Only Admins can give a deal to someone else.");
            }
            owner = requestedOwner;
        }

        if (!Boolean.TRUE.equals(request.allowDuplicate())) {
            if (businessLine != null && opportunityRepository.existsByAccountIdAndBusinessLineIdAndStageIn(account.getId(), businessLine.getId(), OPEN_STAGES)) {
                throw new BusinessConflictException("businessLineId", account.getName() + " already has an open deal for this service.");
            }
            if (service != null && opportunityRepository.existsByAccountIdAndServiceIdAndStageIn(account.getId(), service.getId(), OPEN_STAGES)) {
                throw new BusinessConflictException("serviceId", account.getName() + " already has an open deal for this service.");
            }
        }

        LocalDate today = LocalDate.now();
        String serviceSoldName = businessLine != null ? businessLine.getName() : (service != null ? service.getName() : "Service");
        String name = (request.name() != null && !request.name().trim().isBlank())
                ? request.name().trim()
                : (account.getName() + " – " + serviceSoldName);

        Opportunity opp = Opportunity.builder()
                .name(name)
                .account(account)
                .contact(contact)
                .businessLine(businessLine)
                .service(service)
                .owner(owner)
                .stage(OpportunityStage.QUALIFIED)
                .probability(request.probability())
                .estimatedValue(request.estimatedValue())
                .finalValue(null)
                .expectedCloseDate(request.expectedCloseDate())
                .proposalDate(null)
                .closedDate(null)
                .lostReason(null)
                .stageChangedDate(today)
                .note(request.note() != null ? request.note().trim() : null)
                .createdByUser(currentUser)
                .createdDate(today)
                .updatedByUser(currentUser)
                .updatedDate(today)
                .build();

        Opportunity saved = opportunityRepository.save(opp);

        OpportunityStageHistory history = OpportunityStageHistory.builder()
                .opportunity(saved)
                .fromStage(null)
                .toStage(OpportunityStage.QUALIFIED)
                .changedBy(currentUser)
                .changedDate(Instant.now())
                .note(null)
                .build();
        opportunityStageHistoryRepository.save(history);

        if (!"INTERVIEWED".equalsIgnoreCase(account.getStage())) {
            account.setStage("INTERVIEWED");
            accountRepository.save(account);
        }

        return toOpportunityResponse(saved);
    }

    @Override
    @Transactional
    public OpportunityResponse updateOpportunity(UUID id, UpdateOpportunityRequest request, UserPrincipal principal) {
        Opportunity opp = opportunityRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Opportunity not found with id: " + id));

        User currentUser = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (!canManageOwner(opp.getOwner(), currentUser)) {
            throw new AccessDeniedException("You can only edit deals you manage.");
        }

        boolean isClosedDeal = !opp.getStage().isOpen();
        if (isClosedDeal) {
            boolean onlyNote = (request.name() == null && request.businessLineId() == null && request.serviceId() == null
                    && request.estimatedValue() == null && request.expectedCloseDate() == null
                    && request.probability() == null && request.ownerId() == null);
            if (!onlyNote) {
                throw new BusinessRuleException("Won and lost deals are locked. Only the note can change.");
            }
        }

        if (request.name() != null) opp.setName(request.name().trim());
        UUID updateBlId = request.resolvedBusinessLineId();
        if (updateBlId != null) {
            BusinessLine bl = businessLineRepository.findById(updateBlId).orElse(null);
            if (bl != null) opp.setBusinessLine(bl);
            Service srv = serviceRepository.findById(updateBlId).orElse(null);
            if (srv != null) opp.setService(srv);
        }
        if (request.estimatedValue() != null) opp.setEstimatedValue(request.estimatedValue());
        if (request.expectedCloseDate() != null) opp.setExpectedCloseDate(request.expectedCloseDate());
        if (request.probability() != null) opp.setProbability(request.probability());

        if (request.ownerId() != null && !request.ownerId().equals(opp.getOwner().getId())) {
            if (!isAdmin(currentUser)) {
                throw new AccessDeniedException("Only Admins can give a deal to someone else.");
            }
            User newOwner = userRepository.findById(request.ownerId())
                    .orElseThrow(() -> new ResourceNotFoundException("Owner not found with id: " + request.ownerId()));
            opp.setOwner(newOwner);
        }

        if (request.note() != null) {
            opp.setNote(request.note().trim().isBlank() ? null : request.note().trim());
        }

        opp.setUpdatedByUser(currentUser);
        opp.setUpdatedDate(LocalDate.now());

        Opportunity saved = opportunityRepository.save(opp);
        return toOpportunityResponse(saved);
    }

    @Override
    @Transactional
    public OpportunityResponse changeStage(UUID id, ChangeStageRequest request, UserPrincipal principal) {
        Opportunity opp = opportunityRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Opportunity not found with id: " + id));

        User currentUser = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (!canManageOwner(opp.getOwner(), currentUser)) {
            throw new AccessDeniedException("You can only move deals you manage.");
        }

        if (request.stage() == opp.getStage()) {
            throw new BusinessRuleException("The deal is already in " + opp.getStage().name().toLowerCase() + ".");
        }

        boolean reopening = !opp.getStage().isOpen();
        if (reopening && !isAdmin(currentUser)) {
            throw new AccessDeniedException("Only Admins can reopen a won or lost deal.");
        }

        LocalDate today = LocalDate.now();

        if (request.stage() == OpportunityStage.WON) {
            if (request.finalValue() == null || request.finalValue().compareTo(BigDecimal.ZERO) <= 0) {
                throw new FieldValidationException("finalValue", "Enter the final value above zero.");
            }
            if (request.closedDate() == null) {
                throw new FieldValidationException("closedDate", "Choose the date it was signed.");
            }
            if (request.closedDate().isAfter(today)) {
                throw new FieldValidationException("closedDate", "The signed date can't be in the future.");
            }
        }

        if (request.stage() == OpportunityStage.LOST && request.lostReason() == null) {
            throw new FieldValidationException("lostReason", "Choose why the deal was lost.");
        }

        OpportunityStage from = opp.getStage();
        if (reopening) {
            opp.setFinalValue(null);
            opp.setClosedDate(null);
            opp.setLostReason(null);
        }

        opp.setStage(request.stage());
        if (request.stage() == OpportunityStage.PROPOSAL && opp.getProposalDate() == null) {
            opp.setProposalDate(today);
        }

        if (request.stage() == OpportunityStage.WON) {
            opp.setFinalValue(request.finalValue());
            opp.setClosedDate(request.closedDate());
        }

        if (request.stage() == OpportunityStage.LOST) {
            opp.setLostReason(request.lostReason());
            opp.setClosedDate(request.closedDate() != null ? request.closedDate() : today);
        }

        opp.setStageChangedDate(today);
        opp.setUpdatedByUser(currentUser);
        opp.setUpdatedDate(today);

        Opportunity saved = opportunityRepository.save(opp);

        OpportunityStageHistory history = OpportunityStageHistory.builder()
                .opportunity(saved)
                .fromStage(from)
                .toStage(request.stage())
                .changedBy(currentUser)
                .changedDate(Instant.now())
                .note(request.note() != null ? request.note().trim() : null)
                .build();
        opportunityStageHistoryRepository.save(history);

        return toOpportunityResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<StageHistoryResponse> getHistory(UUID id) {
        if (!opportunityRepository.existsById(id)) {
            throw new ResourceNotFoundException("Opportunity not found with id: " + id);
        }

        return opportunityStageHistoryRepository.findByOpportunityIdOrderByChangedDateDesc(id).stream()
                .map(h -> new StageHistoryResponse(
                        h.getId(),
                        h.getFromStage(),
                        h.getToStage(),
                        h.getChangedBy() != null ? h.getChangedBy().getId() : null,
                        h.getChangedBy() != null ? h.getChangedBy().getName() : "Unknown user",
                        h.getChangedDate(),
                        h.getNote()
                ))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void deleteOpportunity(UUID id, UserPrincipal principal) {
        Opportunity opp = opportunityRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Opportunity not found with id: " + id));

        User currentUser = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (!canManageOwner(opp.getOwner(), currentUser)) {
            throw new AccessDeniedException("You can only delete deals you manage.");
        }

        opportunityStageHistoryRepository.deleteByOpportunityId(id);
        opportunityRepository.delete(opp);
    }

    private List<OpportunityResponse> filterDeals(
            List<Opportunity> deals,
            String q,
            String ownerId,
            UUID businessLineId,
            UUID serviceId,
            UUID accountId,
            UUID contactId,
            Integer closedWithinDays,
            UserPrincipal principal
    ) {
        LocalDate today = LocalDate.now();
        UUID effectiveOwnerId = null;
        if ("me".equalsIgnoreCase(ownerId) && principal != null) {
            effectiveOwnerId = principal.getId();
        } else if (ownerId != null && !ownerId.isBlank() && !"ALL".equalsIgnoreCase(ownerId)) {
            try {
                effectiveOwnerId = UUID.fromString(ownerId.trim());
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("Invalid owner UUID format: " + ownerId);
            }
        }

        final UUID targetOwner = effectiveOwnerId;
        final String search = (q != null && !q.trim().isBlank()) ? q.toLowerCase().trim() : null;

        return deals.stream()
                .map(this::toOpportunityResponse)
                .filter(o -> targetOwner == null || (o.ownerId() != null && o.ownerId().equals(targetOwner)))
                .filter(o -> businessLineId == null || (o.businessLineId() != null && o.businessLineId().equals(businessLineId)))
                .filter(o -> serviceId == null || (o.serviceId() != null && o.serviceId().equals(serviceId)))
                .filter(o -> accountId == null || (o.accountId() != null && o.accountId().equals(accountId)))
                .filter(o -> contactId == null || (o.contactId() != null && o.contactId().equals(contactId)))
                .filter(o -> {
                    if (search == null) return true;
                    return (o.name() != null && o.name().toLowerCase().contains(search))
                            || (o.accountName() != null && o.accountName().toLowerCase().contains(search))
                            || (o.contactName() != null && o.contactName().toLowerCase().contains(search));
                })
                .filter(o -> {
                    if (closedWithinDays == null) return true;
                    if (o.stage().isOpen()) return true;
                    if (o.closedDate() == null) return false;
                    return !o.closedDate().isBefore(today.minusDays(closedWithinDays))
                            && !o.closedDate().isAfter(today);
                })
                .collect(Collectors.toList());
    }

    private OpportunityResponse toOpportunityResponse(Opportunity opp) {
        LocalDate today = LocalDate.now();
        int effProb;
        if (opp.getStage() == OpportunityStage.WON) {
            effProb = 100;
        } else if (opp.getStage() == OpportunityStage.LOST) {
            effProb = 0;
        } else if (opp.getProbability() != null) {
            effProb = opp.getProbability();
        } else {
            effProb = opp.getStage().getDefaultProbability();
        }

        BigDecimal val;
        if (opp.getStage() == OpportunityStage.WON && opp.getFinalValue() != null) {
            val = opp.getFinalValue();
        } else {
            val = opp.getEstimatedValue() != null ? opp.getEstimatedValue() : BigDecimal.ZERO;
        }

        BigDecimal weightedVal = val.multiply(BigDecimal.valueOf(effProb))
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);

        long daysInStage = opp.getStageChangedDate() != null
                ? Math.max(0, ChronoUnit.DAYS.between(opp.getStageChangedDate(), today))
                : 0;

        boolean isStale = opp.getStage().isOpen() && daysInStage > 30;

        LocalDate nextFollowUpDate = null;
        if (opp.getContact() != null) {
            List<FollowUp> followUps = followUpRepository.findByContactIdOrderByDueDateAsc(opp.getContact().getId());
            nextFollowUpDate = followUps.stream()
                    .filter(f -> !Boolean.TRUE.equals(f.getIsDone()))
                    .map(FollowUp::getDueDate)
                    .filter(Objects::nonNull)
                    .findFirst()
                    .orElse(null);
        }

        Account account = opp.getAccount();
        UUID businessLineId = opp.getBusinessLine() != null
                ? opp.getBusinessLine().getId()
                : (account != null && account.getBusinessLineEntity() != null ? account.getBusinessLineEntity().getId() : null);
        String businessLineName = opp.getBusinessLine() != null
                ? opp.getBusinessLine().getName()
                : (account != null && account.getBusinessLineEntity() != null ? account.getBusinessLineEntity().getName() : (account != null ? account.getBusinessLine() : null));

        UUID serviceId = account != null && account.getService() != null
                ? account.getService().getId()
                : (opp.getService() != null ? opp.getService().getId() : null);
        String serviceName = account != null && account.getService() != null
                ? account.getService().getName()
                : (opp.getService() != null ? opp.getService().getName() : null);

        DealSide dealSide = account != null ? account.getDealSide() : null;

        return new OpportunityResponse(
                opp.getId(),
                opp.getName(),
                account != null ? account.getId() : null,
                account != null ? account.getName() : "Unknown Account",
                opp.getContact() != null ? opp.getContact().getId() : null,
                opp.getContact() != null ? opp.getContact().getName() : "Unknown Contact",
                businessLineId,
                businessLineName,
                serviceId,
                serviceName,
                opp.getOwner() != null ? opp.getOwner().getId() : null,
                opp.getOwner() != null ? opp.getOwner().getName() : "Unknown User",
                opp.getOwner() != null ? opp.getOwner().getManagerId() : null,
                dealSide,
                opp.getStage(),
                opp.getProbability(),
                effProb,
                opp.getEstimatedValue(),
                opp.getFinalValue(),
                val,
                weightedVal,
                opp.getExpectedCloseDate(),
                opp.getProposalDate(),
                opp.getClosedDate(),
                opp.getLostReason(),
                opp.getStageChangedDate(),
                daysInStage,
                isStale,
                nextFollowUpDate,
                opp.getNote(),
                opp.getCreatedByUser() != null ? opp.getCreatedByUser().getId() : null,
                opp.getCreatedByUser() != null ? opp.getCreatedByUser().getName() : null,
                opp.getCreatedDate(),
                opp.getUpdatedByUser() != null ? opp.getUpdatedByUser().getId() : null,
                opp.getUpdatedByUser() != null ? opp.getUpdatedByUser().getName() : null,
                opp.getUpdatedDate()
        );
    }

    private boolean canManageOwner(User owner, User user) {
        if (user.getRole() == Role.ADMIN || user.getRole() == Role.SUPER_ADMIN) {
            return true;
        }
        return owner != null && owner.getId().equals(user.getId());
    }

    private boolean isAdmin(User user) {
        return user.getRole() == Role.ADMIN || user.getRole() == Role.SUPER_ADMIN;
    }

    private Comparator<OpportunityResponse> buildComparator(Sort sort) {
        Comparator<OpportunityResponse> comparator = null;
        for (Sort.Order order : sort) {
            Comparator<OpportunityResponse> fieldComp = switch (order.getProperty()) {
                case "estimatedValue" -> Comparator.comparing(OpportunityResponse::estimatedValue, Comparator.nullsLast(Comparator.naturalOrder()));
                case "value", "valueThb" -> Comparator.comparing(OpportunityResponse::value, Comparator.nullsLast(Comparator.naturalOrder()));
                case "name" -> Comparator.comparing(OpportunityResponse::name, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER));
                case "stageChangedDate" -> Comparator.comparing(OpportunityResponse::stageChangedDate, Comparator.nullsLast(Comparator.naturalOrder()));
                case "updatedDate" -> Comparator.comparing(OpportunityResponse::updatedDate, Comparator.nullsLast(Comparator.naturalOrder()));
                default -> Comparator.comparing(OpportunityResponse::expectedCloseDate, Comparator.nullsLast(Comparator.naturalOrder()));
            };
            if (order.isDescending()) {
                fieldComp = fieldComp.reversed();
            }
            comparator = (comparator == null) ? fieldComp : comparator.thenComparing(fieldComp);
        }
        return comparator != null ? comparator : Comparator.comparing(OpportunityResponse::expectedCloseDate);
    }
}
