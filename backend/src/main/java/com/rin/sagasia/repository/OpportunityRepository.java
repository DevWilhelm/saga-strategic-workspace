package com.rin.sagasia.repository;

import com.rin.sagasia.entity.Opportunity;
import com.rin.sagasia.enums.OpportunityStage;
import com.rin.sagasia.enums.PipelineKind;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Repository
public interface OpportunityRepository extends JpaRepository<Opportunity, UUID>, JpaSpecificationExecutor<Opportunity> {
    // Grouped counts for one page of accounts, instead of one count query per row.
    @Query("select o.account.id, count(o) from Opportunity o where o.account.id in :accountIds group by o.account.id")
    List<Object[]> countByAccountIds(@Param("accountIds") Collection<UUID> accountIds);

    List<Opportunity> findByAccountId(UUID accountId);
    List<Opportunity> findByAccountIdOrderByExpectedCloseDateAsc(UUID accountId);
    long countByAccountId(UUID accountId);
    List<Opportunity> findByContactId(UUID contactId);
    long countByContactId(UUID contactId);
    long countByOwnerId(UUID ownerId);
    boolean existsByAccountIdAndBusinessLineIdAndStageIn(UUID accountId, UUID businessLineId, Collection<OpportunityStage> stages);
    boolean existsByAccountIdAndServiceIdAndStageIn(UUID accountId, UUID serviceId, Collection<OpportunityStage> stages);
    boolean existsByAccountIdAndPipelineAndStageIn(UUID accountId, PipelineKind pipeline, Collection<OpportunityStage> stages);
    long countByBusinessLineId(UUID businessLineId);
    List<Opportunity> findByOwnerId(UUID ownerId);
}
