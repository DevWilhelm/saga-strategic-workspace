package com.rin.sagasia.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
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
                "ALTER TABLE IF EXISTS files ADD COLUMN IF NOT EXISTS contact_id UUID"
        };

        try (Connection conn = dataSource.getConnection(); Statement stmt = conn.createStatement()) {
            for (String sql : patchStatements) {
                try {
                    stmt.execute(sql);
                } catch (Exception e) {
                    log.debug("Schema patch statement ignored: {} - {}", sql, e.getMessage());
                }
            }
            log.info("Database schema patch applied successfully.");
        } catch (Exception e) {
            log.warn("Database schema patch skipped: {}", e.getMessage());
        }
    }
}
