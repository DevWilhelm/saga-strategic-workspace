package com.rin.sagasia.config;

import com.azure.storage.blob.BlobContainerClient;
import com.azure.storage.blob.BlobServiceClient;
import com.azure.storage.blob.BlobServiceClientBuilder;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

@Slf4j
@Configuration
@ConditionalOnProperty(name = "app.storage.provider", havingValue = "azure")
@ConfigurationProperties(prefix = "azure.storage")
@Getter
@Setter
public class AzureBlobStorageConfig {

    private String connectionString;
    private String accountName;
    private String accountKey;
    private String containerName = "crm-files";
    private String blobEndpoint;

    @Bean
    public BlobServiceClient blobServiceClient() {
        BlobServiceClientBuilder builder = new BlobServiceClientBuilder();

        if (StringUtils.hasText(connectionString)) {
            log.info("Configuring Azure BlobServiceClient using connection string");
            builder.connectionString(connectionString.trim());
        } else if (StringUtils.hasText(accountName) && StringUtils.hasText(accountKey)) {
            log.info("Configuring Azure BlobServiceClient using accountName and accountKey");
            String connStr = String.format(
                    "DefaultEndpointsProtocol=https;AccountName=%s;AccountKey=%s;EndpointSuffix=core.windows.net",
                    accountName.trim(), accountKey.trim()
            );
            builder.connectionString(connStr);
        } else if (StringUtils.hasText(blobEndpoint)) {
            log.info("Configuring Azure BlobServiceClient using blobEndpoint: {}", blobEndpoint);
            builder.endpoint(blobEndpoint.trim());
        } else {
            throw new IllegalStateException(
                    "Azure storage is enabled ('app.storage.provider=azure'), but none of the required credentials " +
                    "were provided. Please set 'AZURE_STORAGE_CONNECTION_STRING' (or 'AZURE_STORAGE_ACCOUNT_NAME' and " +
                    "'AZURE_STORAGE_ACCOUNT_KEY') in your environment."
            );
        }

        return builder.buildClient();
    }

    @Bean
    public BlobContainerClient blobContainerClient(BlobServiceClient blobServiceClient) {
        String container = StringUtils.hasText(containerName) ? containerName.trim() : "crm-files";
        BlobContainerClient containerClient = blobServiceClient.getBlobContainerClient(container);
        try {
            if (!containerClient.exists()) {
                containerClient.createIfNotExists();
                log.info("Created Azure Blob Storage container: '{}'", container);
            } else {
                log.info("Connected to existing Azure Blob Storage container: '{}'", container);
            }
        } catch (Exception e) {
            log.warn("Could not auto-create or verify Azure Blob Storage container '{}': {}. " +
                    "Operations will proceed assuming container exists or has restricted access.", container, e.getMessage());
        }
        return containerClient;
    }
}

