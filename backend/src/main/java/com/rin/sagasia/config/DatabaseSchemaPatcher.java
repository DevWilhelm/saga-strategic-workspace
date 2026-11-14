package com.rin.sagasia.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

@Component
@Slf4j
public class DatabaseSchemaPatcher implements BeanPostProcessor {

    @Override
    public Object postProcessAfterInitialization(Object bean, String beanName) throws BeansException {
        if (bean instanceof DataSource dataSource) {
            patchSchema(dataSource);
        }
        return bean;
    }

    private void patchSchema(DataSource dataSource) {
        String[] patchStatements = new String[]{
                "ALTER TABLE IF EXISTS business_lines ADD COLUMN IF NOT EXISTS uses_fa_pipeline BOOLEAN DEFAULT false",
                "UPDATE business_lines SET uses_fa_pipeline = false WHERE uses_fa_pipeline IS NULL",
                "ALTER TABLE IF EXISTS opportunities ADD COLUMN IF NOT EXISTS pipeline VARCHAR(20) DEFAULT 'GENERAL'",
                "UPDATE opportunities SET pipeline = 'GENERAL' WHERE pipeline IS NULL",
                "ALTER TABLE IF EXISTS opportunities ADD COLUMN IF NOT EXISTS project_value NUMERIC(18, 2)",
                "ALTER TABLE IF EXISTS opportunities ADD COLUMN IF NOT EXISTS project_fee NUMERIC(18, 2)",
                "ALTER TABLE IF EXISTS opportunities ADD COLUMN IF NOT EXISTS commission_percent NUMERIC(5, 2)",
                "ALTER TABLE IF EXISTS files ADD COLUMN IF NOT EXISTS account_id UUID",
                "ALTER TABLE IF EXISTS files ADD COLUMN IF NOT EXISTS contact_id UUID",
                // follow_ups.is_done is NOT NULL. Hibernate's ddl-auto can't add a NOT NULL column to a
                // table that already has rows, so on older databases the column was never created and
                // every follow-up query failed. Add it with a default, then backfill any NULLs.
                "ALTER TABLE IF EXISTS follow_ups ADD COLUMN IF NOT EXISTS is_done BOOLEAN NOT NULL DEFAULT false",
                "UPDATE follow_ups SET is_done = false WHERE is_done IS NULL"
        };

        try (Connection conn = dataSource.getConnection(); Statement stmt = conn.createStatement()) {
            for (String sql : patchStatements) {
                try {
                    stmt.execute(sql);
                } catch (SQLException e) {
                    if (isMissingTable(e)) {
                        // Normal on a fresh database: the patcher runs before Hibernate creates the tables.
                        log.debug("Schema patch statement skipped (table not created yet): {}", sql);
                    } else {
                        log.warn("Schema patch statement failed: {} - {}", sql, e.getMessage());
                    }
                }
            }
            log.info("Database schema patch applied successfully.");
        } catch (Exception e) {
            log.warn("Database schema patch skipped: {}", e.getMessage());
        }
    }

    /** "Table does not exist": PostgreSQL 42P01, H2 42S02 / 42102. */
    private static boolean isMissingTable(SQLException e) {
        String state = e.getSQLState();
        return "42P01".equals(state) || "42S02".equals(state) || "42102".equals(state);
    }
}
