package com.rin.sagasia.service.impl;

import com.rin.sagasia.config.AppProperties;
import com.rin.sagasia.dto.FileResponse;
import com.rin.sagasia.entity.Account;
import com.rin.sagasia.entity.Contact;
import com.rin.sagasia.entity.FileEntity;
import com.rin.sagasia.entity.User;
import com.rin.sagasia.exception.BusinessConflictException;
import com.rin.sagasia.exception.ResourceNotFoundException;
import com.rin.sagasia.repository.AccountRepository;
import com.rin.sagasia.repository.ContactRepository;
import com.rin.sagasia.repository.FileRepository;
import com.rin.sagasia.repository.UserRepository;
import com.rin.sagasia.security.UserPrincipal;
import com.rin.sagasia.service.FileService;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class FileServiceImpl implements FileService {

    private final FileRepository fileRepository;
    private final UserRepository userRepository;
    private final AccountRepository accountRepository;
    private final ContactRepository contactRepository;
    private final AppProperties appProperties;

    private Path uploadPath;

    @PostConstruct
    public void init() {
        String dir = appProperties.getUpload() != null && appProperties.getUpload().getDir() != null
                ? appProperties.getUpload().getDir()
                : "uploads";
        this.uploadPath = Paths.get(dir).toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.uploadPath);
            log.info("File storage directory initialized at: {}", this.uploadPath);
        } catch (IOException e) {
            throw new RuntimeException("Could not initialize file storage directory: " + this.uploadPath, e);
        }
    }

    @Override
    @Transactional
    public FileResponse uploadFile(MultipartFile file, UserPrincipal principal) {
        return uploadFile(file, null, null, principal);
    }

    @Override
    @Transactional
    public FileResponse uploadFile(MultipartFile file, UUID accountId, UUID contactId, UserPrincipal principal) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Cannot upload empty file");
        }

        if (principal == null || principal.getId() == null) {
            throw new IllegalArgumentException("Authenticated user context is required to upload files");
        }

        User currentUser = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + principal.getId()));

        Account account = null;
        if (accountId != null) {
            account = accountRepository.findById(accountId)
                    .orElseThrow(() -> new ResourceNotFoundException("Account not found with id: " + accountId));
        }

        Contact contact = null;
        if (contactId != null) {
            contact = contactRepository.findById(contactId)
                    .orElseThrow(() -> new ResourceNotFoundException("Contact not found with id: " + contactId));
        }

        String originalFilename = file.getOriginalFilename() != null
                ? StringUtils.cleanPath(file.getOriginalFilename())
                : "unnamed_file";

        // Prevent path traversal
        if (originalFilename.contains("..")) {
            throw new IllegalArgumentException("Invalid filename with path traversal sequence: " + originalFilename);
        }

        String extension = "";
        int dotIndex = originalFilename.lastIndexOf('.');
        if (dotIndex > 0) {
            extension = originalFilename.substring(dotIndex);
        }

        String uniqueStorageId = UUID.randomUUID().toString();
        String storedFileName = uniqueStorageId + extension;
        Path targetLocation = this.uploadPath.resolve(storedFileName);

        try {
            Files.copy(file.getInputStream(), targetLocation, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new RuntimeException("Failed to store file on disk: " + originalFilename, e);
        }

        String contentType = file.getContentType() != null && !file.getContentType().isBlank()
                ? file.getContentType()
                : "application/octet-stream";

        FileEntity entity = FileEntity.builder()
                .fileName(originalFilename)
                .fileUrl("")
                .user(currentUser)
                .account(account)
                .contact(contact)
                .fileSize(file.getSize())
                .contentType(contentType)
                .storagePath(storedFileName)
                .build();

        FileEntity saved = fileRepository.save(entity);
        saved.setFileUrl("/api/files/" + saved.getId() + "/view");
        saved = fileRepository.save(saved);
        log.info("File uploaded successfully: id={}, name={}, account={}, contact={}, user={}",
                saved.getId(), saved.getFileName(),
                account != null ? account.getName() : "none",
                contact != null ? contact.getName() : "none",
                currentUser.getEmail());
        return toFileResponse(saved);
    }

    @Override
    @Transactional
    public List<FileResponse> uploadMultipleFiles(List<MultipartFile> files, UserPrincipal principal) {
        return uploadMultipleFiles(files, null, null, principal);
    }

    @Override
    @Transactional
    public List<FileResponse> uploadMultipleFiles(List<MultipartFile> files, UUID accountId, UUID contactId, UserPrincipal principal) {
        if (files == null || files.isEmpty()) {
            throw new IllegalArgumentException("No files provided for upload");
        }

        List<FileResponse> responses = new ArrayList<>();
        for (MultipartFile file : files) {
            if (file != null && !file.isEmpty()) {
                responses.add(uploadFile(file, accountId, contactId, principal));
            }
        }
        return responses;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<FileResponse> getAllFiles(String search, UUID userId, Pageable pageable) {
        List<FileEntity> all = fileRepository.findAllByOrderByCreatedAtDesc();

        List<FileEntity> filtered = all.stream()
                .filter(f -> {
                    if (userId != null && (f.getUser() == null || !userId.equals(f.getUser().getId()))) {
                        return false;
                    }
                    if (search != null && !search.isBlank()) {
                        String query = search.toLowerCase();
                        boolean nameMatch = f.getFileName() != null && f.getFileName().toLowerCase().contains(query);
                        boolean userMatch = f.getUser() != null && (
                                (f.getUser().getName() != null && f.getUser().getName().toLowerCase().contains(query)) ||
                                (f.getUser().getEmail() != null && f.getUser().getEmail().toLowerCase().contains(query))
                        );
                        boolean accountMatch = f.getAccount() != null && f.getAccount().getName() != null &&
                                f.getAccount().getName().toLowerCase().contains(query);
                        boolean contactMatch = f.getContact() != null && f.getContact().getName() != null &&
                                f.getContact().getName().toLowerCase().contains(query);
                        return nameMatch || userMatch || accountMatch || contactMatch;
                    }
                    return true;
                })
                .toList();

        int start = (int) pageable.getOffset();
        int end = Math.min(start + pageable.getPageSize(), filtered.size());
        List<FileResponse> pageContent = (start <= end && start < filtered.size())
                ? filtered.subList(start, end).stream().map(this::toFileResponse).toList()
                : List.of();

        return new PageImpl<>(pageContent, pageable, filtered.size());
    }

    @Override
    @Transactional(readOnly = true)
    public List<FileResponse> getMyFiles(UserPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            return List.of();
        }
        return fileRepository.findByUserIdOrderByCreatedAtDesc(principal.getId())
                .stream()
                .map(this::toFileResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public FileResponse getFileById(UUID id) {
        FileEntity entity = getFileEntity(id);
        return toFileResponse(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public FileEntity getFileEntity(UUID id) {
        return fileRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("File not found with id: " + id));
    }

    @Override
    @Transactional(readOnly = true)
    public Resource loadFileAsResource(UUID id) {
        FileEntity entity = getFileEntity(id);
        try {
            Path filePath = this.uploadPath.resolve(entity.getStoragePath()).normalize();
            Resource resource = new UrlResource(filePath.toUri());
            if (resource.exists() && resource.isReadable()) {
                return resource;
            } else {
                throw new ResourceNotFoundException("File resource could not be found or read on disk for id: " + id);
            }
        } catch (MalformedURLException e) {
            throw new ResourceNotFoundException("Invalid file path for id: " + id);
        }
    }

    @Override
    @Transactional
    public FileResponse updateFileName(UUID id, String newFileName, UserPrincipal principal) {
        FileEntity entity = getFileEntity(id);

        checkFileModifyPermission(entity, principal, "rename");

        if (newFileName == null || newFileName.isBlank()) {
            throw new IllegalArgumentException("File name cannot be empty");
        }

        String cleaned = StringUtils.cleanPath(newFileName.trim());
        if (cleaned.contains("..")) {
            throw new IllegalArgumentException("Invalid file name format");
        }

        entity.setFileName(cleaned);
        FileEntity saved = fileRepository.save(entity);
        return toFileResponse(saved);
    }

    @Override
    @Transactional
    public void deleteFile(UUID id, UserPrincipal principal) {
        FileEntity entity = getFileEntity(id);

        checkFileModifyPermission(entity, principal, "delete");

        // Delete from filesystem
        if (entity.getStoragePath() != null) {
            try {
                Path filePath = this.uploadPath.resolve(entity.getStoragePath()).normalize();
                Files.deleteIfExists(filePath);
            } catch (IOException e) {
                log.warn("Could not delete physical file on disk: {}", entity.getStoragePath(), e);
            }
        }

        fileRepository.delete(entity);
        log.info("File deleted successfully: id={}, user={}", id, principal != null ? principal.getUsername() : "anonymous");
    }

    private void checkFileModifyPermission(FileEntity entity, UserPrincipal principal, String action) {
        if (principal == null) {
            throw new BusinessConflictException("Authentication required to " + action + " file");
        }

        boolean isSuperAdmin = principal.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_SUPER_ADMIN"));
        boolean isAdmin = principal.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        boolean isOwner = entity.getUser() != null && entity.getUser().getId().equals(principal.getId());

        if (!isSuperAdmin && !isAdmin && !isOwner) {
            throw new BusinessConflictException("You can only " + action + " files you uploaded.");
        }
    }

    public static String formatFileSize(Long bytes) {
        if (bytes == null || bytes <= 0) return "0 B";
        final String[] units = new String[]{"B", "KB", "MB", "GB", "TB"};
        int digitGroups = (int) (Math.log10(bytes) / Math.log10(1024));
        digitGroups = Math.min(digitGroups, units.length - 1);
        return String.format(Locale.US, "%.1f %s", bytes / Math.pow(1024, digitGroups), units[digitGroups]);
    }

    private FileResponse toFileResponse(FileEntity entity) {
        User uploader = entity.getUser();
        UUID userId = uploader != null ? uploader.getId() : null;
        String uploadedBy = uploader != null ? uploader.getName() : "Unknown";
        String uploadedByEmail = uploader != null ? uploader.getEmail() : null;
        String uploadedByAvatar = uploader != null ? uploader.getPhotoUrl() : null;

        Account account = entity.getAccount();
        UUID accountId = account != null ? account.getId() : null;
        String accountName = account != null ? account.getName() : null;

        Contact contact = entity.getContact();
        UUID contactId = contact != null ? contact.getId() : null;
        String contactName = contact != null ? contact.getName() : null;

        String downloadUrl = "/api/files/" + entity.getId() + "/download";

        return new FileResponse(
                entity.getId(),
                entity.getFileName(),
                entity.getFileUrl(),
                downloadUrl,
                entity.getFileSize(),
                formatFileSize(entity.getFileSize()),
                entity.getContentType(),
                userId,
                uploadedBy,
                uploadedByEmail,
                uploadedByAvatar,
                accountId,
                accountName,
                contactId,
                contactName,
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }
}
