package com.rin.sagasia.service;

import com.rin.sagasia.dto.FileResponse;
import com.rin.sagasia.entity.FileEntity;
import com.rin.sagasia.security.UserPrincipal;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

public interface FileService {

    FileResponse uploadFile(MultipartFile file, UserPrincipal principal);
    FileResponse uploadFile(MultipartFile file, UUID accountId, UUID contactId, UserPrincipal principal);

    List<FileResponse> uploadMultipleFiles(List<MultipartFile> files, UserPrincipal principal);
    List<FileResponse> uploadMultipleFiles(List<MultipartFile> files, UUID accountId, UUID contactId, UserPrincipal principal);

    Page<FileResponse> getAllFiles(String search, UUID userId, Pageable pageable);
    Page<FileResponse> getAllFiles(String search, UUID userId, UUID accountId, Boolean linked, Long minSize, Long maxSize, String modifiedFrom, Pageable pageable);

    List<FileResponse> getMyFiles(UserPrincipal principal);

    FileResponse getFileById(UUID id);

    Resource loadFileAsResource(UUID id);

    FileEntity getFileEntity(UUID id);

    FileResponse updateFileName(UUID id, String newFileName, UserPrincipal principal);

    void deleteFile(UUID id, UserPrincipal principal);
}

