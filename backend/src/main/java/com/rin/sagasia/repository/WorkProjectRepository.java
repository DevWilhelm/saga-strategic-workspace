package com.rin.sagasia.repository;

import com.rin.sagasia.entity.WorkProject;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WorkProjectRepository extends JpaRepository<WorkProject, UUID> {

    @Query("SELECT p FROM WorkProject p LEFT JOIN FETCH p.lead LEFT JOIN FETCH p.account ORDER BY lower(p.name)")
    List<WorkProject> findAllWithPeople();

    Optional<WorkProject> findByCodeIgnoreCase(String code);

    boolean existsByNameIgnoreCaseAndIdNot(String name, UUID id);

    boolean existsByCodeIgnoreCaseAndIdNot(String code, UUID id);

    boolean existsByNameIgnoreCase(String name);

    boolean existsByCodeIgnoreCase(String code);
}
