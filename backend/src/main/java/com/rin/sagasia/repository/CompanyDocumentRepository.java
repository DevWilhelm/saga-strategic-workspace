package com.rin.sagasia.repository;

import com.rin.sagasia.entity.CompanyDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface CompanyDocumentRepository extends JpaRepository<CompanyDocument, UUID>, JpaSpecificationExecutor<CompanyDocument> {

    @Query("SELECT COALESCE(SUM(d.fileSize), 0) FROM CompanyDocument d")
    long totalFileSize();
}
