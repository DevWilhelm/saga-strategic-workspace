package com.rin.sagasia.repository;

import com.rin.sagasia.entity.FollowUp;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface FollowUpRepository extends JpaRepository<FollowUp, UUID> {
    List<FollowUp> findByContactId(UUID contactId);
    List<FollowUp> findByContactIdOrderByDueDateAsc(UUID contactId);
    Page<FollowUp> findByContactId(UUID contactId, Pageable pageable);
    List<FollowUp> findByOwnerId(UUID ownerId);
    Page<FollowUp> findByOwnerId(UUID ownerId, Pageable pageable);
    List<FollowUp> findByContactCompanyIdOrderByDueDateAsc(UUID companyId);
    long countByContactIdAndIsDoneFalse(UUID contactId);
}

