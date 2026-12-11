package com.rin.sagasia.service.impl;

import com.rin.sagasia.dto.document.DocumentDetailsRequest;
import com.rin.sagasia.dto.document.DocumentResponse;
import com.rin.sagasia.dto.document.DocumentStorageResponse;
import com.rin.sagasia.entity.CompanyDocument;
import com.rin.sagasia.entity.User;
import com.rin.sagasia.enums.DocumentFileType;
import com.rin.sagasia.enums.DocumentVisibility;
import com.rin.sagasia.enums.Role;
import com.rin.sagasia.exception.FieldValidationException;
import com.rin.sagasia.exception.ResourceNotFoundException;
import com.rin.sagasia.repository.CompanyDocumentRepository;
import com.rin.sagasia.repository.UserRepository;
import com.rin.sagasia.security.UserPrincipal;
import com.rin.sagasia.service.DocumentService;
import com.rin.sagasia.service.StorageService;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

/**
 * The Documents module (SPEC.md, section 11). Everyone signed in can upload and search; "Only me" documents are
 * seen by their uploader and Super Admins (E2); the uploader and Super Admins edit and delete.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentServiceImpl implements DocumentService {

    static final String STORAGE_FOLDER = "documents/";
    private static final int TITLE_MAX = 200;
    private static final int PROJECT_MAX = 120;
    private static final int DESCRIPTION_MAX = 2000;
    private static final int TAG_MAX = 40;
    private static final int TAGS_MAX = 10;
    private static final int PAGE_SIZE_MAX = 100;
    private static final String TYPES_ALLOWED =
            "This file type isn't allowed. Use PDF, Word, Excel, PowerPoint, an image (PNG, JPG, GIF, WebP), text, CSV or ZIP.";

    private final CompanyDocumentRepository documentRepository;
    private final UserRepository userRepository;
    private final StorageService storageService;

    // ------------------------------------------------------------------ search (E4, E8)

    @Override
    @Transactional(readOnly = true)
    public Page<DocumentResponse> search(String q, String project, String tag, DocumentFileType type, UUID uploadedBy,
                                         boolean mine, int page, int size, String sort, UserPrincipal actor) {
        Specification<CompanyDocument> spec = visibleTo(actor);
        if (StringUtils.hasText(q)) {
            String like = "%" + q.trim().toLowerCase(Locale.ROOT) + "%";
            spec = spec.and((root, query, cb) -> {
                Join<CompanyDocument, User> uploader = root.join("uploadedBy", JoinType.LEFT);
                return cb.or(
                        cb.like(cb.lower(root.get("title")), like),
                        cb.like(cb.lower(root.get("fileName")), like),
                        cb.like(cb.lower(cb.coalesce(root.get("description"), "")), like),
                        cb.like(cb.lower(cb.coalesce(root.get("project"), "")), like),
                        cb.like(cb.lower(cb.coalesce(root.get("tags"), "")), like),
                        cb.like(cb.lower(uploader.get("name")), like));
            });
        }
        if (StringUtils.hasText(project)) {
            String p = project.trim().toLowerCase(Locale.ROOT);
            spec = spec.and((root, query, cb) -> cb.equal(cb.lower(root.get("project")), p));
        }
        if (StringUtils.hasText(tag)) {
            // Tags are stored as "a,b,c": match a whole tag, not part of one.
            String t = "%," + tag.trim().toLowerCase(Locale.ROOT) + ",%";
            spec = spec.and((root, query, cb) ->
                    cb.like(cb.lower(cb.concat(cb.concat(",", cb.coalesce(root.get("tags"), "")), ",")), t));
        }
        if (type != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("fileType"), type));
        }
        UUID owner = mine ? actor.getId() : uploadedBy;
        if (owner != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("uploadedBy").get("id"), owner));
        }
        int pageSize = Math.min(Math.max(size, 1), PAGE_SIZE_MAX);
        Page<CompanyDocument> found = documentRepository.findAll(spec, PageRequest.of(Math.max(page, 0), pageSize, sortOf(sort)));
        return found.map(d -> toResponse(d, actor));
    }

    /** E2: everyone's "Everyone" documents, your own "Only me" ones; Super Admins see all. */
    private static Specification<CompanyDocument> visibleTo(UserPrincipal actor) {
        return (root, query, cb) -> {
            if (actor.getRole() == Role.SUPER_ADMIN) {
                return cb.conjunction();
            }
            Predicate shared = cb.equal(root.get("visibility"), DocumentVisibility.EVERYONE);
            Predicate own = cb.equal(root.get("uploadedBy").get("id"), actor.getId());
            return cb.or(shared, own);
        };
    }

    private static Sort sortOf(String sort) {
        String s = sort == null ? "" : sort.trim();
        return switch (s) {
            case "title,asc" -> Sort.by(Sort.Order.asc("title").ignoreCase(), Sort.Order.desc("createdAt"));
            case "title,desc" -> Sort.by(Sort.Order.desc("title").ignoreCase(), Sort.Order.desc("createdAt"));
            case "size,desc" -> Sort.by(Sort.Order.desc("fileSize"), Sort.Order.desc("createdAt"));
            case "size,asc" -> Sort.by(Sort.Order.asc("fileSize"), Sort.Order.desc("createdAt"));
            case "createdAt,asc" -> Sort.by(Sort.Order.asc("createdAt"));
            default -> Sort.by(Sort.Order.desc("createdAt"), Sort.Order.asc("id"));   // newest first
        };
    }

    // ------------------------------------------------------------------ upload, edit, replace, delete

    @Override
    @Transactional
    public DocumentResponse upload(MultipartFile file, DocumentDetailsRequest details, UserPrincipal actor) {
        DocumentFileType type = checkFile(file);
        String fileName = cleanFileName(file);
        DocumentDetailsRequest d = details != null ? details : new DocumentDetailsRequest(null, null, null, null, null);
        String title = StringUtils.hasText(d.title()) ? d.title().trim() : withoutExtension(fileName);
        List<Map<String, String>> errors = checkDetails(title, d);
        if (!errors.isEmpty()) {
            throw new FieldValidationException(errors);
        }
        User uploader = userRepository.findById(actor.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + actor.getId()));
        String storagePath = storageService.storeFile(file, STORAGE_FOLDER + UUID.randomUUID() + extension(fileName));
        CompanyDocument saved = documentRepository.save(CompanyDocument.builder()
                .title(title)
                .description(trimToNull(d.description()))
                .project(trimToNull(d.project()))
                .tags(joinTags(d.tags()))
                .visibility(d.visibility() != null ? d.visibility() : DocumentVisibility.EVERYONE)
                .fileName(fileName)
                .contentType(contentType(file))
                .fileType(type)
                .fileSize(file.getSize())
                .storagePath(storagePath)
                .uploadedBy(uploader)
                .fileUpdatedAt(Instant.now())
                .build());
        return toResponse(saved, actor);
    }

    @Override
    @Transactional
    public DocumentResponse updateDetails(UUID id, DocumentDetailsRequest d, UserPrincipal actor) {
        CompanyDocument doc = editable(id, actor);
        if (d == null) {
            return toResponse(doc, actor);
        }
        String title = d.title() != null ? d.title().trim() : doc.getTitle();
        List<Map<String, String>> errors = checkDetails(title, d);
        if (title.isEmpty()) {
            errors.add(0, error("title", "Enter a title."));
        }
        if (!errors.isEmpty()) {
            throw new FieldValidationException(errors);
        }
        doc.setTitle(title);
        if (d.description() != null) doc.setDescription(trimToNull(d.description()));
        if (d.project() != null) doc.setProject(trimToNull(d.project()));
        if (d.tags() != null) doc.setTags(joinTags(d.tags()));
        if (d.visibility() != null) doc.setVisibility(d.visibility());
        return toResponse(doc, actor);
    }

    @Override
    @Transactional
    public DocumentResponse replaceFile(UUID id, MultipartFile file, UserPrincipal actor) {
        CompanyDocument doc = editable(id, actor);
        DocumentFileType type = checkFile(file);
        String fileName = cleanFileName(file);
        String oldPath = doc.getStoragePath();
        String newPath = storageService.storeFile(file, STORAGE_FOLDER + UUID.randomUUID() + extension(fileName));
        doc.setFileName(fileName);
        doc.setContentType(contentType(file));
        doc.setFileType(type);
        doc.setFileSize(file.getSize());
        doc.setStoragePath(newPath);
        doc.setFileUpdatedAt(Instant.now());
        documentRepository.saveAndFlush(doc);
        deleteStoredQuietly(oldPath);   // E6: the old version isn't kept
        return toResponse(doc, actor);
    }

    @Override
    @Transactional
    public void delete(UUID id, UserPrincipal actor) {
        CompanyDocument doc = editable(id, actor);
        String path = doc.getStoragePath();
        documentRepository.delete(doc);
        documentRepository.flush();
        deleteStoredQuietly(path);
    }

    private void deleteStoredQuietly(String path) {
        try {
            storageService.deleteFile(path);
        } catch (RuntimeException e) {
            // The record is gone either way; a leftover file is only wasted space.
            log.warn("Could not delete stored document file {}: {}", path, e.getMessage());
        }
    }

    // ------------------------------------------------------------------ reading

    @Override
    @Transactional(readOnly = true)
    public CompanyDocument getVisible(UUID id, UserPrincipal actor) {
        CompanyDocument doc = documentRepository.findById(id).orElse(null);
        // "Only me" documents of other people are reported as not found, so their existence isn't revealed.
        if (doc == null || !canSee(doc, actor)) {
            throw new ResourceNotFoundException("Document not found.");
        }
        doc.getUploadedBy().getName();   // load it while the transaction is open
        return doc;
    }

    @Override
    public Resource loadFile(CompanyDocument document) {
        return storageService.loadAsResource(document.getStoragePath());
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> projects(UserPrincipal actor) {
        return documentRepository.findAll(visibleTo(actor)).stream()
                .map(CompanyDocument::getProject)
                .filter(StringUtils::hasText)
                .collect(Collectors.toCollection(() -> new TreeSet<>(String.CASE_INSENSITIVE_ORDER)))
                .stream().toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> tags(UserPrincipal actor) {
        return documentRepository.findAll(visibleTo(actor)).stream()
                .flatMap(d -> splitTags(d.getTags()).stream())
                .collect(Collectors.toCollection(() -> new TreeSet<>(String.CASE_INSENSITIVE_ORDER)))
                .stream().toList();
    }

    @Override
    @Transactional(readOnly = true)
    public DocumentStorageResponse storage(UserPrincipal actor) {
        if (actor.getRole() != Role.SUPER_ADMIN) {
            throw new AccessDeniedException("Only Super Admins can see the total space used.");
        }
        return new DocumentStorageResponse(documentRepository.count(), documentRepository.totalFileSize());
    }

    // ------------------------------------------------------------------ rules and helpers

    private static boolean canSee(CompanyDocument doc, UserPrincipal actor) {
        return doc.getVisibility() == DocumentVisibility.EVERYONE || canEdit(doc, actor);
    }

    /** The uploader and Super Admins (11.1). */
    private static boolean canEdit(CompanyDocument doc, UserPrincipal actor) {
        return actor.getRole() == Role.SUPER_ADMIN || doc.getUploadedBy().getId().equals(actor.getId());
    }

    private CompanyDocument editable(UUID id, UserPrincipal actor) {
        CompanyDocument doc = getVisible(id, actor);
        if (!canEdit(doc, actor)) {
            throw new AccessDeniedException("Only the person who uploaded this document, or a Super Admin, can change it.");
        }
        return doc;
    }

    private static DocumentFileType checkFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new FieldValidationException("file", "Choose a file to upload.");
        }
        DocumentFileType type = DocumentFileType.fromFileName(file.getOriginalFilename());
        if (type == null) {
            throw new FieldValidationException("file", TYPES_ALLOWED);
        }
        return type;
    }

    private static List<Map<String, String>> checkDetails(String title, DocumentDetailsRequest d) {
        List<Map<String, String>> errors = new ArrayList<>();
        if (title.length() > TITLE_MAX) errors.add(error("title", "Keep the title under " + TITLE_MAX + " characters."));
        if (d.project() != null && d.project().trim().length() > PROJECT_MAX) {
            errors.add(error("project", "Keep the project name under " + PROJECT_MAX + " characters."));
        }
        if (d.description() != null && d.description().length() > DESCRIPTION_MAX) {
            errors.add(error("description", "Keep the description under " + DESCRIPTION_MAX + " characters."));
        }
        List<String> tags = cleanTags(d.tags());
        if (tags.size() > TAGS_MAX) errors.add(error("tags", "Use at most " + TAGS_MAX + " tags."));
        if (tags.stream().anyMatch(t -> t.length() > TAG_MAX)) errors.add(error("tags", "Keep each tag under " + TAG_MAX + " characters."));
        return errors;
    }

    private static String cleanFileName(MultipartFile file) {
        String name = file.getOriginalFilename() != null ? StringUtils.cleanPath(file.getOriginalFilename()) : "file";
        name = name.substring(name.lastIndexOf('/') + 1);
        if (name.contains("..") || name.isBlank()) {
            throw new FieldValidationException("file", "This file name isn't allowed.");
        }
        return name.length() > 255 ? name.substring(name.length() - 255) : name;
    }

    private static String contentType(MultipartFile file) {
        return StringUtils.hasText(file.getContentType()) ? file.getContentType() : "application/octet-stream";
    }

    private static String extension(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot < 0 ? "" : fileName.substring(dot).toLowerCase(Locale.ROOT);
    }

    private static String withoutExtension(String fileName) {
        int dot = fileName.lastIndexOf('.');
        String base = dot > 0 ? fileName.substring(0, dot) : fileName;
        return base.length() > TITLE_MAX ? base.substring(0, TITLE_MAX) : base;
    }

    /** Trimmed, without blanks, commas or duplicates (case-insensitive), in the order given. */
    static List<String> cleanTags(List<String> tags) {
        if (tags == null) return List.of();
        Map<String, String> unique = new LinkedHashMap<>();
        for (String t : tags) {
            if (t == null) continue;
            for (String part : t.split(",")) {
                String clean = part.trim();
                if (!clean.isEmpty()) unique.putIfAbsent(clean.toLowerCase(Locale.ROOT), clean);
            }
        }
        return new ArrayList<>(unique.values());
    }

    private static String joinTags(List<String> tags) {
        List<String> clean = cleanTags(tags);
        return clean.isEmpty() ? null : String.join(",", clean);
    }

    private static List<String> splitTags(String tags) {
        return StringUtils.hasText(tags) ? cleanTags(List.of(tags)) : List.of();
    }

    private static String trimToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static Map<String, String> error(String field, String message) {
        return Map.of("field", field, "message", message);
    }

    private static DocumentResponse toResponse(CompanyDocument d, UserPrincipal actor) {
        User u = d.getUploadedBy();
        return new DocumentResponse(d.getId(), d.getTitle(), d.getDescription(), d.getProject(), splitTags(d.getTags()),
                d.getVisibility(), d.getFileName(), d.getContentType(), d.getFileType(), d.getFileSize(),
                u.getId(), u.getName(), d.getCreatedAt(), d.getUpdatedAt(), d.getFileUpdatedAt(),
                canEdit(d, actor), DocumentFileType.PREVIEWABLE.contains(d.getFileType()));
    }
}
