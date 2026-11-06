package com.rin.sagasia.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Contact dropdown option")
public record ContactOptionResponse(
        String id,
        String name,
        String companyId,
        String companyName,
        String stage,
        String ownerId,
        String ownerManagerId
) {
    public ContactOptionResponse(String id, String name, String companyName) {
        this(id, name, null, companyName, "INTERVIEWED", null, null);
    }
}

