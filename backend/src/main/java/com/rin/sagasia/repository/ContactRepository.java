package com.rin.sagasia.repository;

import com.rin.sagasia.entity.Contact;
import com.rin.sagasia.enums.ContactStatus;
import com.rin.sagasia.enums.RelationshipStatus;
import com.rin.sagasia.enums.Tier;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ContactRepository extends JpaRepository<Contact, UUID> {
    List<Contact> findByCompanyId(UUID companyId);
    Page<Contact> findByCompanyId(UUID companyId, Pageable pageable);
    long countByCompanyId(UUID companyId);
    List<Contact> findByOwnerId(UUID ownerId);
    Page<Contact> findByOwnerId(UUID ownerId, Pageable pageable);
    long countByOwnerId(UUID ownerId);
    List<Contact> findByTier(Tier tier);
    List<Contact> findByStatus(ContactStatus status);
    List<Contact> findByRelationshipStatus(RelationshipStatus relationshipStatus);
    List<Contact> findByIsClosed(Boolean isClosed);
    List<Contact> findByIsClosedFalseOrderByNameAsc();
}

