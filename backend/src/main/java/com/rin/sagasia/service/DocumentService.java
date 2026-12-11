package com.rin.sagasia.service;

import com.rin.sagasia.dto.document.DocumentDetailsRequest;
import com.rin.sagasia.dto.document.DocumentResponse;
import com.rin.sagasia.dto.document.DocumentStorageResponse;
import com.rin.sagasia.entity.CompanyDocument;
import com.rin.sagasia.enums.DocumentFileType;
import com.rin.sagasia.security.UserPrincipal;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Page;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

/** The Documents module (SPEC.md, section 11). */
public interface DocumentService {

    Page<DocumentResponse> search(String q, String project, String tag, DocumentFileType type, UUID uploadedBy,
                                  boolean mine, int page, int size, String sort, UserPrincipal actor);

    DocumentResponse upload(MultipartFile file, DocumentDetailsRequest details, UserPrincipal actor);

    DocumentResponse updateDetails(UUID id, DocumentDetailsRequest details, UserPrincipal actor);

    DocumentResponse replaceFile(UUID id, MultipartFile file, UserPrincipal actor);

    void delete(UUID id, UserPrincipal actor);

    /** The document, if the actor may see it; otherwise "not found". */
    CompanyDocument getVisible(UUID id, UserPrincipal actor);

    Resource loadFile(CompanyDocument document);

    List<String> projects(UserPrincipal actor);

    List<String> tags(UserPrincipal actor);

    DocumentStorageResponse storage(UserPrincipal actor);
}
