package com.rin.sagasia.dto;

import com.rin.sagasia.enums.CommonStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Request payload for creating a business line")
public record CreateBusinessLineRequest(
        @Schema(description = "Business line name", example = "Clean Energy & Renewables")
        @NotBlank(message = "Business line name is required")
        @Size(max = 100, message = "Business line name must not exceed 100 characters")
        String name,

        @Schema(description = "Business line description", example = "Solar, wind, green hydrogen, and grid storage advisory mandates.")
        @Size(max = 500, message = "Description must not exceed 500 characters")
        String description,

        @Schema(description = "Status (ACTIVE or INACTIVE)", example = "ACTIVE")
        CommonStatus status,

        @Schema(description = "Whether deal side (Buy/Sell) is required for accounts in this line", example = "true")
        Boolean hasDealSide,

        @Schema(description = "Whether its deals live in the FA Pipeline", example = "false")
        Boolean usesFaPipeline
) {
    public CreateBusinessLineRequest(String name, String description, CommonStatus status, Boolean hasDealSide) {
        this(name, description, status, hasDealSide, false);
    }
}
