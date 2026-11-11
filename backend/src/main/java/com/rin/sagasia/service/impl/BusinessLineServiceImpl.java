package com.rin.sagasia.service.impl;

import com.rin.sagasia.dto.BusinessLineOptionResponse;
import com.rin.sagasia.dto.BusinessLineResponse;
import com.rin.sagasia.dto.CreateBusinessLineRequest;
import com.rin.sagasia.dto.PaginatedBusinessLinesResponse;
import com.rin.sagasia.dto.UpdateBusinessLineRequest;
import com.rin.sagasia.entity.BusinessLine;
import com.rin.sagasia.entity.User;
import com.rin.sagasia.enums.CommonStatus;
import com.rin.sagasia.exception.BusinessConflictException;
import com.rin.sagasia.exception.ResourceNotFoundException;
import com.rin.sagasia.repository.AccountRepository;
import com.rin.sagasia.repository.BusinessLineRepository;
import com.rin.sagasia.repository.OpportunityRepository;
import com.rin.sagasia.repository.UserRepository;
import com.rin.sagasia.security.UserPrincipal;
import com.rin.sagasia.service.BusinessLineService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class BusinessLineServiceImpl implements BusinessLineService {

    private final BusinessLineRepository businessLineRepository;
    private final AccountRepository accountRepository;
    private final OpportunityRepository opportunityRepository;
    private final UserRepository userRepository;

    @Override
    @Transactional(readOnly = true)
    public PaginatedBusinessLinesResponse getBusinessLines(
            String q,
            String status,
            String hasDealSide,
            int page,
            int size,
            String sort
    ) {
        List<BusinessLine> all = businessLineRepository.findAll();

        String query = (q != null) ? q.trim().toLowerCase() : "";
        List<BusinessLine> filtered = all.stream()
                .filter(bl -> {
                    if (!query.isEmpty()) {
                        boolean matchName = bl.getName() != null && bl.getName().toLowerCase().contains(query);
                        boolean matchDesc = bl.getDescription() != null && bl.getDescription().toLowerCase().contains(query);
                        if (!matchName && !matchDesc) return false;
                    }
                    if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
                        if (!bl.getStatus().name().equalsIgnoreCase(status.trim())) return false;
                    }
                    if (hasDealSide != null && !hasDealSide.isBlank() && !"ALL".equalsIgnoreCase(hasDealSide)) {
                        boolean wantDealSide = "true".equalsIgnoreCase(hasDealSide.trim()) || "ENABLED".equalsIgnoreCase(hasDealSide.trim());
                        if (!Boolean.valueOf(wantDealSide).equals(bl.getHasDealSide())) return false;
                    }
                    return true;
                })
                .toList();

        List<BusinessLineResponse> enriched = new ArrayList<>(filtered.stream()
                .map(bl -> {
                    long count = accountRepository.countByBusinessLineIdOrName(bl.getId(), bl.getName());
                    return toResponse(bl, count);
                })
                .toList());

        // Sort
        String sortParam = (sort != null && !sort.isBlank()) ? sort : "name,asc";
        String[] parts = sortParam.split(",");
        String sortField = parts[0].trim();
        boolean isDesc = parts.length > 1 && parts[1].trim().equalsIgnoreCase("desc");

        Comparator<BusinessLineResponse> comparator = switch (sortField) {
            case "accountCount" -> Comparator.comparing(BusinessLineResponse::accountCount, Comparator.nullsLast(Long::compareTo));
            case "updatedDate", "updatedAt" -> Comparator.comparing(
                    r -> r.updatedAt() != null ? r.updatedAt() : Instant.EPOCH,
                    Comparator.nullsLast(Instant::compareTo)
            );
            case "createdDate", "createdAt" -> Comparator.comparing(
                    r -> r.createdAt() != null ? r.createdAt() : Instant.EPOCH,
                    Comparator.nullsLast(Instant::compareTo)
            );
            default -> Comparator.comparing(BusinessLineResponse::name, String.CASE_INSENSITIVE_ORDER);
        };

        if (isDesc) {
            comparator = comparator.reversed();
        }
        enriched.sort(comparator);

        long totalElements = enriched.size();
        int pageSize = Math.max(1, size);
        int totalPages = (int) Math.ceil((double) totalElements / pageSize);
        int fromIndex = Math.min(Math.max(0, page) * pageSize, (int) totalElements);
        int toIndex = Math.min(fromIndex + pageSize, (int) totalElements);
        List<BusinessLineResponse> content = enriched.subList(fromIndex, toIndex);

        return new PaginatedBusinessLinesResponse(content, page, pageSize, totalElements, totalPages);
    }

    @Override
    @Transactional(readOnly = true)
    public List<BusinessLineOptionResponse> getBusinessLineOptions() {
        return businessLineRepository.findByStatusOrderByNameAsc(CommonStatus.ACTIVE).stream()
                .map(bl -> new BusinessLineOptionResponse(bl.getId(), bl.getName(), bl.getHasDealSide(), bl.getUsesFaPipeline()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public BusinessLineResponse getBusinessLineById(String id) {
        UUID lineId = parseId(id);
        BusinessLine bl = businessLineRepository.findById(lineId)
                .orElseThrow(() -> new ResourceNotFoundException("Business line not found with id: " + id));
        long count = accountRepository.countByBusinessLineIdOrName(bl.getId(), bl.getName());
        return toResponse(bl, count);
    }

    @Override
    @Transactional
    public BusinessLineResponse createBusinessLine(CreateBusinessLineRequest request, UserPrincipal principal) {
        String trimmedName = request.name().trim();
        if (businessLineRepository.existsByNameIgnoreCase(trimmedName)) {
            throw new BusinessConflictException("name", "A business line with this name already exists");
        }

        User user = (principal != null) ? userRepository.findById(principal.getId()).orElse(null) : null;

        BusinessLine bl = BusinessLine.builder()
                .name(trimmedName)
                .description(request.description() != null ? request.description().trim() : null)
                .status(request.status() != null ? request.status() : CommonStatus.ACTIVE)
                .hasDealSide(Boolean.TRUE.equals(request.hasDealSide()))
                .usesFaPipeline(Boolean.TRUE.equals(request.usesFaPipeline()))
                .createdByUser(user)
                .updatedByUser(user)
                .build();

        BusinessLine saved = businessLineRepository.save(bl);
        return toResponse(saved, 0L);
    }

    @Override
    @Transactional
    public BusinessLineResponse updateBusinessLine(String id, UpdateBusinessLineRequest request, UserPrincipal principal) {
        UUID lineId = parseId(id);
        BusinessLine bl = businessLineRepository.findById(lineId)
                .orElseThrow(() -> new ResourceNotFoundException("Business line not found with id: " + id));

        if (request.name() != null && !request.name().isBlank()) {
            String trimmedName = request.name().trim();
            if (businessLineRepository.existsByNameIgnoreCaseAndIdNot(trimmedName, bl.getId())) {
                throw new BusinessConflictException("name", "A business line with this name already exists");
            }
            bl.setName(trimmedName);
        }

        if (request.description() != null) {
            bl.setDescription(request.description().trim());
        }

        if (request.status() != null) {
            bl.setStatus(request.status());
        }

        // Deal-side clear safeguard:
        if (Boolean.TRUE.equals(bl.getHasDealSide()) && Boolean.FALSE.equals(request.hasDealSide())) {
            long affectedAccounts = accountRepository.countByBusinessLineWithDealSide(bl.getId(), bl.getName());
            if (affectedAccounts > 0 && !Boolean.TRUE.equals(request.confirmClearDealSide())) {
                throw new BusinessConflictException(
                        "Disabling deal-side will clear deal orientation for " + affectedAccounts + " existing accounts. Please confirm.",
                        affectedAccounts
                );
            }
            if (affectedAccounts > 0 && Boolean.TRUE.equals(request.confirmClearDealSide())) {
                accountRepository.clearDealSideForBusinessLine(bl.getId(), bl.getName());
            }
        }

        if (request.hasDealSide() != null) {
            bl.setHasDealSide(request.hasDealSide());
        }

        if (request.usesFaPipeline() != null) {
            bl.setUsesFaPipeline(request.usesFaPipeline());
        }

        if (principal != null) {
            userRepository.findById(principal.getId()).ifPresent(bl::setUpdatedByUser);
        }

        BusinessLine saved = businessLineRepository.save(bl);
        long count = accountRepository.countByBusinessLineIdOrName(saved.getId(), saved.getName());
        return toResponse(saved, count);
    }

    @Override
    @Transactional
    public BusinessLineResponse updateBusinessLineStatus(String id, CommonStatus status, UserPrincipal principal) {
        UUID lineId = parseId(id);
        BusinessLine bl = businessLineRepository.findById(lineId)
                .orElseThrow(() -> new ResourceNotFoundException("Business line not found with id: " + id));

        if (status != null) {
            bl.setStatus(status);
        } else {
            bl.setStatus(bl.getStatus() == CommonStatus.ACTIVE ? CommonStatus.INACTIVE : CommonStatus.ACTIVE);
        }

        if (principal != null) {
            userRepository.findById(principal.getId()).ifPresent(bl::setUpdatedByUser);
        }

        BusinessLine saved = businessLineRepository.save(bl);
        long count = accountRepository.countByBusinessLineIdOrName(saved.getId(), saved.getName());
        return toResponse(saved, count);
    }

    @Override
    @Transactional
    public void deleteBusinessLine(String id) {
        UUID lineId = parseId(id);
        BusinessLine bl = businessLineRepository.findById(lineId)
                .orElseThrow(() -> new ResourceNotFoundException("Business line not found with id: " + id));

        if (Boolean.TRUE.equals(bl.getUsesFaPipeline())) {
            throw new BusinessConflictException("id", bl.getName() + " can't be deleted because the FA Pipeline depends on it.");
        }

        if (bl.getStatus() == CommonStatus.ACTIVE) {
            throw new BusinessConflictException("id", bl.getName() + " is currently active. Deactivate it before deleting.");
        }

        long accounts = accountRepository.countByBusinessLineIdOrName(bl.getId(), bl.getName());
        long deals = opportunityRepository.countByBusinessLineId(bl.getId());
        if (accounts > 0 || deals > 0) {
            throw new BusinessConflictException("id", bl.getName() + " is used by accounts or deals. Keep it inactive, or move those first.");
        }

        businessLineRepository.delete(bl);
    }

    private UUID parseId(String id) {
        if (id == null || id.isBlank()) {
            throw new ResourceNotFoundException("Business line not found with id: " + id);
        }
        try {
            return UUID.fromString(id);
        } catch (IllegalArgumentException e) {
            String normalized = id.replace("bl-", "").replace("-", " ").trim();
            return businessLineRepository.findByNameIgnoreCase(normalized)
                    .map(BusinessLine::getId)
                    .orElseThrow(() -> new ResourceNotFoundException("Business line not found with id: " + id));
        }
    }

    private BusinessLineResponse toResponse(BusinessLine bl, long accountCount) {
        String createdById = (bl.getCreatedByUser() != null) ? bl.getCreatedByUser().getId().toString() : "system";
        String createdByName = (bl.getCreatedByUser() != null) ? bl.getCreatedByUser().getName() : "System";
        String updatedById = (bl.getUpdatedByUser() != null) ? bl.getUpdatedByUser().getId().toString() : "system";
        String updatedByName = (bl.getUpdatedByUser() != null) ? bl.getUpdatedByUser().getName() : "System";

        String createdDateStr = (bl.getCreatedAt() != null) ? bl.getCreatedAt().toString() : Instant.now().toString();
        String updatedDateStr = (bl.getUpdatedAt() != null) ? bl.getUpdatedAt().toString() : Instant.now().toString();

        return new BusinessLineResponse(
                bl.getId(),
                bl.getName(),
                bl.getDescription(),
                bl.getStatus(),
                bl.getHasDealSide(),
                Boolean.TRUE.equals(bl.getUsesFaPipeline()),
                accountCount,
                createdById,
                createdByName,
                createdDateStr,
                updatedById,
                updatedByName,
                updatedDateStr,
                bl.getCreatedAt(),
                bl.getUpdatedAt()
        );
    }
}
