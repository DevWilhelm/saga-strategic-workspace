package com.rin.sagasia.service;

import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

public interface StorageService {

    /**
     * Stores a multipart file and returns the storage path or blob reference.
     *
     * @param file the uploaded multipart file
     * @param storedFileName unique generated file name (e.g. UUID + extension)
     * @return storage path or blob identifier
     */
    String storeFile(MultipartFile file, String storedFileName);

    /**
     * Loads a file resource for download or inline preview streaming.
     *
     * @param storagePath the storage reference returned by storeFile
     * @return Spring Resource
     */
    Resource loadAsResource(String storagePath);

    /**
     * Deletes a stored file from the underlying storage medium.
     *
     * @param storagePath the storage reference
     */
    void deleteFile(String storagePath);

    /**
     * Optional direct access URL (e.g. Azure Blob URL). Returns null if not applicable.
     *
     * @param storagePath the storage reference
     * @return direct URL or null
     */
    default String getDirectUrl(String storagePath) {
        return null;
    }

    /**
     * Returns the name of the active storage provider (e.g. "local", "azure").
     *
     * @return provider name
     */
    String getProviderType();
}

