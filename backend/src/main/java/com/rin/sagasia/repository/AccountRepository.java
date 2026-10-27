package com.rin.sagasia.repository;

import com.rin.sagasia.entity.Account;
import com.rin.sagasia.enums.AccountStatus;
import com.rin.sagasia.enums.DealSide;
import com.rin.sagasia.enums.Tier;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface AccountRepository extends JpaRepository<Account, UUID> {
    List<Account> findByOwnerId(UUID ownerId);
    Page<Account> findByOwnerId(UUID ownerId, Pageable pageable);
    long countByOwnerId(UUID ownerId);
    List<Account> findByCategoryId(UUID categoryId);
    List<Account> findBySubCategoryId(UUID subCategoryId);
    List<Account> findByTier(Tier tier);
    List<Account> findByStatus(AccountStatus status);
    List<Account> findByDealSide(DealSide dealSide);
}

