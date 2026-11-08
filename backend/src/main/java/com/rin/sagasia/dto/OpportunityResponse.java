package com.rin.sagasia.dto;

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
        UUID businessLineId,
        String businessLineName,
        UUID serviceId,
        String serviceName,
        UUID ownerId,
        String ownerName,
        UUID ownerManagerId,
        DealSide dealSide,
        OpportunityStage stage,
        Integer probability,
        Integer effectiveProbability,
        BigDecimal estimatedValue,
        BigDecimal finalValue,
        BigDecimal value,
        BigDecimal weightedValue,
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

