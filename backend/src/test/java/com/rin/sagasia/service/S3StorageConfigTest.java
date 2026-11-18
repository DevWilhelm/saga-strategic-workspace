package com.rin.sagasia.service;

import com.rin.sagasia.config.S3StorageConfig;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.s3.S3Client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class S3StorageConfigTest {

    @Test
    void s3Client_withoutSettings_namesWhatIsMissing() {
        S3StorageConfig config = new S3StorageConfig();
        config.setBucket("crm-files");

        assertThatThrownBy(config::s3Client)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("S3_ACCESS_KEY")
                .hasMessageContaining("S3_SECRET_KEY")
                .hasMessageNotContaining("S3_BUCKET");
    }

    @Test
    void s3Client_withSpacesSettings_buildsClient() {
        S3StorageConfig config = new S3StorageConfig();
        config.setEndpoint("https://sgp1.digitaloceanspaces.com");
        config.setBucket(" crm-files ");
        config.setAccessKey("example-access-key");
        config.setSecretKey("example-secret-key");

        try (S3Client client = config.s3Client()) {
            assertThat(client).isNotNull();
        }
        assertThat(config.bucketName()).isEqualTo("crm-files");
    }

    @Test
    void keyPrefix_isNormalizedToAFolder() {
        S3StorageConfig config = new S3StorageConfig();
        assertThat(config.normalizedKeyPrefix()).isEmpty();

        config.setKeyPrefix("/crm-files");
        assertThat(config.normalizedKeyPrefix()).isEqualTo("crm-files/");

        config.setKeyPrefix("uploads/crm/");
        assertThat(config.normalizedKeyPrefix()).isEqualTo("uploads/crm/");
    }
}
