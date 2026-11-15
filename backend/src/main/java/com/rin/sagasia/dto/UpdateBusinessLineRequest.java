package com.rin.sagasia.dto;

import com.rin.sagasia.enums.CommonStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

@Schema(description = "Request payload for updating a business line")
public record UpdateBusinessLineRequest(
        @Schema(description = "Business line name", example = "Clean Energy & Renewables")
        @Size(max = 100, message = "Business line name must not exceed 100 characters")
        String name,

        @Schema(description = "Business line description", example = "Updated description")
        @Size(max = 500, message = "Description must not exceed 500 characters")
        String description,

        @Schema(description = "Status (ACTIVE or INACTIVE)", example = "ACTIVE")
        CommonStatus status,

        @Schema(description = "Whether deal side (Buy/Sell) is required for accounts in this line", example = "false")
        Boolean hasDealSide,

        @Schema(description = "Confirmation flag required to clear deal side from affected accounts when disabling hasDealSide", example = "true")
        Boolean confirmClearDealSide,

        @Schema(description = "Whether its deals live in the FA Pipeline", example = "false")
        Boolean usesFaPipeline
) {
    public UpdateBusinessLineRequest(String name, String description, CommonStatus status, Boolean hasDealSide, Boolean confirmClearDealSide) {
        this(name, description, status, hasDealSide, confirmClearDealSide, null);
    }
}
