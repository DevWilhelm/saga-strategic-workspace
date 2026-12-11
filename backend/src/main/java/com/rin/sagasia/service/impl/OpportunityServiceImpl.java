package com.rin.sagasia.service.impl;

import java.util.HashMap;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Path;
import org.springframework.data.jpa.domain.Specification;
import com.rin.sagasia.dto.ChangeStageRequest;
import com.rin.sagasia.dto.CreateOpportunityRequest;
import com.rin.sagasia.dto.OpportunityResponse;
import com.rin.sagasia.dto.PipelineBoardResponse;
import com.rin.sagasia.dto.PipelineColumnResponse;
import com.rin.sagasia.dto.PipelineSummaryResponse;
import com.rin.sagasia.dto.StageHistoryResponse;
import com.rin.sagasia.dto.UpdateOpportunityRequest;
import com.rin.sagasia.entity.Account;
import com.rin.sagasia.entity.BusinessLine;
import com.rin.sagasia.entity.Contact;
import com.rin.sagasia.entity.FollowUp;
import com.rin.sagasia.entity.Opportunity;
import com.rin.sagasia.entity.OpportunityStageHistory;
import com.rin.sagasia.entity.Service;
import com.rin.sagasia.entity.User;
import com.rin.sagasia.enums.AccountStatus;
import com.rin.sagasia.enums.ContactStatus;
import com.rin.sagasia.enums.DealSide;
import com.rin.sagasia.enums.OpportunityStage;
import com.rin.sagasia.enums.PipelineKind;
import com.rin.sagasia.enums.Role;
import com.rin.sagasia.exception.BusinessConflictException;
import com.rin.sagasia.exception.BusinessRuleException;
import com.rin.sagasia.exception.FieldValidationException;
import com.rin.sagasia.exception.ResourceNotFoundException;
import com.rin.sagasia.repository.AccountRepository;
import com.rin.sagasia.repository.BusinessLineRepository;
import com.rin.sagasia.repository.ContactRepository;
import com.rin.sagasia.repository.FollowUpRepository;
import com.rin.sagasia.repository.OpportunityRepository;
import com.rin.sagasia.repository.OpportunityStageHistoryRepository;
import com.rin.sagasia.repository.ServiceRepository;
import com.rin.sagasia.repository.UserRepository;
import com.rin.sagasia.security.OwnershipPolicy;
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
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

@org.springframework.stereotype.Service
@RequiredArgsConstructor
public class OpportunityServiceImpl implements OpportunityService {

    private static final List<OpportunityStage> OPEN_STAGES_ALL = List.of(
            OpportunityStage.OUTREACH,
            OpportunityStage.CALL_SETUP,
            OpportunityStage.MEETING,
            OpportunityStage.QUALIFIED,
            OpportunityStage.PROPOSAL,
            OpportunityStage.NEGOTIATION
    );

    private final OpportunityRepository opportunityRepository;
    private final OpportunityStageHistoryRepository opportunityStageHistoryRepository;
    private final AccountRepository accountRepository;
    private final ContactRepository contactRepository;
    private final BusinessLineRepository businessLineRepository;
    private final ServiceRepository serviceRepository;
    private final UserRepository userRepository;
    private final FollowUpRepository followUpRepository;

    @Override
    @Transactional(readOnly = true)
    public Page<OpportunityResponse> getOpportunities(
            PipelineKind pipeline,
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
        List<Opportunity> allDeals = opportunityRepository.findAll(dealPrefilter(pipeline, ownerId, accountId, contactId, closedWithinDays, principal));
        List<OpportunityResponse> filtered = filterDeals(allDeals, pipeline, q, ownerId, businessLineId, serviceId, accountId, contactId, closedWithinDays, principal);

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
            PipelineKind pipeline,
            String q,
            String ownerId,
            UUID businessLineId,
            UUID serviceId,
            UUID accountId,
            UUID contactId,
            Integer closedWithinDays,
            UserPrincipal principal
    ) {
        // No default limit: Won/Lost deals of any date count unless the caller asks for a window (SPEC.md, section 13).
        Integer window = (closedWithinDays != null && closedWithinDays > 0) ? closedWithinDays : null;
        List<Opportunity> allDeals = opportunityRepository.findAll(dealPrefilter(pipeline, ownerId, accountId, contactId, window, principal));
        List<OpportunityResponse> filtered = filterDeals(allDeals, pipeline, q, ownerId, businessLineId, serviceId, accountId, contactId, window, principal);

        PipelineKind targetPipeline = pipeline != null ? pipeline : PipelineKind.GENERAL;
        List<OpportunityStage> targetStages = OpportunityStage.stagesOf(targetPipeline);

        List<PipelineColumnResponse> columns = new ArrayList<>();
        for (OpportunityStage stage : targetStages) {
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
            PipelineKind pipeline,
            String q,
            String ownerId,
            UUID businessLineId,
            UUID serviceId,
            UUID accountId,
            UUID contactId,
            Integer closedWithinDays,
            UserPrincipal principal
    ) {
        // No default limit: Won/Lost deals of any date count unless the caller asks for a window (SPEC.md, section 13).
        Integer window = (closedWithinDays != null && closedWithinDays > 0) ? closedWithinDays : null;
        List<Opportunity> allDeals = opportunityRepository.findAll(dealPrefilter(pipeline, ownerId, accountId, contactId, window, principal));
        List<OpportunityResponse> filtered = filterDeals(allDeals, pipeline, q, ownerId, businessLineId, serviceId, accountId, contactId, window, principal);

        PipelineKind targetPipeline = pipeline != null ? pipeline : PipelineKind.GENERAL;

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

        long unpricedCount = 0;
        double openProjectValue = 0.0;
        if (targetPipeline == PipelineKind.FA) {
            unpricedCount = openDeals.stream()
                    .filter(o -> o.projectFee() == null || o.commissionPercent() == null)
                    .count();
            openProjectValue = openDeals.stream()
                    .mapToDouble(o -> o.projectValue() != null ? o.projectValue().doubleValue() : 0.0)
                    .sum();
        }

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
                window,
                unpricedCount,
                openProjectValue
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
        PipelineKind pipeline = request.pipeline() != null ? request.pipeline() : PipelineKind.GENERAL;
        boolean isFa = pipeline == PipelineKind.FA;

        Contact contact = contactRepository.findById(request.contactId())
                .orElseThrow(() -> new ResourceNotFoundException("Contact not found with id: " + request.contactId()));

        if (!isFa && (contact.getStage() == null || !"INTERVIEWED".equalsIgnoreCase(contact.getStage()))) {
            throw new BusinessRuleException("Only interviewed contacts can move to the pipeline. Mark the contact as interviewed first.");
        }
        if (Boolean.TRUE.equals(contact.getIsClosed()) || contact.getStatus() != ContactStatus.ACTIVE) {
            throw new BusinessRuleException("This contact is closed or inactive. Reopen it before adding a deal.");
        }

        Account account = contact.getCompany();
        if (account == null || account.getStatus() != AccountStatus.ACTIVE) {
            throw new BusinessRuleException("This contact's account is inactive. Activate the account before adding a deal.");
        }

        User currentUser = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (!OwnershipPolicy.canManage(principal, contact.getOwner())) {
            throw new AccessDeniedException("You can only add deals for contacts you manage.");
        }

        User owner = contact.getOwner();
        if (request.ownerId() != null) {
            User requestedOwner = userRepository.findById(request.ownerId())
                    .orElseThrow(() -> new ResourceNotFoundException("Owner not found with id: " + request.ownerId()));
            if (!OwnershipPolicy.canAssignOwner(principal, contact.getOwner(), requestedOwner)) {
                throw new AccessDeniedException("You can only give a deal to yourself or your own team.");
            }
            owner = requestedOwner;
        }

        BusinessLine businessLine = null;
        Service service = null;

        if (isFa) {
            List<Map<String, String>> valErrors = new ArrayList<>();
            if (request.projectValue() != null && request.projectValue().compareTo(BigDecimal.ZERO) <= 0) {
                valErrors.add(Map.of("field", "projectValue", "message", "Enter a project value above zero, or leave it empty."));
            }
            if (request.projectFee() != null && request.projectFee().compareTo(BigDecimal.ZERO) <= 0) {
                valErrors.add(Map.of("field", "projectFee", "message", "Enter a project fee above zero, or leave it empty."));
            }
            if (request.commissionPercent() != null && (request.commissionPercent().compareTo(BigDecimal.ZERO) <= 0 || request.commissionPercent().compareTo(new BigDecimal("100")) > 0)) {
                valErrors.add(Map.of("field", "commissionPercent", "message", "Enter a share from 0 to 100, or leave it empty."));
            }
            if (!valErrors.isEmpty()) {
                throw new FieldValidationException(valErrors);
            }

            businessLine = businessLineRepository.findByUsesFaPipelineTrue()
                    .or(() -> businessLineRepository.findByNameIgnoreCase("Financial / M&A"))
                    .orElseGet(() -> businessLineRepository.findAll().stream().findFirst().orElse(null));

            if (!Boolean.TRUE.equals(request.allowDuplicate())) {
                boolean hasOpenFa = opportunityRepository.existsByAccountIdAndPipelineAndStageIn(
                        account.getId(),
                        PipelineKind.FA,
                        OPEN_STAGES_ALL
                );
                if (hasOpenFa) {
                    throw new BusinessConflictException("contactId", account.getName() + " already has an open FA deal.");
                }
            }
        } else {
            UUID targetBlId = request.resolvedBusinessLineId();
            if (targetBlId == null) {
                throw new FieldValidationException("businessLineId", "Choose a service.");
            }

            businessLine = businessLineRepository.findById(targetBlId).orElse(null);
            service = serviceRepository.findById(targetBlId).orElse(null);

            if (businessLine == null && service == null) {
                throw new ResourceNotFoundException("Service/Business line not found with id: " + targetBlId);
            }

            if (businessLine != null && Boolean.TRUE.equals(businessLine.getUsesFaPipeline())) {
                throw new FieldValidationException("businessLineId", "Choose a service.");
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

            if (request.estimatedValue() == null || request.estimatedValue().compareTo(BigDecimal.ZERO) <= 0) {
                throw new FieldValidationException("estimatedValue", "Enter an estimated value above zero.");
            }
            if (request.expectedCloseDate() == null) {
                throw new FieldValidationException("expectedCloseDate", "Choose an expected close date.");
            }

            if (!Boolean.TRUE.equals(request.allowDuplicate())) {
                if (businessLine != null && opportunityRepository.existsByAccountIdAndBusinessLineIdAndStageIn(account.getId(), businessLine.getId(), OPEN_STAGES_ALL)) {
                    throw new BusinessConflictException("businessLineId", account.getName() + " already has an open deal for this service.");
                }
                if (service != null && opportunityRepository.existsByAccountIdAndServiceIdAndStageIn(account.getId(), service.getId(), OPEN_STAGES_ALL)) {
                    throw new BusinessConflictException("serviceId", account.getName() + " already has an open deal for this service.");
                }
            }
        }

        OpportunityStage startStage;
        if (isFa) {
            if (request.stage() != null && request.stage().isOpen() && OpportunityStage.stagesOf(PipelineKind.FA).contains(request.stage())) {
                startStage = request.stage();
            } else {
                startStage = OpportunityStage.OUTREACH;
            }
        } else {
            startStage = OpportunityStage.QUALIFIED;
        }

        BigDecimal estValue;
        if (isFa) {
            BigDecimal comm = faCommission(request.projectFee(), request.commissionPercent());
            estValue = comm != null ? comm : BigDecimal.ZERO;
        } else {
            estValue = request.estimatedValue();
        }

        LocalDate today = LocalDate.now();
        String serviceSoldName = businessLine != null ? businessLine.getName() : (service != null ? service.getName() : "Service");
        String name = (request.name() != null && !request.name().trim().isBlank())
                ? request.name().trim()
                : (account.getName() + " – " + serviceSoldName);

        Opportunity opp = Opportunity.builder()
                .pipeline(pipeline)
                .name(name)
                .account(account)
                .contact(contact)
                .businessLine(businessLine)
                .service(service)
                .owner(owner)
                .stage(startStage)
                .probability(request.probability())
                .estimatedValue(estValue)
                .finalValue(null)
                .projectValue(isFa ? request.projectValue() : null)
                .projectFee(isFa ? request.projectFee() : null)
                .commissionPercent(isFa ? request.commissionPercent() : null)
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
                .toStage(startStage)
                .changedBy(currentUser)
                .changedDate(Instant.now())
                .note(null)
                .build();
        opportunityStageHistoryRepository.save(history);

        if (!isFa && !"INTERVIEWED".equalsIgnoreCase(account.getStage())) {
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

        if (!OwnershipPolicy.canManage(principal, opp.getOwner())) {
            throw new AccessDeniedException("You can only edit deals you manage.");
        }

        boolean isClosedDeal = !opp.getStage().isOpen();
        if (isClosedDeal) {
            boolean onlyNote = (request.name() == null && request.businessLineId() == null && request.serviceId() == null
                    && request.estimatedValue() == null && request.expectedCloseDate() == null
                    && request.probability() == null && request.ownerId() == null
                    && request.projectValue() == null && request.projectFee() == null && request.commissionPercent() == null);
            if (!onlyNote) {
                throw new BusinessRuleException("Won and lost deals are locked. Only the note can change.");
            }
        }

        boolean isFa = opp.getPipeline() == PipelineKind.FA;

        if (request.name() != null) opp.setName(request.name().trim());

        if (isFa) {
            List<Map<String, String>> valErrors = new ArrayList<>();
            if (request.projectValue() != null && request.projectValue().compareTo(BigDecimal.ZERO) <= 0) {
                valErrors.add(Map.of("field", "projectValue", "message", "Enter a project value above zero, or leave it empty."));
            }
            if (request.projectFee() != null && request.projectFee().compareTo(BigDecimal.ZERO) <= 0) {
                valErrors.add(Map.of("field", "projectFee", "message", "Enter a project fee above zero, or leave it empty."));
            }
            if (request.commissionPercent() != null && (request.commissionPercent().compareTo(BigDecimal.ZERO) <= 0 || request.commissionPercent().compareTo(new BigDecimal("100")) > 0)) {
                valErrors.add(Map.of("field", "commissionPercent", "message", "Enter a share from 0 to 100, or leave it empty."));
            }
            if (!valErrors.isEmpty()) {
                throw new FieldValidationException(valErrors);
            }

            if (request.projectValue() != null) opp.setProjectValue(request.projectValue());
            if (request.projectFee() != null) opp.setProjectFee(request.projectFee());
            if (request.commissionPercent() != null) opp.setCommissionPercent(request.commissionPercent());

            if (opp.getStage().isOpen()) {
                BigDecimal comm = faCommission(opp.getProjectFee(), opp.getCommissionPercent());
                opp.setEstimatedValue(comm != null ? comm : BigDecimal.ZERO);
            }
        } else {
            UUID updateBlId = request.resolvedBusinessLineId();
            if (updateBlId != null) {
                BusinessLine bl = businessLineRepository.findById(updateBlId).orElse(null);
                if (bl != null) opp.setBusinessLine(bl);
                Service srv = serviceRepository.findById(updateBlId).orElse(null);
                if (srv != null) opp.setService(srv);
            }
            if (request.estimatedValue() != null) opp.setEstimatedValue(request.estimatedValue());
        }

        if (request.expectedCloseDate() != null) opp.setExpectedCloseDate(request.expectedCloseDate());
        if (request.probability() != null) opp.setProbability(request.probability());

        if (request.ownerId() != null && !request.ownerId().equals(opp.getOwner().getId())) {
            User newOwner = userRepository.findById(request.ownerId())
                    .orElseThrow(() -> new ResourceNotFoundException("Owner not found with id: " + request.ownerId()));
            if (!OwnershipPolicy.canAssignOwner(principal, opp.getOwner(), newOwner)) {
                throw new AccessDeniedException("You can only give a deal to yourself or your own team.");
            }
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

        if (!OwnershipPolicy.canManage(principal, opp.getOwner())) {
            throw new AccessDeniedException("You can only move deals you manage.");
        }

        PipelineKind pipeline = opp.getPipeline() != null ? opp.getPipeline() : PipelineKind.GENERAL;
        if (!OpportunityStage.stagesOf(pipeline).contains(request.stage())) {
            throw new FieldValidationException("stage", "Choose a stage.");
        }

        if (request.stage() == opp.getStage()) {
            throw new BusinessRuleException("The deal is already in " + opp.getStage().name().toLowerCase() + ".");
        }

        boolean reopening = !opp.getStage().isOpen();
        if (reopening && !isAdmin(currentUser)) {
            throw new AccessDeniedException("Only Admins can reopen a won or lost deal.");
        }

        LocalDate today = LocalDate.now();
        boolean isFa = pipeline == PipelineKind.FA;

        if (request.stage() == OpportunityStage.WON) {
            List<Map<String, String>> wonErrors = new ArrayList<>();
            if (isFa) {
                if (request.projectFee() == null || request.projectFee().compareTo(BigDecimal.ZERO) <= 0) {
                    wonErrors.add(Map.of("field", "projectFee", "message", "Enter the final project fee above zero."));
                }
                if (request.commissionPercent() == null || request.commissionPercent().compareTo(BigDecimal.ZERO) <= 0 || request.commissionPercent().compareTo(new BigDecimal("100")) > 0) {
                    wonErrors.add(Map.of("field", "commissionPercent", "message", "Enter the final share from 0 to 100."));
                }
            } else {
                if (request.finalValue() == null || request.finalValue().compareTo(BigDecimal.ZERO) <= 0) {
                    wonErrors.add(Map.of("field", "finalValue", "message", "Enter the final value above zero."));
                }
            }
            if (request.closedDate() == null) {
                wonErrors.add(Map.of("field", "closedDate", "message", "Choose the date it was signed."));
            } else if (request.closedDate().isAfter(today)) {
                wonErrors.add(Map.of("field", "closedDate", "message", "The signed date can't be in the future."));
            }
            if (!wonErrors.isEmpty()) {
                throw new FieldValidationException(wonErrors);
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
            if (isFa) {
                BigDecimal comm = faCommission(opp.getProjectFee(), opp.getCommissionPercent());
                opp.setEstimatedValue(comm != null ? comm : BigDecimal.ZERO);
            }
        }

        opp.setStage(request.stage());
        if (request.stage() == OpportunityStage.PROPOSAL && opp.getProposalDate() == null) {
            opp.setProposalDate(today);
        }

        if (request.stage() == OpportunityStage.WON) {
            if (isFa) {
                opp.setProjectFee(request.projectFee());
                opp.setCommissionPercent(request.commissionPercent());
                BigDecimal comm = faCommission(request.projectFee(), request.commissionPercent());
                opp.setEstimatedValue(comm != null ? comm : BigDecimal.ZERO);
                opp.setFinalValue(opp.getEstimatedValue());
            } else {
                opp.setFinalValue(request.finalValue());
            }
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

        if (!OwnershipPolicy.canManage(principal, opp.getOwner())) {
            throw new AccessDeniedException("You can only delete deals you manage.");
        }

        if (!opp.getStage().isOpen() && !isAdmin(currentUser)) {
            throw new AccessDeniedException("Only Admins can delete a won or lost deal.");
        }

        opportunityStageHistoryRepository.deleteByOpportunityId(id);
        opportunityRepository.delete(opp);
    }

    private BigDecimal faCommission(BigDecimal projectFee, BigDecimal commissionPercent) {
        if (projectFee == null || commissionPercent == null) {
            return null;
        }
        return projectFee.multiply(commissionPercent)
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
    }

    /**
     * The filters that map one-to-one onto deal columns, applied in SQL so the list, board and
     * summary don't load every deal ever made. filterDeals still applies all filters afterwards.
     */
    private Specification<Opportunity> dealPrefilter(PipelineKind pipeline, String ownerId, UUID accountId,
                                                     UUID contactId, Integer closedWithinDays, UserPrincipal principal) {
        PipelineKind target = pipeline != null ? pipeline : PipelineKind.GENERAL;
        UUID owner = null;
        if ("me".equalsIgnoreCase(ownerId) && principal != null) {
            owner = principal.getId();
        } else if (ownerId != null && !ownerId.isBlank() && !"ALL".equalsIgnoreCase(ownerId)) {
            try {
                owner = UUID.fromString(ownerId.trim());
            } catch (IllegalArgumentException ignored) {
                // filterDeals reports the bad id
            }
        }
        final UUID ownerFilter = owner;
        LocalDate today = LocalDate.now();
        return (root, query, cb) -> {
            List<Predicate> where = new ArrayList<>();
            Path<PipelineKind> pipelinePath = root.get("pipeline");
            where.add(target == PipelineKind.GENERAL
                    ? cb.or(cb.equal(pipelinePath, PipelineKind.GENERAL), cb.isNull(pipelinePath))
                    : cb.equal(pipelinePath, target));
            if (ownerFilter != null) {
                where.add(cb.equal(root.get("owner").get("id"), ownerFilter));
            }
            if (accountId != null) {
                where.add(cb.equal(root.get("account").get("id"), accountId));
            }
            if (contactId != null) {
                where.add(cb.equal(root.get("contact").get("id"), contactId));
            }
            if (closedWithinDays != null) {
                Path<LocalDate> closed = root.get("closedDate");
                where.add(cb.or(
                        cb.not(root.get("stage").in(OpportunityStage.WON, OpportunityStage.LOST)),
                        cb.and(cb.isNotNull(closed), cb.between(closed, today.minusDays(closedWithinDays), today))));
            }
            return cb.and(where.toArray(new Predicate[0]));
        };
    }

    /** contactId -> earliest open due date, for every contact on these deals (batches of 1,000). */
    private Map<UUID, LocalDate> nextDueByContact(List<Opportunity> deals) {
        List<UUID> contactIds = deals.stream()
                .map(Opportunity::getContact)
                .filter(Objects::nonNull)
                .map(c -> c.getId())
                .distinct()
                .toList();
        Map<UUID, LocalDate> result = new HashMap<>();
        for (int i = 0; i < contactIds.size(); i += 1000) {
            for (Object[] row : followUpRepository.findNextDueDateByContactIds(
                    contactIds.subList(i, Math.min(i + 1000, contactIds.size())))) {
                result.put((UUID) row[0], (LocalDate) row[1]);
            }
        }
        return result;
    }

    private List<OpportunityResponse> filterDeals(
            List<Opportunity> deals,
            PipelineKind pipeline,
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
        PipelineKind targetPipeline = pipeline != null ? pipeline : PipelineKind.GENERAL;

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

        Map<UUID, LocalDate> nextDueByContact = nextDueByContact(deals);
        return deals.stream()
                .filter(o -> (o.getPipeline() != null ? o.getPipeline() : PipelineKind.GENERAL) == targetPipeline)
                .map(o -> toOpportunityResponse(o, nextDueByContact))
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
        return toOpportunityResponse(opp, null);
    }

    /**
     * @param nextDueByContact next due date per contact, prefetched for a list of deals;
     *                         null to look it up for this one deal.
     */
    private OpportunityResponse toOpportunityResponse(Opportunity opp, Map<UUID, LocalDate> nextDueByContact) {
        LocalDate today = LocalDate.now();
        PipelineKind pipeline = opp.getPipeline() != null ? opp.getPipeline() : PipelineKind.GENERAL;

        int effProb;
        if (opp.getStage() == OpportunityStage.WON) {
            effProb = 100;
        } else if (opp.getStage() == OpportunityStage.LOST) {
            effProb = 0;
        } else if (opp.getProbability() != null) {
            effProb = opp.getProbability();
        } else {
            effProb = opp.getStage().getDefaultProbability(pipeline);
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
        if (opp.getContact() != null && nextDueByContact != null) {
            nextFollowUpDate = nextDueByContact.get(opp.getContact().getId());
        } else if (opp.getContact() != null) {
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
                pipeline,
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
                opp.getProjectValue(),
                opp.getProjectFee(),
                opp.getCommissionPercent(),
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
