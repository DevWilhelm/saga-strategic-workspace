package com.rin.sagasia.service;

import com.azure.storage.blob.BlobContainerClient;
import com.azure.storage.blob.BlobServiceClient;
import com.rin.sagasia.config.AzureBlobStorageConfig;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class AzureBlobStorageConfigTest {

    @Test
    void blobServiceClient_withConnectionString_buildsClient() {
        AzureBlobStorageConfig config = new AzureBlobStorageConfig();
        config.setConnectionString("DefaultEndpointsProtocol=https;AccountName=testacc;AccountKey=dGVzdGtleQ==;EndpointSuffix=core.windows.net");

        BlobServiceClient client = config.blobServiceClient();
        assertThat(client).isNotNull();
        assertThat(client.getAccountName()).isEqualTo("testacc");
    }

    @Test
    void blobServiceClient_withAccountNameAndKey_buildsClient() {
        AzureBlobStorageConfig config = new AzureBlobStorageConfig();
        config.setAccountName("myaccount");
        config.setAccountKey("dGVzdGtleQ==");

        BlobServiceClient client = config.blobServiceClient();
        assertThat(client).isNotNull();
        assertThat(client.getAccountName()).isEqualTo("myaccount");
    }

    @Test
    void blobServiceClient_withoutCredentials_throwsIllegalStateException() {
        AzureBlobStorageConfig config = new AzureBlobStorageConfig();

        assertThatThrownBy(config::blobServiceClient)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("none of the required credentials were provided");
    }

    @Test
    void blobContainerClient_configuresContainer() {
        AzureBlobStorageConfig config = new AzureBlobStorageConfig();
        config.setContainerName("custom-container");

        BlobServiceClient mockServiceClient = mock(BlobServiceClient.class);
        BlobContainerClient mockContainerClient = mock(BlobContainerClient.class);
        when(mockServiceClient.getBlobContainerClient("custom-container")).thenReturn(mockContainerClient);
        when(mockContainerClient.exists()).thenReturn(false);

        BlobContainerClient result = config.blobContainerClient(mockServiceClient);

        assertThat(result).isNotNull();
        verify(mockContainerClient).createIfNotExists();
    }
}

