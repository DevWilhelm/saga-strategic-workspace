package com.rin.sagasia.repository;

import com.rin.sagasia.entity.OpportunityStageHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface OpportunityStageHistoryRepository extends JpaRepository<OpportunityStageHistory, UUID> {
    List<OpportunityStageHistory> findByOpportunityIdOrderByChangedDateDesc(UUID opportunityId);
    void deleteByOpportunityId(UUID opportunityId);
}

