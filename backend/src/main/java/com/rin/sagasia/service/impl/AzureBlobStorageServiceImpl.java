package com.rin.sagasia.service.impl;

import com.azure.core.util.Context;
import com.azure.storage.blob.BlobClient;
import com.azure.storage.blob.BlobContainerClient;
import com.azure.storage.blob.models.BlobHttpHeaders;
import com.azure.storage.blob.models.BlobProperties;
import com.azure.storage.blob.options.BlobParallelUploadOptions;
import com.rin.sagasia.exception.ResourceNotFoundException;
import com.rin.sagasia.service.StorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.storage.provider", havingValue = "azure")
public class AzureBlobStorageServiceImpl implements StorageService {

    private final BlobContainerClient blobContainerClient;

    @Override
    public String storeFile(MultipartFile file, String storedFileName) {
        try {
            BlobClient blobClient = blobContainerClient.getBlobClient(storedFileName);

            String contentType = file.getContentType() != null && !file.getContentType().isBlank()
                    ? file.getContentType()
                    : "application/octet-stream";

            BlobHttpHeaders headers = new BlobHttpHeaders().setContentType(contentType);
            BlobParallelUploadOptions options = new BlobParallelUploadOptions(file.getInputStream(), file.getSize())
                    .setHeaders(headers);

            blobClient.uploadWithResponse(options, Context.NONE);
            log.info("Uploaded file to Azure Blob Storage container '{}': {} ({} bytes)",
                    blobContainerClient.getBlobContainerName(), storedFileName, file.getSize());

            return storedFileName;
        } catch (IOException e) {
            throw new RuntimeException("Failed to upload file to Azure Blob Storage: " + storedFileName, e);
        }
    }

    @Override
    public Resource loadAsResource(String storagePath) {
        BlobClient blobClient = blobContainerClient.getBlobClient(storagePath);

        if (!Boolean.TRUE.equals(blobClient.exists())) {
            throw new ResourceNotFoundException("File not found in Azure Blob Storage: " + storagePath);
        }

        BlobProperties properties = blobClient.getProperties();

        return new InputStreamResource(blobClient.openInputStream()) {
            @Override
            public long contentLength() {
                return properties.getBlobSize();
            }

            @Override
            public String getFilename() {
                return storagePath;
            }
        };
    }

    @Override
    public void deleteFile(String storagePath) {
        try {
            BlobClient blobClient = blobContainerClient.getBlobClient(storagePath);
            boolean deleted = blobClient.deleteIfExists();
            log.info("Deleted file from Azure Blob Storage: {}, deleted={}", storagePath, deleted);
        } catch (Exception e) {
            log.warn("Could not delete file from Azure Blob Storage: {}", storagePath, e);
        }
    }

    @Override
    public String getDirectUrl(String storagePath) {
        return blobContainerClient.getBlobClient(storagePath).getBlobUrl();
    }

    @Override
    public String getProviderType() {
        return "azure";
    }
}

