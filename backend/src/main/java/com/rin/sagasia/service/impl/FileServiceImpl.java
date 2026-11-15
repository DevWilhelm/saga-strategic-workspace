package com.rin.sagasia.service.impl;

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
import com.rin.sagasia.service.StorageService;
import org.springframework.security.access.AccessDeniedException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class FileServiceImpl implements FileService {

    private static final Set<String> BLOCKED_EXTENSIONS = Set.of(
            ".exe", ".sh", ".bat", ".cmd", ".com", ".php", ".phtml", ".jsp", ".jspx",
            ".asp", ".aspx", ".cgi", ".pl", ".py", ".rb", ".jar", ".war", ".ear",
            ".msi", ".dll", ".so", ".dylib", ".vbs", ".ps1"
    );

    private final FileRepository fileRepository;
    private final UserRepository userRepository;
    private final StorageService storageService;
    private final AccountRepository accountRepository;
    private final ContactRepository contactRepository;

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

        Account account = (accountId != null)
                ? accountRepository.findById(accountId).orElse(null)
                : null;

        Contact contact = (contactId != null)
                ? contactRepository.findById(contactId).orElse(null)
                : null;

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
            if (BLOCKED_EXTENSIONS.contains(extension.toLowerCase(Locale.ROOT))) {
                throw new IllegalArgumentException("Uploading executable or script files is prohibited: " + extension);
            }
        }

        String uniqueStorageId = UUID.randomUUID().toString();
        String storedFileName = uniqueStorageId + extension;
        String storagePath = storageService.storeFile(file, storedFileName);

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
                .storagePath(storagePath)
                .build();

        FileEntity saved = fileRepository.save(entity);
        saved.setFileUrl("/api/files/" + saved.getId() + "/view");
        saved = fileRepository.save(saved);
        log.info("File uploaded successfully: id={}, name={}, user={}", saved.getId(), saved.getFileName(), currentUser.getEmail());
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
        return getAllFiles(search, userId, null, null, null, null, null, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<FileResponse> getAllFiles(
            String search,
            UUID userId,
            UUID accountId,
            Boolean linked,
            Long minSize,
            Long maxSize,
            String modifiedFrom,
            Pageable pageable) {
        List<FileEntity> all = fileRepository.findAllByOrderByCreatedAtDesc();

        LocalDate modFromDate = null;
        if (modifiedFrom != null && !modifiedFrom.isBlank()) {
            try {
                modFromDate = LocalDate.parse(modifiedFrom.trim().substring(0, 10));
            } catch (Exception ignored) {
            }
        }
        final LocalDate finalModFromDate = modFromDate;

        List<FileEntity> filtered = all.stream()
                .filter(f -> {
                    if (userId != null && (f.getUser() == null || !userId.equals(f.getUser().getId()))) {
                        return false;
                    }

                    if (accountId != null && (f.getAccount() == null || !accountId.equals(f.getAccount().getId()))) {
                        return false;
                    }

                    if (linked != null) {
                        if (linked && f.getAccount() == null) {
                            return false;
                        }
                        if (!linked && f.getAccount() != null) {
                            return false;
                        }
                    }

                    if (minSize != null && (f.getFileSize() == null || f.getFileSize() < minSize)) {
                        return false;
                    }

                    if (maxSize != null && (f.getFileSize() == null || f.getFileSize() >= maxSize)) {
                        return false;
                    }

                    if (finalModFromDate != null) {
                        Instant updatedOrCreated = f.getUpdatedAt() != null ? f.getUpdatedAt() : f.getCreatedAt();
                        if (updatedOrCreated != null) {
                            LocalDate fileDate = updatedOrCreated.atZone(ZoneId.of("Asia/Bangkok")).toLocalDate();
                            if (fileDate.isBefore(finalModFromDate)) {
                                return false;
                            }
                        }
                    }

                    if (search != null && !search.isBlank()) {
                        String query = search.toLowerCase();
                        boolean nameMatch = f.getFileName() != null && f.getFileName().toLowerCase().contains(query);
                        boolean userMatch = f.getUser() != null && (
                                (f.getUser().getName() != null && f.getUser().getName().toLowerCase().contains(query)) ||
                                (f.getUser().getEmail() != null && f.getUser().getEmail().toLowerCase().contains(query))
                        );
                        boolean accountMatch = f.getAccount() != null && f.getAccount().getName() != null && f.getAccount().getName().toLowerCase().contains(query);
                        boolean contactMatch = f.getContact() != null && f.getContact().getName() != null && f.getContact().getName().toLowerCase().contains(query);
                        if (!nameMatch && !userMatch && !accountMatch && !contactMatch) {
                            return false;
                        }
                    }
                    return true;
                })
                .toList();

        List<FileEntity> sorted = new ArrayList<>(filtered);
        if (pageable.getSort().isSorted()) {
            Sort.Order order = pageable.getSort().iterator().next();
            Comparator<FileEntity> comp = switch (order.getProperty().toLowerCase()) {
                case "filename" -> Comparator.comparing(f -> f.getFileName() != null ? f.getFileName() : "", String.CASE_INSENSITIVE_ORDER);
                case "filesize" -> Comparator.comparing(FileEntity::getFileSize, Comparator.nullsLast(Comparator.naturalOrder()));
                case "updatedat" -> Comparator.comparing(FileEntity::getUpdatedAt, Comparator.nullsLast(Comparator.naturalOrder()));
                case "uploadedby" -> Comparator.comparing(f -> (f.getUser() != null && f.getUser().getName() != null) ? f.getUser().getName() : "", String.CASE_INSENSITIVE_ORDER);
                default -> Comparator.comparing(FileEntity::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder()));
            };
            if (order.isDescending()) {
                comp = comp.reversed();
            }
            sorted.sort(comp);
        }

        int start = (int) pageable.getOffset();
        int end = Math.min(start + pageable.getPageSize(), sorted.size());
        List<FileResponse> pageContent = (start <= end && start < sorted.size())
                ? sorted.subList(start, end).stream().map(this::toFileResponse).toList()
                : List.of();

        return new PageImpl<>(pageContent, pageable, sorted.size());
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
        return storageService.loadAsResource(entity.getStoragePath());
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

        int renameDot = cleaned.lastIndexOf('.');
        if (renameDot > 0) {
            String renameExt = cleaned.substring(renameDot).toLowerCase(Locale.ROOT);
            if (BLOCKED_EXTENSIONS.contains(renameExt)) {
                throw new IllegalArgumentException("Renaming file to an executable or script extension is prohibited: " + renameExt);
            }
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

        if (entity.getStoragePath() != null) {
            storageService.deleteFile(entity.getStoragePath());
        }

        fileRepository.delete(entity);
        log.info("File deleted successfully: id={}, user={}", id, principal != null ? principal.getUsername() : "anonymous");
    }

    private void checkFileModifyPermission(FileEntity entity, UserPrincipal principal, String action) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required to " + action + " file");
        }

        boolean isSuperAdmin = principal.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_SUPER_ADMIN"));
        boolean isAdmin = principal.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        boolean isOwner = entity.getUser() != null && entity.getUser().getId().equals(principal.getId());

        if (!isSuperAdmin && !isAdmin && !isOwner) {
            throw new AccessDeniedException("You can only " + action + " files you uploaded.");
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
