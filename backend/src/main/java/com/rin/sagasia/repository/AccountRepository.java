package com.rin.sagasia.repository;

import com.rin.sagasia.entity.Account;
import com.rin.sagasia.enums.AccountStatus;
import com.rin.sagasia.enums.DealSide;
import com.rin.sagasia.enums.Tier;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface AccountRepository extends JpaRepository<Account, UUID>, JpaSpecificationExecutor<Account> {
    List<Account> findByOwnerId(UUID ownerId);
    Page<Account> findByOwnerId(UUID ownerId, Pageable pageable);
    long countByOwnerId(UUID ownerId);
    List<Account> findByCategoryId(UUID categoryId);
    long countByCategoryId(UUID categoryId);
    List<Account> findBySubCategoryId(UUID subCategoryId);
    long countBySubCategoryId(UUID subCategoryId);
    List<Account> findByTier(Tier tier);
    List<Account> findByStatus(AccountStatus status);
    List<Account> findByDealSide(DealSide dealSide);
    long countByServiceId(UUID serviceId);

    @Query("SELECT COUNT(a) FROM Account a WHERE (a.businessLineEntity.id = :id OR (a.businessLineEntity IS NULL AND LOWER(a.businessLine) = LOWER(:name)))")
    long countByBusinessLineIdOrName(@Param("id") UUID id, @Param("name") String name);

    @Query("SELECT COUNT(a) FROM Account a WHERE (a.businessLineEntity.id = :id OR (a.businessLineEntity IS NULL AND LOWER(a.businessLine) = LOWER(:name))) AND a.dealSide IS NOT NULL")
    long countByBusinessLineWithDealSide(@Param("id") UUID id, @Param("name") String name);

    @Modifying
    @Query("UPDATE Account a SET a.dealSide = NULL WHERE (a.businessLineEntity.id = :id OR (a.businessLineEntity IS NULL AND LOWER(a.businessLine) = LOWER(:name))) AND a.dealSide IS NOT NULL")
    void clearDealSideForBusinessLine(@Param("id") UUID id, @Param("name") String name);

    /** The dashboard's Country filter options, without loading the accounts. */
    @Query("SELECT DISTINCT a.country FROM Account a WHERE a.country IS NOT NULL")
    List<String> findDistinctCountries();
}
