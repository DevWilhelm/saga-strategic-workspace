package com.rin.sagasia.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.rin.sagasia.enums.AccountStatus;
import com.rin.sagasia.enums.DealSide;
import com.rin.sagasia.enums.Tier;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.Map;
import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
@Schema(description = "Account import row payload")
public record AccountImportRowPayload(
        Integer rowNumber,
        String name,
        Object businessLine,
        UUID businessLineId,
        UUID categoryId,
        UUID subCategoryId,
        UUID serviceId,
        Tier tier,
        UUID ownerId,
        DealSide dealSide,
        String country,
        String websiteUrl,
        String sourceRef,
        String note,
        AccountStatus status
) {
    public String getBusinessLineName() {
        if (businessLine instanceof String s) {
            return s;
        } else if (businessLine instanceof Map<?, ?> map) {
            Object nameObj = map.get("name");
            return nameObj != null ? nameObj.toString() : null;
        }
        return null;
    }
}
