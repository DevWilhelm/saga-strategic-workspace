package com.rin.sagasia.repository;

import com.rin.sagasia.entity.SubCategory;
import com.rin.sagasia.enums.CommonStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface SubCategoryRepository extends JpaRepository<SubCategory, UUID> {
    List<SubCategory> findByCategoryId(UUID categoryId);
    long countByCategoryId(UUID categoryId);
    List<SubCategory> findByCategoryIdAndStatusOrderByNameAsc(UUID categoryId, CommonStatus status);
    Page<SubCategory> findByCategoryId(UUID categoryId, Pageable pageable);
    List<SubCategory> findByStatus(CommonStatus status);
    List<SubCategory> findByStatusOrderByNameAsc(CommonStatus status);
    Page<SubCategory> findByStatus(CommonStatus status, Pageable pageable);
    boolean existsByCategoryIdAndNameIgnoreCase(UUID categoryId, String name);
}

