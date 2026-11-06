package com.rin.sagasia.service;

import com.azure.core.http.rest.Response;
import com.azure.core.util.Context;
import com.azure.storage.blob.BlobClient;
import com.azure.storage.blob.BlobContainerClient;
import com.azure.storage.blob.models.BlobProperties;
import com.azure.storage.blob.models.BlockBlobItem;
import com.azure.storage.blob.options.BlobParallelUploadOptions;
import com.azure.storage.blob.specialized.BlobInputStream;
import com.rin.sagasia.exception.ResourceNotFoundException;
import com.rin.sagasia.service.impl.AzureBlobStorageServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.Resource;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayInputStream;
import java.io.InputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AzureBlobStorageServiceImplTest {

    @Mock
    private BlobContainerClient blobContainerClient;

    @Mock
    private BlobClient blobClient;

    @Mock
    private BlobProperties blobProperties;

    @Mock
    private BlobInputStream blobInputStream;

    private AzureBlobStorageServiceImpl storageService;

    @BeforeEach
    void setUp() {
        storageService = new AzureBlobStorageServiceImpl(blobContainerClient);
    }

    @Test
    void storeFile_uploadsToAzureBlobStorage() {
        String storedFileName = "test-uuid.pdf";
        byte[] content = "Azure Blob Storage test content".getBytes();
        MockMultipartFile file = new MockMultipartFile("file", "original.pdf", "application/pdf", content);

        when(blobContainerClient.getBlobClient(storedFileName)).thenReturn(blobClient);
        when(blobContainerClient.getBlobContainerName()).thenReturn("crm-files");

        String result = storageService.storeFile(file, storedFileName);

        assertThat(result).isEqualTo(storedFileName);
        ArgumentCaptor<BlobParallelUploadOptions> optionsCaptor = ArgumentCaptor.forClass(BlobParallelUploadOptions.class);
        verify(blobClient).uploadWithResponse(optionsCaptor.capture(), eq(Context.NONE));

        BlobParallelUploadOptions capturedOptions = optionsCaptor.getValue();
        assertThat(capturedOptions.getHeaders().getContentType()).isEqualTo("application/pdf");
        assertThat(capturedOptions.getOptionalLength()).isEqualTo((long) content.length);
    }

    @Test
    void loadAsResource_whenExists_returnsStreamResource() throws Exception {
        String storagePath = "test-uuid.pdf";
        when(blobContainerClient.getBlobClient(storagePath)).thenReturn(blobClient);
        when(blobClient.exists()).thenReturn(true);
        when(blobClient.getProperties()).thenReturn(blobProperties);
        when(blobProperties.getBlobSize()).thenReturn(1024L);
        when(blobClient.openInputStream()).thenReturn(blobInputStream);

        Resource resource = storageService.loadAsResource(storagePath);

        assertThat(resource).isNotNull();
        assertThat(resource.contentLength()).isEqualTo(1024L);
        assertThat(resource.getFilename()).isEqualTo(storagePath);
        verify(blobClient).openInputStream();
    }

    @Test
    void loadAsResource_whenNotFound_throwsResourceNotFoundException() {
        String storagePath = "missing.pdf";
        when(blobContainerClient.getBlobClient(storagePath)).thenReturn(blobClient);
        when(blobClient.exists()).thenReturn(false);

        assertThatThrownBy(() -> storageService.loadAsResource(storagePath))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("File not found in Azure Blob Storage");
    }

    @Test
    void deleteFile_deletesBlobIfExists() {
        String storagePath = "test-uuid.pdf";
        when(blobContainerClient.getBlobClient(storagePath)).thenReturn(blobClient);
        when(blobClient.deleteIfExists()).thenReturn(true);

        storageService.deleteFile(storagePath);

        verify(blobClient).deleteIfExists();
    }

    @Test
    void getDirectUrl_returnsBlobUrl() {
        String storagePath = "test-uuid.pdf";
        when(blobContainerClient.getBlobClient(storagePath)).thenReturn(blobClient);
        when(blobClient.getBlobUrl()).thenReturn("https://account.blob.core.windows.net/crm-files/test-uuid.pdf");

        String url = storageService.getDirectUrl(storagePath);

        assertThat(url).isEqualTo("https://account.blob.core.windows.net/crm-files/test-uuid.pdf");
    }

    @Test
    void getProviderType_returnsAzure() {
        assertThat(storageService.getProviderType()).isEqualTo("azure");
    }
}

