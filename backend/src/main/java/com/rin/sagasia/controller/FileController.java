package com.rin.sagasia.controller;

import com.rin.sagasia.dto.FileResponse;
import com.rin.sagasia.dto.UpdateFileNameRequest;
import com.rin.sagasia.entity.FileEntity;
import com.rin.sagasia.security.UserPrincipal;
import com.rin.sagasia.service.FileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/files")
@RequiredArgsConstructor
@Tag(name = "File Management", description = "Upload, explore, download, and manage file assets automatically bound to the current user")
@SecurityRequirement(name = "bearerAuth")
public class FileController {

    private final FileService fileService;

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Upload single file", description = "Upload a file asset. The file is automatically bound to the currently authenticated user, with optional account and contact linkage.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "File uploaded and registered successfully"),
            @ApiResponse(responseCode = "400", description = "Empty file or invalid upload request"),
            @ApiResponse(responseCode = "401", description = "Unauthorized - Missing or invalid Bearer token")
    })
    public ResponseEntity<FileResponse> uploadFile(
            @Parameter(description = "File to upload", required = true)
            @RequestParam("file") MultipartFile file,
            @Parameter(description = "Optional account UUID to link")
            @RequestParam(value = "accountId", required = false) UUID accountId,
            @Parameter(description = "Optional contact UUID to link")
            @RequestParam(value = "contactId", required = false) UUID contactId,
            @AuthenticationPrincipal UserPrincipal principal) {
        FileResponse response = fileService.uploadFile(file, accountId, contactId, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping(value = "/upload-multiple", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Upload multiple files", description = "Upload multiple files at once. All files are automatically bound to the currently authenticated user, with optional account and contact linkage.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Files uploaded and registered successfully"),
            @ApiResponse(responseCode = "400", description = "No files provided or invalid upload request"),
            @ApiResponse(responseCode = "401", description = "Unauthorized - Missing or invalid Bearer token")
    })
    public ResponseEntity<List<FileResponse>> uploadMultipleFiles(
            @Parameter(description = "List of files to upload", required = true)
            @RequestParam("files") List<MultipartFile> files,
            @Parameter(description = "Optional account UUID to link")
            @RequestParam(value = "accountId", required = false) UUID accountId,
            @Parameter(description = "Optional contact UUID to link")
            @RequestParam(value = "contactId", required = false) UUID contactId,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<FileResponse> responses = fileService.uploadMultipleFiles(files, accountId, contactId, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(responses);
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "List all uploaded files", description = "Retrieve a paginated list of uploaded files with uploader details. Supports search by file name or uploader.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Files retrieved successfully"),
            @ApiResponse(responseCode = "401", description = "Unauthorized")
    })
    public ResponseEntity<Page<FileResponse>> getAllFiles(
            @Parameter(description = "Search keyword for file name or uploader name/email")
            @RequestParam(required = false) String q,
            @Parameter(description = "Filter by uploader user UUID")
            @RequestParam(required = false) UUID userId,
            @PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(fileService.getAllFiles(q, userId, pageable));
    }

    @GetMapping("/my")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "List my uploaded files", description = "Retrieve all files uploaded by the currently authenticated user.")
    public ResponseEntity<List<FileResponse>> getMyFiles(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(fileService.getMyFiles(principal));
    }

    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Get file metadata", description = "Retrieve metadata and details for a specific uploaded file by UUID.")
    public ResponseEntity<FileResponse> getFileById(@PathVariable UUID id) {
        return ResponseEntity.ok(fileService.getFileById(id));
    }

    @GetMapping("/{id}/download")
    @Operation(summary = "Download file", description = "Download the raw file as an attachment.")
    public ResponseEntity<Resource> downloadFile(@PathVariable UUID id) {
        FileEntity entity = fileService.getFileEntity(id);
        Resource resource = fileService.loadFileAsResource(id);

        String encodedFileName = URLEncoder.encode(entity.getFileName(), StandardCharsets.UTF_8).replace("+", "%20");
        String contentType = entity.getContentType() != null ? entity.getContentType() : MediaType.APPLICATION_OCTET_STREAM_VALUE;

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(contentType))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + entity.getFileName() + "\"; filename*=UTF-8''" + encodedFileName)
                .body(resource);
    }

    @GetMapping("/{id}/view")
    @Operation(summary = "Preview / view file inline", description = "Stream file for inline browser viewing (e.g. images, PDFs).")
    public ResponseEntity<Resource> viewFile(@PathVariable UUID id) {
        FileEntity entity = fileService.getFileEntity(id);
        Resource resource = fileService.loadFileAsResource(id);

        String encodedFileName = URLEncoder.encode(entity.getFileName(), StandardCharsets.UTF_8).replace("+", "%20");
        String contentType = entity.getContentType() != null ? entity.getContentType() : MediaType.APPLICATION_OCTET_STREAM_VALUE;

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(contentType))
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + entity.getFileName() + "\"; filename*=UTF-8''" + encodedFileName)
                .body(resource);
    }

    @PatchMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Rename file", description = "Update the file name of an uploaded file. Only the uploader or an admin can rename.")
    public ResponseEntity<FileResponse> renameFile(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateFileNameRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(fileService.updateFileName(id, request.fileName(), principal));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Delete file", description = "Permanently delete an uploaded file from disk and database. Only the uploader or an admin can delete.")
    public ResponseEntity<Void> deleteFile(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserPrincipal principal) {
        fileService.deleteFile(id, principal);
        return ResponseEntity.noContent().build();
    }
}

