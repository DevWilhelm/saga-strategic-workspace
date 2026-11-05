package com.rin.sagasia.controller;

import com.rin.sagasia.dto.ExchangeRateResponse;
import com.rin.sagasia.dto.UpdateExchangeRateRequest;
import com.rin.sagasia.security.UserPrincipal;
import com.rin.sagasia.service.OpportunityService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/settings")
@RequiredArgsConstructor
@Tag(name = "System Settings", description = "Global CRM system configurations and exchange rates")
@SecurityRequirement(name = "bearerAuth")
public class SettingsController {

    private final OpportunityService opportunityService;

    @GetMapping("/exchange-rate")
    @Operation(summary = "Get USD to THB exchange rate", description = "Retrieves the global USD to THB conversion rate used for pipeline reporting.")
    public ResponseEntity<ExchangeRateResponse> getExchangeRate() {
        return ResponseEntity.ok(opportunityService.getExchangeRate());
    }

    @PutMapping("/exchange-rate")
    @Operation(summary = "Update USD to THB exchange rate", description = "Updates the global USD to THB rate. Requires ADMIN or SUPER_ADMIN role.")
    public ResponseEntity<ExchangeRateResponse> setExchangeRate(
            @Valid @RequestBody UpdateExchangeRateRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(opportunityService.setExchangeRate(request, principal));
    }
}

