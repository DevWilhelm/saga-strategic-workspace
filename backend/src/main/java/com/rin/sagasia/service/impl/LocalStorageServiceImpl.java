package com.rin.sagasia.service.impl;

import com.rin.sagasia.config.AppProperties;
import com.rin.sagasia.exception.ResourceNotFoundException;
import com.rin.sagasia.service.StorageService;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;

@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.storage.provider", havingValue = "local", matchIfMissing = true)
public class LocalStorageServiceImpl implements StorageService {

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
            log.info("Local file storage initialized at: {}", this.uploadPath);
        } catch (IOException e) {
            throw new RuntimeException("Could not initialize local file storage directory: " + this.uploadPath, e);
        }
    }

    @Override
    public String storeFile(MultipartFile file, String storedFileName) {
        try {
            Path targetLocation = this.uploadPath.resolve(storedFileName).normalize();
            // Stored names may include a folder (e.g. "documents/…"); it must stay inside the upload folder.
            if (!targetLocation.startsWith(this.uploadPath)) {
                throw new IllegalArgumentException("Invalid storage path: " + storedFileName);
            }
            Files.createDirectories(targetLocation.getParent());
            Files.copy(file.getInputStream(), targetLocation, StandardCopyOption.REPLACE_EXISTING);
            log.debug("Stored file locally at: {}", targetLocation);
            return storedFileName;
        } catch (IOException e) {
            throw new RuntimeException("Failed to store file on local disk: " + storedFileName, e);
        }
    }

    @Override
    public Resource loadAsResource(String storagePath) {
        try {
            Path filePath = this.uploadPath.resolve(storagePath).normalize();
            // Prevent path traversal: resolved path must be inside uploadPath
            if (!filePath.startsWith(this.uploadPath)) {
                throw new ResourceNotFoundException("Access denied: invalid file path.");
            }
            Resource resource = new UrlResource(filePath.toUri());
            if (resource.exists() && resource.isReadable()) {
                return resource;
            } else {
                throw new ResourceNotFoundException("File resource could not be found or read on disk for: " + storagePath);
            }
        } catch (MalformedURLException e) {
            throw new ResourceNotFoundException("Invalid file path for: " + storagePath);
        }
    }

    @Override
    public void deleteFile(String storagePath) {
        try {
            Path filePath = this.uploadPath.resolve(storagePath).normalize();
            // Prevent path traversal: resolved path must be inside uploadPath
            if (!filePath.startsWith(this.uploadPath)) {
                log.warn("Attempted path traversal on delete, ignoring: {}", storagePath);
                return;
            }
            Files.deleteIfExists(filePath);
            log.debug("Deleted local file: {}", filePath);
        } catch (IOException e) {
            log.warn("Could not delete physical file on disk: {}", storagePath, e);
        }
    }

    @Override
    public String getProviderType() {
        return "local";
    }
}

