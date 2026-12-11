package com.rin.sagasia;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.Arrays;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runs the Flyway migrations on H2 in PostgreSQL mode. The full check against real PostgreSQL,
 * including Hibernate's validate, is PostgresMigrationTests (run in CI).
 */
class MigrationTests {

    private static JdbcDataSource freshDatabase() {
        JdbcDataSource dataSource = new JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:migrations-" + UUID.randomUUID() + ";MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1");
        return dataSource;
    }

    private static Flyway flyway(JdbcDataSource dataSource) {
        // Same settings as application.properties.
        return Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .baselineOnMigrate(true)
                .baselineVersion("1")
                .load();
    }

    private static boolean hasColumn(Connection conn, String table, String column) throws Exception {
        try (ResultSet rs = conn.getMetaData().getColumns(null, null, table, column)) {
            return rs.next();
        }
    }

    @Test
    void aNewDatabaseGetsTheWholeSchema() throws Exception {
        JdbcDataSource dataSource = freshDatabase();
        flyway(dataSource).migrate();

        MigrationInfo[] applied = flyway(dataSource).info().applied();
        assertThat(Arrays.stream(applied).map(m -> m.getVersion().getVersion())).containsExactly("1", "2", "3", "4", "5", "6", "7");
        try (Connection conn = dataSource.getConnection()) {
            assertThat(hasColumn(conn, "contacts", "country")).isTrue();
            assertThat(hasColumn(conn, "contacts", "department")).isTrue();
            assertThat(hasColumn(conn, "contacts", "interview_date")).isTrue();
            assertThat(hasColumn(conn, "follow_ups", "is_done")).isTrue();
            assertThat(hasColumn(conn, "users", "employment_type")).isTrue();
            assertThat(hasColumn(conn, "leave_requests", "working_days")).isTrue();
            assertThat(hasColumn(conn, "public_holidays", "holiday_date")).isTrue();
            assertThat(hasColumn(conn, "leave_requests", "first_approver_id")).isTrue();
            assertThat(hasColumn(conn, "leave_approvers", "user_id")).isTrue();
            assertThat(hasColumn(conn, "users", "crm_access")).isTrue();
            assertThat(hasColumn(conn, "documents", "storage_path")).isTrue();
            assertThat(hasColumn(conn, "daily_update_items", "task_id")).isTrue();
            assertThat(hasColumn(conn, "work_call_members", "included")).isTrue();
        }
    }

    @Test
    void anOlderDatabaseIsBaselinedAndBroughtUpToDate() throws Exception {
        JdbcDataSource dataSource = freshDatabase();
        // A database made by ddl-auto=update before these columns existed, with data in it.
        try (Connection conn = dataSource.getConnection(); Statement stmt = conn.createStatement()) {
            stmt.execute("CREATE TABLE business_lines (id UUID PRIMARY KEY, name VARCHAR(100))");
            stmt.execute("CREATE TABLE opportunities (id UUID PRIMARY KEY, name VARCHAR(200))");
            stmt.execute("CREATE TABLE files (id UUID PRIMARY KEY, file_name VARCHAR(255))");
            stmt.execute("CREATE TABLE follow_ups (id UUID PRIMARY KEY, action VARCHAR(255))");
            stmt.execute("CREATE TABLE contacts (id UUID PRIMARY KEY, name VARCHAR(255))");
            stmt.execute("CREATE TABLE users (id UUID PRIMARY KEY, name VARCHAR(255))");
            stmt.execute("CREATE TABLE accounts (id UUID PRIMARY KEY, name VARCHAR(255))");
            stmt.execute("INSERT INTO follow_ups (id, action) VALUES (RANDOM_UUID(), 'Call back')");
            stmt.execute("INSERT INTO opportunities (id, name) VALUES (RANDOM_UUID(), 'Example deal')");
        }

        flyway(dataSource).migrate();

        MigrationInfo[] applied = flyway(dataSource).info().applied();
        // V1 is recorded as the baseline, not run; V2 adds what is missing, V3–V7 leave, access, documents and work plan.
        assertThat(Arrays.stream(applied).map(m -> m.getType().name())).containsExactly("BASELINE", "SQL", "SQL", "SQL", "SQL", "SQL", "SQL");
        try (Connection conn = dataSource.getConnection(); Statement stmt = conn.createStatement()) {
            assertThat(hasColumn(conn, "contacts", "country")).isTrue();
            assertThat(hasColumn(conn, "contacts", "interview_date")).isTrue();
            assertThat(hasColumn(conn, "files", "contact_id")).isTrue();
            try (ResultSet rs = stmt.executeQuery("SELECT is_done FROM follow_ups")) {
                assertThat(rs.next()).isTrue();
                assertThat(rs.getBoolean("is_done")).isFalse();
            }
            try (ResultSet rs = stmt.executeQuery("SELECT pipeline FROM opportunities")) {
                assertThat(rs.next()).isTrue();
                assertThat(rs.getString("pipeline")).isEqualTo("GENERAL");
            }
        }
    }

    @Test
    void runningAgainChangesNothing() {
        JdbcDataSource dataSource = freshDatabase();
        flyway(dataSource).migrate();
        assertThat(flyway(dataSource).migrate().migrationsExecuted).isZero();
    }
}
