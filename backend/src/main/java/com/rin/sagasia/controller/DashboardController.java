package com.rin.sagasia.controller;

import com.rin.sagasia.dto.dashboard.CategoryDistributionResponse;
import com.rin.sagasia.dto.dashboard.DashboardChartsResponse;
import com.rin.sagasia.dto.dashboard.DashboardFilterOptionsResponse;
import com.rin.sagasia.dto.dashboard.DashboardFollowUpResponse;
import com.rin.sagasia.dto.dashboard.DashboardKpisResponse;
import com.rin.sagasia.dto.dashboard.DealSideDistributionMetric;
import com.rin.sagasia.dto.dashboard.FunnelStageResponse;
import com.rin.sagasia.dto.dashboard.OwnerOptionResponse;
import com.rin.sagasia.dto.dashboard.OwnerWorkloadResponse;
import com.rin.sagasia.dto.dashboard.PriorityContactResponse;
import com.rin.sagasia.dto.dashboard.RecentAccountResponse;
import com.rin.sagasia.dto.dashboard.RelationshipTemperatureMetric;
import com.rin.sagasia.dto.dashboard.StaleContactResponse;
import com.rin.sagasia.dto.dashboard.TierDistributionMetric;
import com.rin.sagasia.service.DashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
@Tag(name = "Executive Dashboard", description = "APIs for CRM executive metrics, outreach funnels, follow-ups, and portfolio charts")
@SecurityRequirement(name = "bearerAuth")
public class DashboardController {

    private final DashboardService dashboardService;

    @GetMapping("/kpis")
    @Operation(summary = "Get dashboard KPI counts", description = "Returns total accounts, people named, active meetings, and overdue follow-up counts.")
    public ResponseEntity<DashboardKpisResponse> getKpis(
            @RequestParam(required = false) String businessLine,
            @RequestParam(required = false) String ownerId,
            @RequestParam(required = false) String tier,
            @RequestParam(required = false) String dealSide,
            @RequestParam(required = false) String country
    ) {
        return ResponseEntity.ok(dashboardService.getKpis(businessLine, ownerId, tier, dealSide, country));
    }

    @GetMapping("/funnel")
    @Operation(summary = "Get outreach conversion funnel", description = "Returns conversion counts and percentages across contact stages.")
    public ResponseEntity<List<FunnelStageResponse>> getOutreachFunnel(
            @RequestParam(required = false) String businessLine,
            @RequestParam(required = false) String ownerId,
            @RequestParam(required = false) String tier,
            @RequestParam(required = false) String dealSide,
            @RequestParam(required = false) String country
    ) {
        return ResponseEntity.ok(dashboardService.getOutreachFunnel(businessLine, ownerId, tier, dealSide, country));
    }

    @GetMapping("/follow-ups")
    @Operation(summary = "Get scheduled follow-ups panel", description = "Returns follow-ups categorized as OVERDUE, TODAY, or THIS_WEEK.")
    public ResponseEntity<List<DashboardFollowUpResponse>> getFollowUps(
            @RequestParam(required = false) String businessLine,
            @RequestParam(required = false) String ownerId,
            @RequestParam(required = false) String tier,
            @RequestParam(required = false) String dealSide,
            @RequestParam(required = false) String country
    ) {
        return ResponseEntity.ok(dashboardService.getFollowUps(businessLine, ownerId, tier, dealSide, country));
    }

    @GetMapping("/charts")
    @Operation(summary = "Get dashboard analytics charts", description = "Returns dataset distributions for relationship temperature, tiers, and deal sides.")
    public ResponseEntity<DashboardChartsResponse> getCharts(
            @RequestParam(required = false) String businessLine,
            @RequestParam(required = false) String ownerId,
            @RequestParam(required = false) String tier,
            @RequestParam(required = false) String dealSide,
            @RequestParam(required = false) String country
    ) {
        return ResponseEntity.ok(dashboardService.getCharts(businessLine, ownerId, tier, dealSide, country));
    }

    @GetMapping("/priority-contacts")
    @Operation(summary = "Get priority outreach contacts", description = "Ranks key Tier 1 contacts by follow-up urgency and relationship temperature.")
    public ResponseEntity<List<PriorityContactResponse>> getPriorityContacts(
            @RequestParam(required = false) String businessLine,
            @RequestParam(required = false) String ownerId,
            @RequestParam(required = false) String tier,
            @RequestParam(required = false) String dealSide,
            @RequestParam(required = false) String country
    ) {
        return ResponseEntity.ok(dashboardService.getPriorityContacts(businessLine, ownerId, tier, dealSide, country));
    }

    @GetMapping("/recent-accounts")
    @Operation(summary = "Get recently active accounts", description = "Lists recently modified or created client accounts.")
    public ResponseEntity<List<RecentAccountResponse>> getRecentAccounts(
            @RequestParam(required = false) String businessLine,
            @RequestParam(required = false) String ownerId,
            @RequestParam(required = false) String tier,
            @RequestParam(required = false) String dealSide,
            @RequestParam(required = false) String country
    ) {
        return ResponseEntity.ok(dashboardService.getRecentAccounts(businessLine, ownerId, tier, dealSide, country));
    }

    @GetMapping("/filter-options")
    @Operation(summary = "Get dashboard filter choices", description = "Returns options available for dropdown filtering (business lines, owners, tiers, countries).")
    public ResponseEntity<DashboardFilterOptionsResponse> getFilterOptions() {
        return ResponseEntity.ok(dashboardService.getFilterOptions());
    }

    @GetMapping("/stale-contacts")
    @Operation(summary = "Get stale outreach contacts", description = "Lists contacts without scheduled follow-ups or without contact in over 30 days.")
    public ResponseEntity<List<StaleContactResponse>> getStaleContacts(
            @RequestParam(required = false) String businessLine,
            @RequestParam(required = false) String ownerId,
            @RequestParam(required = false) String tier,
            @RequestParam(required = false) String dealSide,
            @RequestParam(required = false) String country
    ) {
        return ResponseEntity.ok(dashboardService.getStaleContacts(businessLine, ownerId, tier, dealSide, country));
    }

    @GetMapping("/accounts-by-category")
    @Operation(summary = "Get account distribution by category", description = "Returns account counts grouped by category/business line.")
    public ResponseEntity<List<CategoryDistributionResponse>> getAccountsByCategory(
            @RequestParam(required = false) String businessLine,
            @RequestParam(required = false) String ownerId,
            @RequestParam(required = false) String tier,
            @RequestParam(required = false) String dealSide,
            @RequestParam(required = false) String country
    ) {
        return ResponseEntity.ok(dashboardService.getAccountsByCategory(businessLine, ownerId, tier, dealSide, country));
    }

    @GetMapping("/accounts-per-owner")
    @Operation(summary = "Get account workload per owner", description = "Returns accounts managed and overdue follow-up counts per owner.")
    public ResponseEntity<List<OwnerWorkloadResponse>> getAccountsPerOwner(
            @RequestParam(required = false) String businessLine,
            @RequestParam(required = false) String ownerId,
            @RequestParam(required = false) String tier,
            @RequestParam(required = false) String dealSide,
            @RequestParam(required = false) String country
    ) {
        return ResponseEntity.ok(dashboardService.getAccountsPerOwner(businessLine, ownerId, tier, dealSide, country));
    }
}

