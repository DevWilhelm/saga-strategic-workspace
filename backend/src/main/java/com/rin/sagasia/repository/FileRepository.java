package com.rin.sagasia.repository;

import com.rin.sagasia.entity.FileEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface FileRepository extends JpaRepository<FileEntity, UUID>, JpaSpecificationExecutor<FileEntity> {

    List<FileEntity> findAllByOrderByCreatedAtDesc();

    Page<FileEntity> findAllByOrderByCreatedAtDesc(Pageable pageable);

    Page<FileEntity> findByFileNameContainingIgnoreCaseOrderByCreatedAtDesc(String fileName, Pageable pageable);

    List<FileEntity> findByUserIdOrderByCreatedAtDesc(UUID userId);
    long countByUserId(UUID userId);

    Page<FileEntity> findByUserIdOrderByCreatedAtDesc(UUID userId, Pageable pageable);

    List<FileEntity> findByAccountId(UUID accountId);

    List<FileEntity> findByContactId(UUID contactId);
}

