package com.rin.sagasia.service.impl;

import com.rin.sagasia.config.S3StorageConfig;
import com.rin.sagasia.exception.ResourceNotFoundException;
import com.rin.sagasia.service.StorageService;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.HeadBucketRequest;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.IOException;
import java.io.InputStream;

/**
 * Stores uploads in an S3-compatible bucket such as DigitalOcean Spaces.
 * Objects are private: downloads stream through the backend, which checks permissions first.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.storage.provider", havingValue = "s3")
public class S3StorageServiceImpl implements StorageService {

    private static final String DEFAULT_CONTENT_TYPE = "application/octet-stream";

    private final S3Client s3Client;
    private final S3StorageConfig config;

    /** Logs a warning at startup when the bucket can't be reached, so a wrong setting shows early. */
    @PostConstruct
    void checkBucket() {
        try {
            s3Client.headBucket(HeadBucketRequest.builder().bucket(config.bucketName()).build());
            log.info("Connected to S3 bucket '{}'", config.bucketName());
        } catch (Exception e) {
            log.warn("Could not reach S3 bucket '{}': {}. Uploads will fail until this is fixed.",
                    config.bucketName(), e.getMessage());
        }
    }

    @Override
    public String storeFile(MultipartFile file, String storedFileName) {
        String key = config.normalizedKeyPrefix() + storedFileName;
        String contentType = file.getContentType() != null && !file.getContentType().isBlank()
                ? file.getContentType()
                : DEFAULT_CONTENT_TYPE;
        PutObjectRequest request = PutObjectRequest.builder()
                .bucket(config.bucketName())
                .key(key)
                .contentType(contentType)
                .contentLength(file.getSize())
                .build();
        try (InputStream in = file.getInputStream()) {
            s3Client.putObject(request, RequestBody.fromInputStream(in, file.getSize()));
        } catch (IOException e) {
            throw new RuntimeException("Failed to upload file to S3: " + key, e);
        }
        log.info("Uploaded file to S3 bucket '{}': {} ({} bytes)", config.bucketName(), key, file.getSize());
        return key;
    }

    @Override
    public Resource loadAsResource(String storagePath) {
        ResponseInputStream<GetObjectResponse> object;
        try {
            object = s3Client.getObject(GetObjectRequest.builder()
                    .bucket(config.bucketName())
                    .key(storagePath)
                    .build());
        } catch (NoSuchKeyException e) {
            throw new ResourceNotFoundException("File not found in S3 storage: " + storagePath);
        }
        Long length = object.response().contentLength();
        return new InputStreamResource(object) {
            @Override
            public long contentLength() throws IOException {
                return length != null ? length : super.contentLength();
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
            s3Client.deleteObject(DeleteObjectRequest.builder()
                    .bucket(config.bucketName())
                    .key(storagePath)
                    .build());
            log.info("Deleted file from S3 bucket '{}': {}", config.bucketName(), storagePath);
        } catch (Exception e) {
            log.warn("Could not delete file from S3: {}", storagePath, e);
        }
    }

    @Override
    public String getProviderType() {
        return "s3";
    }
}
