package com.rin.sagasia;

import com.rin.sagasia.config.DatabaseSchemaPatcher;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Older databases have follow-ups but no is_done column; Hibernate's ddl-auto can't add it. */
class DatabaseSchemaPatcherTests {

    @Test
    void addsIsDoneToAFollowUpsTableThatAlreadyHasRows() throws Exception {
        JdbcDataSource dataSource = new JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:patcher-" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1");
        try (Connection conn = dataSource.getConnection(); Statement stmt = conn.createStatement()) {
            stmt.execute("CREATE TABLE follow_ups (id UUID PRIMARY KEY, action VARCHAR(255))");
            stmt.execute("INSERT INTO follow_ups (id, action) VALUES (RANDOM_UUID(), 'Call back')");
        }

        new DatabaseSchemaPatcher().postProcessAfterInitialization(dataSource, "dataSource");

        try (Connection conn = dataSource.getConnection(); Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT is_done FROM follow_ups")) {
            assertThat(rs.next()).isTrue();
            assertThat(rs.getBoolean("is_done")).isFalse();
            assertThat(rs.wasNull()).isFalse();
        }
    }

    @Test
    void doesNothingHarmfulOnAFreshDatabase() throws Exception {
        JdbcDataSource dataSource = new JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:patcher-" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1");

        // No tables yet: every statement is skipped, nothing throws.
        new DatabaseSchemaPatcher().postProcessAfterInitialization(dataSource, "dataSource");
    }
}
