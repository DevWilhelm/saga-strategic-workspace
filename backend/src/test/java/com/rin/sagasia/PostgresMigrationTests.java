package com.rin.sagasia;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Starts the whole app against a real, empty PostgreSQL database: Flyway runs every migration,
 * then Hibernate's validate fails the start if the migrated schema doesn't match the entities.
 * Runs only when SAGASIA_TEST_PG_URL is set (the CI workflow provides a Postgres service).
 */
@SpringBootTest
@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named = "SAGASIA_TEST_PG_URL", matches = ".+")
class PostgresMigrationTests {

    @DynamicPropertySource
    static void postgres(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> System.getenv("SAGASIA_TEST_PG_URL"));
        registry.add("spring.datasource.username", () -> System.getenv("SAGASIA_TEST_PG_USER"));
        registry.add("spring.datasource.password", () -> System.getenv("SAGASIA_TEST_PG_PASSWORD"));
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
        registry.add("spring.flyway.enabled", () -> "true");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
    }

    @Autowired
    private Flyway flyway;

    @Test
    void migrationsBuildASchemaThatMatchesTheEntities() {
        // Reaching this point means the context started, so validate passed.
        assertThat(flyway.info().current()).isNotNull();
        // An empty database runs V1 itself rather than baselining.
        assertThat(flyway.info().applied()[0].getVersion().getVersion()).isEqualTo("1");
        assertThat(flyway.info().applied()[0].getType().name()).isEqualTo("SQL");
        assertThat(flyway.info().pending()).isEmpty();
    }
}
