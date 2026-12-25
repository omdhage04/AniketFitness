package com.aniket.aniketfitness.Config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Idempotent startup migration for newly added columns on existing MySQL databases:
 * - workout_plan.category
 * - client_membership.delay_days, delay_payment_until, delay_note, delayed_at
 */
@Component
public class SchemaMigrationRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SchemaMigrationRunner.class);
    private final JdbcTemplate jdbc;

    public SchemaMigrationRunner(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void run(ApplicationArguments args) {
        ensureColumn("workout_plan", "category", "VARCHAR(80) NULL");
        ensureColumn("client_membership", "delay_days", "INT NOT NULL DEFAULT 0");
        ensureColumn("client_membership", "delay_payment_until", "DATE NULL");
        ensureColumn("client_membership", "delay_note", "VARCHAR(255) NULL");
        ensureColumn("client_membership", "delayed_at", "DATE NULL");
    }

    private void ensureColumn(String table, String column, String definition) {
        try {
            Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS " +
                "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND COLUMN_NAME = ?",
                Integer.class,
                table,
                column
            );
            if (count == null || count == 0) {
                jdbc.execute("ALTER TABLE " + table + " ADD COLUMN " + column + " " + definition);
                log.info("Added missing column {}.{}", table, column);
            }
        } catch (Exception ex) {
            log.warn("Could not ensure column {}.{}: {}", table, column, ex.getMessage());
        }
    }
}
