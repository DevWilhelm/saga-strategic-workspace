package com.rin.sagasia.dto;

import com.rin.sagasia.enums.Currency;
import com.rin.sagasia.enums.DealSide;
import com.rin.sagasia.enums.LostReason;
import com.rin.sagasia.enums.OpportunityStage;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Schema(description = "Opportunity pipeline record response")
public record OpportunityResponse(
        UUID id,
        String name,
        UUID accountId,
        String accountName,
        UUID contactId,
        String contactName,
        UUID serviceId,
        String serviceName,
        UUID ownerId,
        String ownerName,
        UUID ownerManagerId,
        UUID businessLineId,
        String businessLineName,
        DealSide dealSide,
        OpportunityStage stage,
        Integer probability,
        Integer effectiveProbability,
        Currency currency,
        BigDecimal estimatedValue,
        BigDecimal finalValue,
        BigDecimal exchangeRate,
        BigDecimal valueThb,
        BigDecimal weightedValueThb,
        LocalDate expectedCloseDate,
        LocalDate proposalDate,
        LocalDate closedDate,
        LostReason lostReason,
        LocalDate stageChangedDate,
        Long daysInStage,
        Boolean isStale,
        LocalDate nextFollowUpDate,
        String note,
        UUID createdBy,
        String createdByName,
        LocalDate createdDate,
        UUID updatedBy,
        String updatedByName,
        LocalDate updatedDate
) {}

