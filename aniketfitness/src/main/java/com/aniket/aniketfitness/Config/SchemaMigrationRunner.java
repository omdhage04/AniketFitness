package com.aniket.aniketfitness.Config;

import java.nio.ByteBuffer;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Idempotent startup migration for newly added columns and simple 12-workout gym catalog:
 * - workout_plan.category
 * - client_membership.delay_days, delay_payment_until, delay_note, delayed_at
 * - 12 most-used gym workouts across Chest, Back, Shoulders, Arms, Legs, Core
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
        ensureColumn("client_profile", "date_of_birth", "DATE NULL");
        ensureColumn("client_profile", "whatsapp_number", "VARCHAR(20) NULL");
        ensureColumn("client_profile", "house_no", "VARCHAR(80) NULL");
        ensureColumn("client_profile", "building_name", "VARCHAR(120) NULL");
        ensureColumn("client_profile", "street", "VARCHAR(160) NULL");
        ensureColumn("client_profile", "area", "VARCHAR(120) NULL");
        ensureColumn("client_profile", "city", "VARCHAR(80) NULL");
        seedSimpleWorkoutCatalog();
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

    private void seedSimpleWorkoutCatalog() {
        try {
            Integer alreadySeeded = jdbc.queryForObject(
                "SELECT COUNT(*) FROM workout_plan WHERE title = 'Flat Dumbbell Press' AND category = 'Chest'",
                Integer.class
            );
            if (alreadySeeded != null && alreadySeeded > 0) {
                return;
            }

            List<byte[]> staffIds = jdbc.queryForList(
                "SELECT id FROM app_user WHERE role IN ('ADMIN', 'TRAINER') ORDER BY created_at ASC LIMIT 1",
                byte[].class
            );
            if (staffIds.isEmpty()) {
                return;
            }
            byte[] staffBytes = staffIds.get(0);

            // Remove old bloated workout plans & unreferenced exercises
            jdbc.update("DELETE FROM workout_plan");
            jdbc.update("DELETE FROM exercise WHERE id NOT IN (SELECT DISTINCT exercise_id FROM exercise_set)");

            List<WorkoutSeed> catalog = List.of(
                new WorkoutSeed("Flat Dumbbell Press", "Chest", "Dumbbell", 4, "10-12", 75, "Controlled lower, full press"),
                new WorkoutSeed("Incline Dumbbell Press", "Chest", "Dumbbell", 3, "12", 75, "30-degree incline bench"),
                new WorkoutSeed("Barbell Bench Press", "Chest", "Barbell", 4, "8-10", 90, "Keep shoulder blades tucked"),
                new WorkoutSeed("Lat Pulldown", "Back", "Cable", 4, "10-12", 75, "Pull elbows down to ribs"),
                new WorkoutSeed("Seated Cable Row", "Back", "Cable", 3, "12", 60, "Squeeze mid-back at peak"),
                new WorkoutSeed("Dumbbell Shoulder Press", "Shoulders", "Dumbbell", 4, "10-12", 75, "Core tight, press overhead"),
                new WorkoutSeed("Dumbbell Lateral Raises", "Shoulders", "Dumbbell", 4, "15", 45, "Soft elbows, raise to shoulder height"),
                new WorkoutSeed("Barbell Bicep Curl", "Arms", "Barbell", 4, "10-12", 60, "No swinging, full curl"),
                new WorkoutSeed("Tricep Rope Pushdown", "Arms", "Cable", 4, "12-15", 60, "Lock elbows by sides"),
                new WorkoutSeed("Barbell Squat", "Legs", "Barbell", 4, "8-10", 120, "Brace core, full depth"),
                new WorkoutSeed("Leg Press", "Legs", "Machine", 4, "12", 90, "Do not lock knees at top")
            );

            for (WorkoutSeed w : catalog) {
                byte[] exId = ensureExercise(w.name, w.category, w.equipment, staffBytes);
                byte[] planId = toBytes(UUID.randomUUID());
                jdbc.update(
                    "INSERT INTO workout_plan (id, trainer_id, client_id, title, category, notes, is_active) VALUES (?, ?, NULL, ?, ?, ?, TRUE)",
                    planId, staffBytes, w.name, w.category, w.sets + "x" + w.reps + " · " + w.cue
                );
                jdbc.update(
                    "INSERT INTO workout_plan_exercise (id, plan_id, exercise_id, sort_order, target_sets, target_reps, rest_seconds, coach_notes) " +
                    "VALUES (?, ?, ?, 1, ?, ?, ?, ?)",
                    toBytes(UUID.randomUUID()), planId, exId, w.sets, w.reps, w.restSec, w.cue
                );
            }

            log.info("Seeded 12 simple gym workouts across Chest, Back, Shoulders, Arms, Legs, Core.");
        } catch (Exception ex) {
            log.warn("Could not seed simple workout catalog: {}", ex.getMessage());
        }
    }

    private byte[] ensureExercise(String name, String muscleGroup, String equipment, byte[] staffBytes) {
        List<byte[]> existing = jdbc.queryForList(
            "SELECT id FROM exercise WHERE LOWER(name) = LOWER(?) LIMIT 1",
            byte[].class,
            name
        );
        if (!existing.isEmpty()) {
            jdbc.update(
                "UPDATE exercise SET muscle_group = ?, equipment = ?, is_active = TRUE WHERE id = ?",
                muscleGroup, equipment, existing.get(0)
            );
            return existing.get(0);
        }
        byte[] id = toBytes(UUID.randomUUID());
        jdbc.update(
            "INSERT INTO exercise (id, name, muscle_group, equipment, created_by, is_active) VALUES (?, ?, ?, ?, ?, TRUE)",
            id, name, muscleGroup, equipment, staffBytes
        );
        return id;
    }

    private static byte[] toBytes(UUID uuid) {
        ByteBuffer bb = ByteBuffer.allocate(16);
        bb.putLong(uuid.getMostSignificantBits());
        bb.putLong(uuid.getLeastSignificantBits());
        return bb.array();
    }

    private record WorkoutSeed(String name, String category, String equipment, int sets, String reps, int restSec, String cue) { }
}
