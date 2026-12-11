package com.rin.sagasia.controller;

import com.rin.sagasia.dto.document.DocumentDetailsRequest;
import com.rin.sagasia.dto.document.DocumentResponse;
import com.rin.sagasia.dto.document.DocumentStorageResponse;
import com.rin.sagasia.entity.CompanyDocument;
import com.rin.sagasia.enums.DocumentFileType;
import com.rin.sagasia.enums.DocumentVisibility;
import com.rin.sagasia.security.UserPrincipal;
import com.rin.sagasia.service.DocumentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Page;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Locale;
import java.util.List;
import java.util.UUID;

/** The Documents module (SPEC.md, section 11): for everyone signed in, leave-only users included. */
@RestController
@RequestMapping("/api/documents")
@RequiredArgsConstructor
@Tag(name = "Documents", description = "Upload, search and download work files that aren't tied to CRM records")
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("isAuthenticated()")
public class DocumentController {

    private final DocumentService documentService;

    @GetMapping
    @Operation(summary = "Search documents", description = "q searches title, file name, description, project, tags and uploader. sort: createdAt,desc (default), createdAt,asc, title,asc, title,desc, size,desc, size,asc.")
    public ResponseEntity<Page<DocumentResponse>> search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String project,
            @RequestParam(required = false) String tag,
            @RequestParam(required = false) DocumentFileType type,
            @RequestParam(required = false) UUID uploadedBy,
            @RequestParam(defaultValue = "false") boolean mine,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String sort,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(documentService.search(q, project, tag, type, uploadedBy, mine, page, size, sort, principal));
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Upload a document", description = "PDF, Word, Excel, PowerPoint, images, text, CSV or ZIP, up to 50 MB. tags: repeat the part or comma-separate.")
    public ResponseEntity<DocumentResponse> upload(
            @RequestParam("file") MultipartFile file,
            @RequestParam(required = false) String title,
            @RequestParam(required = false) String description,
            @RequestParam(required = false) String project,
            @RequestParam(required = false) List<String> tags,
            @RequestParam(required = false) DocumentVisibility visibility,
            @AuthenticationPrincipal UserPrincipal principal) {
        DocumentDetailsRequest details = new DocumentDetailsRequest(title, description, project, tags, visibility);
        return ResponseEntity.status(HttpStatus.CREATED).body(documentService.upload(file, details, principal));
    }

    @PatchMapping("/{id}")
    @Operation(summary = "Edit a document's details", description = "The uploader or a Super Admin.")
    public ResponseEntity<DocumentResponse> update(
            @PathVariable UUID id,
            @RequestBody DocumentDetailsRequest details,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(documentService.updateDetails(id, details, principal));
    }

    @PutMapping(value = "/{id}/file", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Replace the file", description = "Keeps the title, project, tags and link. The old file isn't kept.")
    public ResponseEntity<DocumentResponse> replaceFile(
            @PathVariable UUID id,
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(documentService.replaceFile(id, file, principal));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a document", description = "The uploader or a Super Admin.")
    public ResponseEntity<Void> delete(@PathVariable UUID id, @AuthenticationPrincipal UserPrincipal principal) {
        documentService.delete(id, principal);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/download")
    @Operation(summary = "Download a document")
    public ResponseEntity<Resource> download(@PathVariable UUID id, @AuthenticationPrincipal UserPrincipal principal) {
        CompanyDocument doc = documentService.getVisible(id, principal);
        return file(doc, "attachment");
    }

    @GetMapping("/{id}/view")
    @Operation(summary = "Preview a document", description = "PDF and images open in the browser; other types download.")
    public ResponseEntity<Resource> view(@PathVariable UUID id, @AuthenticationPrincipal UserPrincipal principal) {
        CompanyDocument doc = documentService.getVisible(id, principal);
        return file(doc, DocumentFileType.PREVIEWABLE.contains(doc.getFileType()) ? "inline" : "attachment");
    }

    @GetMapping("/projects")
    @Operation(summary = "Projects in use", description = "For the filter and the project picker.")
    public ResponseEntity<List<String>> projects(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(documentService.projects(principal));
    }

    @GetMapping("/tags")
    @Operation(summary = "Tags in use")
    public ResponseEntity<List<String>> tags(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(documentService.tags(principal));
    }

    @GetMapping("/storage")
    @Operation(summary = "Total space used", description = "Super Admins only.")
    public ResponseEntity<DocumentStorageResponse> storage(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(documentService.storage(principal));
    }

    /** Types that may open in the browser, by file extension. Never the type the uploader's browser sent. */
    private static final Map<String, MediaType> INLINE_TYPES = Map.of(
            "pdf", MediaType.APPLICATION_PDF,
            "png", MediaType.IMAGE_PNG,
            "jpg", MediaType.IMAGE_JPEG,
            "jpeg", MediaType.IMAGE_JPEG,
            "gif", MediaType.IMAGE_GIF,
            "webp", MediaType.parseMediaType("image/webp"));

    private ResponseEntity<Resource> file(CompanyDocument doc, String disposition) {
        // Inline only for PDF and images, typed from the extension: an upload that claims to be "text/html" or SVG can never run as a
        // page on this site. Anything else is served as a download (and never sniffed as HTML).
        String name = doc.getFileName() == null ? "" : doc.getFileName();
        String ext = name.contains(".") ? name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT) : "";
        MediaType inlineType = "inline".equals(disposition) ? INLINE_TYPES.get(ext) : null;
        ResponseEntity.BodyBuilder builder = ResponseEntity.ok()
                .contentType(inlineType != null ? inlineType : MediaType.APPLICATION_OCTET_STREAM)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.builder(inlineType != null ? "inline" : "attachment")
                                .filename(name, StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options", "nosniff");
        if (inlineType != null && !MediaType.APPLICATION_PDF.equals(inlineType)) {
            builder.header("Content-Security-Policy", "default-src 'none'; img-src 'self'; sandbox");
        }
        return builder.body(documentService.loadFile(doc));
    }
}
