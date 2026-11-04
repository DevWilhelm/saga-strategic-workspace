package com.rin.sagasia.repository;

import com.rin.sagasia.entity.Category;
import com.rin.sagasia.enums.CommonStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface CategoryRepository extends JpaRepository<Category, UUID> {
    List<Category> findByStatus(CommonStatus status);
    List<Category> findByStatusOrderByNameAsc(CommonStatus status);
    Page<Category> findByStatus(CommonStatus status, Pageable pageable);
    boolean existsByNameIgnoreCase(String name);
}

