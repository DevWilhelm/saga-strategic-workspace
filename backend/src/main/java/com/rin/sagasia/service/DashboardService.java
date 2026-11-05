package com.rin.sagasia.service;

import com.rin.sagasia.dto.dashboard.*;

import java.util.List;

public interface DashboardService {
    DashboardKpisResponse getKpis(String businessLine, String ownerId, String tier, String dealSide, String country);

    List<FunnelStageResponse> getOutreachFunnel(String businessLine, String ownerId, String tier, String dealSide, String country);

    List<DashboardFollowUpResponse> getFollowUps(String businessLine, String ownerId, String tier, String dealSide, String country);

    DashboardChartsResponse getCharts(String businessLine, String ownerId, String tier, String dealSide, String country);

    List<PriorityContactResponse> getPriorityContacts(String businessLine, String ownerId, String tier, String dealSide, String country);

    List<RecentAccountResponse> getRecentAccounts(String businessLine, String ownerId, String tier, String dealSide, String country);

    DashboardFilterOptionsResponse getFilterOptions();

    List<StaleContactResponse> getStaleContacts(String businessLine, String ownerId, String tier, String dealSide, String country);

    List<CategoryDistributionResponse> getAccountsByCategory(String businessLine, String ownerId, String tier, String dealSide, String country);

    List<OwnerWorkloadResponse> getAccountsPerOwner(String businessLine, String ownerId, String tier, String dealSide, String country);
}

