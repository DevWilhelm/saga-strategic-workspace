package com.rin.sagasia.repository;

import com.rin.sagasia.entity.Service;
import com.rin.sagasia.enums.CommonStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ServiceRepository extends JpaRepository<Service, UUID> {
    List<Service> findByStatus(CommonStatus status);
    List<Service> findByStatusOrderByNameAsc(CommonStatus status);
    Page<Service> findByStatus(CommonStatus status, Pageable pageable);
    boolean existsByNameIgnoreCase(String name);
}

