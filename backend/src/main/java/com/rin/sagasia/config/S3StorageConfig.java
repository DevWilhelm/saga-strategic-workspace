package com.rin.sagasia.config;

import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.checksums.RequestChecksumCalculation;
import software.amazon.awssdk.core.checksums.ResponseChecksumValidation;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3ClientBuilder;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;

/**
 * S3-compatible object storage, used when app.storage.provider=s3.
 * Works with DigitalOcean Spaces (set the endpoint to the bucket's region, e.g.
 * https://sgp1.digitaloceanspaces.com), AWS S3 (leave the endpoint empty) and MinIO
 * (set path-style-access=true). The bucket must already exist; the app never creates it.
 */
@Slf4j
@Configuration
@ConditionalOnProperty(name = "app.storage.provider", havingValue = "s3")
@ConfigurationProperties(prefix = "s3.storage")
@Getter
@Setter
public class S3StorageConfig {

    /** Service URL. Empty means AWS S3 itself. */
    private String endpoint;
    /** Signing region. Spaces ignores it, so us-east-1 works there. */
    private String region = "us-east-1";
    private String bucket;
    private String accessKey;
    private String secretKey;
    /** Put the bucket in the path instead of the host name. Needed for MinIO and most local S3 servers. */
    private boolean pathStyleAccess = false;
    /** Optional folder inside the bucket, e.g. "crm-files/". */
    private String keyPrefix = "";

    @Bean(destroyMethod = "close")
    public S3Client s3Client() {
        List<String> missing = new ArrayList<>();
        if (!StringUtils.hasText(bucket)) missing.add("S3_BUCKET");
        if (!StringUtils.hasText(accessKey)) missing.add("S3_ACCESS_KEY");
        if (!StringUtils.hasText(secretKey)) missing.add("S3_SECRET_KEY");
        if (!missing.isEmpty()) {
            throw new IllegalStateException("S3 storage is enabled ('app.storage.provider=s3'), but "
                    + String.join(", ", missing) + " is not set.");
        }

        S3ClientBuilder builder = S3Client.builder()
                .region(Region.of(StringUtils.hasText(region) ? region.trim() : "us-east-1"))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(accessKey.trim(), secretKey.trim())))
                .forcePathStyle(pathStyleAccess)
                // Newer SDKs add checksum headers by default that some S3-compatible services
                // (including Spaces) reject; only send them when an operation requires it.
                .requestChecksumCalculation(RequestChecksumCalculation.WHEN_REQUIRED)
                .responseChecksumValidation(ResponseChecksumValidation.WHEN_REQUIRED);
        if (StringUtils.hasText(endpoint)) {
            builder.endpointOverride(URI.create(endpoint.trim()));
        }
        log.info("Configuring S3 storage: endpoint={}, bucket={}",
                StringUtils.hasText(endpoint) ? endpoint.trim() : "AWS default", bucket.trim());
        return builder.build();
    }

    /** The bucket name, trimmed. */
    public String bucketName() {
        return bucket == null ? null : bucket.trim();
    }

    /** The key prefix, with a trailing slash when one is set. */
    public String normalizedKeyPrefix() {
        if (!StringUtils.hasText(keyPrefix)) {
            return "";
        }
        String prefix = keyPrefix.trim();
        while (prefix.startsWith("/")) {
            prefix = prefix.substring(1);
        }
        return prefix.isEmpty() || prefix.endsWith("/") ? prefix : prefix + "/";
    }
}
