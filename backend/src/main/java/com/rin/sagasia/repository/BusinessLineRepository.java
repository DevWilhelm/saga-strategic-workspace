package com.rin.sagasia.repository;

import com.rin.sagasia.entity.BusinessLine;
import com.rin.sagasia.enums.CommonStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface BusinessLineRepository extends JpaRepository<BusinessLine, UUID> {

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, UUID id);

    Optional<BusinessLine> findByNameIgnoreCase(String name);

    Optional<BusinessLine> findByUsesFaPipelineTrue();

    List<BusinessLine> findByStatusOrderByNameAsc(CommonStatus status);
}

