package com.rin.sagasia.repository;

import com.rin.sagasia.entity.FollowUp;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Repository
public interface FollowUpRepository extends JpaRepository<FollowUp, UUID>, JpaSpecificationExecutor<FollowUp> {
    // Open, dated follow-ups for a page of accounts, earliest first (next action per account).
    @Query("select f from FollowUp f join fetch f.contact c where c.company.id in :accountIds and (f.isDone = false or f.isDone is null) and f.dueDate is not null order by f.dueDate asc")
    List<FollowUp> findOpenDatedByCompanyIds(@Param("accountIds") Collection<UUID> accountIds);

    // Next due date per contact for a page of contacts: [contactId, min(dueDate)].
    @Query("select f.contact.id, min(f.dueDate) from FollowUp f where f.contact.id in :contactIds and (f.isDone = false or f.isDone is null) and f.dueDate is not null group by f.contact.id")
    List<Object[]> findNextDueDateByContactIds(@Param("contactIds") Collection<UUID> contactIds);

    // Open, dated follow-ups for a page of contacts, soonest first; the first one per contact is its next action.
    @Query("select f from FollowUp f where f.contact.id in :contactIds and (f.isDone = false or f.isDone is null) and f.dueDate is not null order by f.dueDate asc, f.createdAt asc")
    List<FollowUp> findOpenDatedByContactIds(@Param("contactIds") Collection<UUID> contactIds);

    // One row per contact for a page of contacts:
    // [contactId, next open due date, follow-up count, latest logged contact date].
    @Query("select f.contact.id, "
            + "min(case when (f.isDone = false or f.isDone is null) then f.dueDate end), "
            + "count(f), "
            + "max(f.lastContactedDate) "
            + "from FollowUp f where f.contact.id in :contactIds group by f.contact.id")
    List<Object[]> summarizeByContactIds(@Param("contactIds") Collection<UUID> contactIds);

    // Badge counts in one query: [done, overdue, today, week, upcoming(dated), openTotal].
    @Query("select "
            + "sum(case when f.isDone = true then 1 else 0 end), "
            + "sum(case when (f.isDone = false or f.isDone is null) and f.dueDate < :today then 1 else 0 end), "
            + "sum(case when (f.isDone = false or f.isDone is null) and f.dueDate = :today then 1 else 0 end), "
            + "sum(case when (f.isDone = false or f.isDone is null) and f.dueDate > :today and f.dueDate <= :weekEnd then 1 else 0 end), "
            + "sum(case when (f.isDone = false or f.isDone is null) and f.dueDate > :weekEnd then 1 else 0 end), "
            + "sum(case when (f.isDone = false or f.isDone is null) then 1 else 0 end) "
            + "from FollowUp f")
    List<Object[]> countByState(@Param("today") LocalDate today, @Param("weekEnd") LocalDate weekEnd);

    @Query("select "
            + "sum(case when f.isDone = true then 1 else 0 end), "
            + "sum(case when (f.isDone = false or f.isDone is null) and f.dueDate < :today then 1 else 0 end), "
            + "sum(case when (f.isDone = false or f.isDone is null) and f.dueDate = :today then 1 else 0 end), "
            + "sum(case when (f.isDone = false or f.isDone is null) and f.dueDate > :today and f.dueDate <= :weekEnd then 1 else 0 end), "
            + "sum(case when (f.isDone = false or f.isDone is null) and f.dueDate > :weekEnd then 1 else 0 end), "
            + "sum(case when (f.isDone = false or f.isDone is null) then 1 else 0 end) "
            + "from FollowUp f where f.owner.id = :ownerId")
    List<Object[]> countByStateForOwner(@Param("today") LocalDate today, @Param("weekEnd") LocalDate weekEnd,
                                        @Param("ownerId") UUID ownerId);

    List<FollowUp> findByContactId(UUID contactId);
    List<FollowUp> findByContactIdOrderByDueDateAsc(UUID contactId);
    Page<FollowUp> findByContactId(UUID contactId, Pageable pageable);
    List<FollowUp> findByOwnerId(UUID ownerId);
    Page<FollowUp> findByOwnerId(UUID ownerId, Pageable pageable);
    List<FollowUp> findByContactCompanyIdOrderByDueDateAsc(UUID companyId);
    long countByContactIdAndIsDoneFalse(UUID contactId);
    long countByContactId(UUID contactId);
    long countByOwnerId(UUID ownerId);
}

