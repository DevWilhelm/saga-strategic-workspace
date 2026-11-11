package com.rin.sagasia.dto;

import java.util.UUID;

public record BusinessLineOptionResponse(
        UUID id,
        String name,
        Boolean hasDealSide,
        Boolean usesFaPipeline
) {
    public BusinessLineOptionResponse(UUID id, String name, Boolean hasDealSide) {
        this(id, name, hasDealSide, false);
    }
}
