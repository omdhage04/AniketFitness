-- AniketFitness schema for MySQL 8.0.16+ (CHECK constraints enforced).
-- Run in MySQL Workbench after selecting/creating the target database.
-- UUID columns are BINARY(16): bind UUID_TO_BIN(uuidString, 1) and read via BIN_TO_UUID(id, 1).
-- Generate UUIDs in the application. Authentication uses Email OTP and Google OAuth2 (no passwords).
-- Store timestamps in UTC; set the connection/session time_zone to '+00:00'.

SET NAMES utf8mb4;
SET time_zone = '+00:00';

CREATE TABLE app_user (
    id              BINARY(16) NOT NULL,
    email           VARCHAR(254) NULL,
    phone_e164      VARCHAR(16) NULL,
    age             INT NULL,
    role            ENUM('TRAINER','CLIENT','ADMIN') NOT NULL,
    status          ENUM('PENDING','ACTIVE','SUSPENDED','DELETED') NOT NULL DEFAULT 'PENDING',
    display_name    VARCHAR(120) NOT NULL,
    avatar_url      TEXT NULL,
    timezone        VARCHAR(64) NOT NULL DEFAULT 'Asia/Kolkata',
    last_login_at   DATETIME(6) NULL,
    created_at      DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    deleted_at      DATETIME(6) NULL,
    active_email    VARCHAR(254) GENERATED ALWAYS AS (IF(deleted_at IS NULL, LOWER(email), NULL)) STORED,
    active_phone    VARCHAR(16) GENERATED ALWAYS AS (IF(deleted_at IS NULL, phone_e164, NULL)) STORED,
    PRIMARY KEY (id),
    UNIQUE KEY uq_user_email_active (active_email),
    UNIQUE KEY uq_user_phone_active (active_phone),
    KEY ix_user_role_status (role, status, deleted_at, created_at),
    CONSTRAINT ck_user_email_or_phone CHECK (email IS NOT NULL OR phone_e164 IS NOT NULL),
    CONSTRAINT ck_user_email_format CHECK (email IS NULL OR LOCATE('@', email) > 1),
    CONSTRAINT ck_user_phone_format CHECK (phone_e164 IS NULL OR phone_e164 REGEXP '^\\+[1-9][0-9]{7,14}$'),
    CONSTRAINT ck_user_age CHECK (age IS NULL OR age BETWEEN 10 AND 120)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE trainer_client (
    trainer_id  BINARY(16) NOT NULL,
    client_id   BINARY(16) NOT NULL,
    status      ENUM('PENDING','ACTIVE','SUSPENDED','DELETED') NOT NULL DEFAULT 'ACTIVE',
    started_at  DATE NOT NULL DEFAULT (CURRENT_DATE),
    ended_at    DATE NULL,
    created_at  DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (trainer_id, client_id),
    KEY ix_trainer_client_client (client_id, status, trainer_id),
    CONSTRAINT fk_tc_trainer FOREIGN KEY (trainer_id) REFERENCES app_user(id) ON DELETE RESTRICT,
    CONSTRAINT fk_tc_client FOREIGN KEY (client_id) REFERENCES app_user(id) ON DELETE RESTRICT,
    CONSTRAINT ck_trainer_not_client CHECK (trainer_id <> client_id),
    CONSTRAINT ck_trainer_client_dates CHECK (ended_at IS NULL OR ended_at >= started_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE client_profile (
    user_id             BINARY(16) NOT NULL,
    date_of_birth       DATE NULL,
    sex                 VARCHAR(24) NULL,
    whatsapp_number     VARCHAR(20) NULL,
    house_no            VARCHAR(80) NULL,
    building_name       VARCHAR(120) NULL,
    street              VARCHAR(160) NULL,
    area                VARCHAR(120) NULL,
    city                VARCHAR(80) NULL,
    height_cm           DECIMAL(5,2) NULL,
    emergency_contact   VARCHAR(120) NULL,
    medical_notes       TEXT NULL,
    goals               TEXT NULL,
    created_at          DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at          DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (user_id),
    CONSTRAINT fk_profile_user FOREIGN KEY (user_id) REFERENCES app_user(id) ON DELETE CASCADE,
    CONSTRAINT ck_profile_height CHECK (height_cm IS NULL OR height_cm BETWEEN 30 AND 300)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE exercise (
    id              BINARY(16) NOT NULL,
    name            VARCHAR(120) NOT NULL,
    description     TEXT NULL,
    muscle_group    VARCHAR(60) NOT NULL,
    equipment       VARCHAR(80) NULL,
    video_url       TEXT NULL,
    image_url       TEXT NULL,
    is_active       BOOLEAN NOT NULL DEFAULT TRUE,
    created_by      BINARY(16) NULL,
    created_at      DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    normalized_name VARCHAR(120) GENERATED ALWAYS AS (LOWER(name)) STORED,
    PRIMARY KEY (id),
    UNIQUE KEY uq_exercise_name_group_ci (normalized_name, muscle_group),
    KEY ix_exercise_group_active (muscle_group, is_active, name),
    CONSTRAINT fk_exercise_creator FOREIGN KEY (created_by) REFERENCES app_user(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE workout_plan (
    id              BINARY(16) NOT NULL,
    trainer_id      BINARY(16) NOT NULL,
    client_id       BINARY(16) NULL,
    title           VARCHAR(160) NOT NULL,
    category        VARCHAR(80) NULL,
    notes           TEXT NULL,
    is_template     BOOLEAN NOT NULL DEFAULT FALSE,
    is_active       BOOLEAN NOT NULL DEFAULT TRUE,
    created_at      DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    KEY ix_plan_trainer_client (trainer_id, client_id, is_active, updated_at),
    KEY ix_plan_category (category, is_active),
    CONSTRAINT fk_plan_trainer FOREIGN KEY (trainer_id) REFERENCES app_user(id) ON DELETE RESTRICT,
    CONSTRAINT fk_plan_client FOREIGN KEY (client_id) REFERENCES app_user(id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE workout_plan_exercise (
    id              BINARY(16) NOT NULL,
    plan_id         BINARY(16) NOT NULL,
    exercise_id     BINARY(16) NOT NULL,
    sort_order      SMALLINT NOT NULL,
    target_sets     SMALLINT NOT NULL,
    target_reps     VARCHAR(30) NOT NULL DEFAULT '8-12',
    rest_seconds    SMALLINT NOT NULL DEFAULT 90,
    coach_notes     TEXT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_plan_exercise_order (plan_id, sort_order),
    KEY ix_plan_exercise_exercise (exercise_id),
    CONSTRAINT fk_pe_plan FOREIGN KEY (plan_id) REFERENCES workout_plan(id) ON DELETE CASCADE,
    CONSTRAINT fk_pe_exercise FOREIGN KEY (exercise_id) REFERENCES exercise(id) ON DELETE RESTRICT,
    CONSTRAINT ck_pe_order CHECK (sort_order > 0),
    CONSTRAINT ck_pe_sets CHECK (target_sets BETWEEN 1 AND 50),
    CONSTRAINT ck_pe_rest CHECK (rest_seconds BETWEEN 0 AND 3600)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE workout_schedule (
    id              BINARY(16) NOT NULL,
    trainer_id      BINARY(16) NOT NULL,
    client_id       BINARY(16) NOT NULL,
    plan_id         BINARY(16) NULL,
    scheduled_at    DATETIME(6) NOT NULL,
    duration_min    SMALLINT NULL,
    status          ENUM('SCHEDULED','CONFIRMED','UNAVAILABLE','PRESENT','ABSENT','CANCELLED') NOT NULL DEFAULT 'SCHEDULED',
    client_note     TEXT NULL,
    trainer_note    TEXT NULL,
    created_at      DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    KEY ix_schedule_client_time (client_id, scheduled_at, status, plan_id),
    KEY ix_schedule_trainer_time (trainer_id, scheduled_at, client_id, status),
    CONSTRAINT fk_schedule_trainer FOREIGN KEY (trainer_id) REFERENCES app_user(id) ON DELETE RESTRICT,
    CONSTRAINT fk_schedule_client FOREIGN KEY (client_id) REFERENCES app_user(id) ON DELETE RESTRICT,
    CONSTRAINT fk_schedule_plan FOREIGN KEY (plan_id) REFERENCES workout_plan(id) ON DELETE SET NULL,
    CONSTRAINT ck_schedule_duration CHECK (duration_min IS NULL OR duration_min BETWEEN 1 AND 600)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE workout_session (
    id              BINARY(16) NOT NULL,
    schedule_id     BINARY(16) NULL,
    client_id       BINARY(16) NOT NULL,
    plan_id         BINARY(16) NULL,
    started_at      DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    completed_at    DATETIME(6) NULL,
    notes           TEXT NULL,
    created_at      DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    KEY ix_session_client_time (client_id, started_at, completed_at, plan_id),
    CONSTRAINT fk_session_schedule FOREIGN KEY (schedule_id) REFERENCES workout_schedule(id) ON DELETE SET NULL,
    CONSTRAINT fk_session_client FOREIGN KEY (client_id) REFERENCES app_user(id) ON DELETE RESTRICT,
    CONSTRAINT fk_session_plan FOREIGN KEY (plan_id) REFERENCES workout_plan(id) ON DELETE SET NULL,
    CONSTRAINT ck_session_time CHECK (completed_at IS NULL OR completed_at >= started_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE exercise_set (
    id              BINARY(16) NOT NULL,
    session_id      BINARY(16) NOT NULL,
    exercise_id     BINARY(16) NOT NULL,
    set_number      SMALLINT NOT NULL,
    weight_kg       DECIMAL(7,2) NOT NULL,
    reps            SMALLINT NOT NULL,
    rpe             DECIMAL(3,1) NULL,
    recorded_at     DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uq_set_per_exercise (session_id, exercise_id, set_number),
    KEY ix_set_exercise_history (exercise_id, session_id, recorded_at),
    CONSTRAINT fk_set_session FOREIGN KEY (session_id) REFERENCES workout_session(id) ON DELETE CASCADE,
    CONSTRAINT fk_set_exercise FOREIGN KEY (exercise_id) REFERENCES exercise(id) ON DELETE RESTRICT,
    CONSTRAINT ck_set_number CHECK (set_number > 0),
    CONSTRAINT ck_set_weight CHECK (weight_kg >= 0),
    CONSTRAINT ck_set_reps CHECK (reps BETWEEN 0 AND 1000),
    CONSTRAINT ck_set_rpe CHECK (rpe IS NULL OR rpe BETWEEN 0 AND 10)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE body_measurement (
    id              BINARY(16) NOT NULL,
    client_id       BINARY(16) NOT NULL,
    measured_at     DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    weight_kg       DECIMAL(6,2) NULL,
    body_fat_pct    DECIMAL(5,2) NULL,
    waist_cm        DECIMAL(5,2) NULL,
    chest_cm        DECIMAL(5,2) NULL,
    hips_cm         DECIMAL(5,2) NULL,
    arms_cm         DECIMAL(5,2) NULL,
    thighs_cm       DECIMAL(5,2) NULL,
    notes           TEXT NULL,
    created_at      DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    KEY ix_measurement_client_time (client_id, measured_at),
    CONSTRAINT fk_measurement_client FOREIGN KEY (client_id) REFERENCES app_user(id) ON DELETE RESTRICT,
    CONSTRAINT ck_measurement_weight CHECK (weight_kg IS NULL OR weight_kg BETWEEN 1 AND 700),
    CONSTRAINT ck_measurement_fat CHECK (body_fat_pct IS NULL OR body_fat_pct BETWEEN 0 AND 100),
    CONSTRAINT ck_measurement_circumferences CHECK (
        (waist_cm IS NULL OR waist_cm > 0) AND (chest_cm IS NULL OR chest_cm > 0) AND
        (hips_cm IS NULL OR hips_cm > 0) AND (arms_cm IS NULL OR arms_cm > 0) AND
        (thighs_cm IS NULL OR thighs_cm > 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE attendance_record (
    id              BINARY(16) NOT NULL,
    schedule_id     BINARY(16) NOT NULL,
    client_id       BINARY(16) NOT NULL,
    status          ENUM('SCHEDULED','CONFIRMED','UNAVAILABLE','PRESENT','ABSENT','CANCELLED') NOT NULL,
    responded_at    DATETIME(6) NULL,
    marked_by       BINARY(16) NULL,
    note            TEXT NULL,
    created_at      DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uq_attendance_schedule_client (schedule_id, client_id),
    KEY ix_attendance_client (client_id, created_at, status),
    CONSTRAINT fk_attendance_schedule FOREIGN KEY (schedule_id) REFERENCES workout_schedule(id) ON DELETE CASCADE,
    CONSTRAINT fk_attendance_client FOREIGN KEY (client_id) REFERENCES app_user(id) ON DELETE RESTRICT,
    CONSTRAINT fk_attendance_marker FOREIGN KEY (marked_by) REFERENCES app_user(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE client_asset (
    id              BINARY(16) NOT NULL,
    client_id       BINARY(16) NOT NULL,
    uploaded_by     BINARY(16) NULL,
    asset_type      ENUM('HEALTH_REPORT','PROGRESS_PHOTO','VIDEO') NOT NULL,
    object_key      VARCHAR(1024) NOT NULL,
    original_name   VARCHAR(255) NULL,
    mime_type       VARCHAR(127) NOT NULL,
    byte_size       BIGINT NOT NULL,
    captured_at     DATE NULL,
    description     TEXT NULL,
    created_at      DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    KEY ix_asset_client_type_time (client_id, asset_type, created_at),
    CONSTRAINT fk_asset_client FOREIGN KEY (client_id) REFERENCES app_user(id) ON DELETE RESTRICT,
    CONSTRAINT fk_asset_uploader FOREIGN KEY (uploaded_by) REFERENCES app_user(id) ON DELETE SET NULL,
    CONSTRAINT ck_asset_size CHECK (byte_size > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE app_notification (
    id              BINARY(16) NOT NULL,
    user_id         BINARY(16) NOT NULL,
    kind            ENUM('WORKOUT','ATTENDANCE','VIDEO','REPORT','SYSTEM') NOT NULL,
    title           VARCHAR(160) NOT NULL,
    body            VARCHAR(1000) NOT NULL,
    target_url      VARCHAR(2048) NULL,
    read_at         DATETIME(6) NULL,
    created_at      DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    KEY ix_notification_inbox (user_id, created_at, read_at),
    KEY ix_notification_unread (user_id, read_at, created_at),
    CONSTRAINT fk_notification_user FOREIGN KEY (user_id) REFERENCES app_user(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS client_membership (
    id                  BINARY(16) NOT NULL,
    client_id           BINARY(16) NOT NULL,
    plan_name           VARCHAR(80) NOT NULL DEFAULT 'Monthly Membership',
    start_date          DATE NOT NULL,
    end_date            DATE NOT NULL,
    last_paid_at        DATE NULL,
    status              ENUM('ACTIVE','INACTIVE','EXPIRED') NOT NULL DEFAULT 'INACTIVE',
    delay_days          INT NOT NULL DEFAULT 0,
    delay_payment_until DATE NULL,
    delay_note          VARCHAR(255) NULL,
    delayed_at          DATE NULL,
    created_at          DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    KEY ix_membership_client (client_id, end_date, status),
    CONSTRAINT fk_membership_client FOREIGN KEY (client_id) REFERENCES app_user(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE OR REPLACE VIEW client_dashboard_summary AS
SELECT u.id AS client_id,
       (SELECT COUNT(*) FROM workout_session ws WHERE ws.client_id = u.id AND ws.completed_at IS NOT NULL) AS completed_workouts,
       (SELECT COUNT(*) FROM workout_schedule sch WHERE sch.client_id = u.id AND sch.scheduled_at >= DATE_FORMAT(UTC_TIMESTAMP(6), '%Y-%m-01')) AS sessions_this_month,
       (SELECT COUNT(*) FROM attendance_record ar WHERE ar.client_id = u.id AND ar.status = 'PRESENT') AS attendance_days,
       (SELECT bm.weight_kg FROM body_measurement bm WHERE bm.client_id = u.id ORDER BY bm.measured_at DESC LIMIT 1) AS latest_weight_kg,
       (SELECT bm.measured_at FROM body_measurement bm WHERE bm.client_id = u.id ORDER BY bm.measured_at DESC LIMIT 1) AS latest_measurement_at
FROM app_user u
WHERE u.role = 'CLIENT' AND u.deleted_at IS NULL;

-- Query guidance:
-- * Use keyset pagination and LIMIT; select only the columns needed by each screen.
-- * Fetch each page with one JOIN/projection to avoid ORM N+1 queries.
-- * Cache the mostly static exercise catalog; invalidate user-specific cached data on writes.
-- * Store uploads in private object storage and persist object_key; issue short-lived signed URLs.

-- ----------------------------------------------------------------------------
-- Deployment Cleanup & Schema Migration (idempotent for MySQL 8.0+)
-- Removes legacy password/OTP tables & columns and ensures `age` exists.
-- ----------------------------------------------------------------------------
DROP TABLE IF EXISTS password_reset_token;
DROP TABLE IF EXISTS otp_verifications;

SET @has_pwd_col := (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'app_user' AND COLUMN_NAME = 'password_hash'
);
SET @sql_drop_pwd := IF(@has_pwd_col > 0, 'ALTER TABLE app_user DROP COLUMN password_hash', 'SELECT 1');
PREPARE stmt_drop_pwd FROM @sql_drop_pwd;
EXECUTE stmt_drop_pwd;
DEALLOCATE PREPARE stmt_drop_pwd;

SET @has_age_col := (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'app_user' AND COLUMN_NAME = 'age'
);
SET @sql_add_age := IF(@has_age_col = 0, 'ALTER TABLE app_user ADD COLUMN age INT NULL', 'SELECT 1');
PREPARE stmt_add_age FROM @sql_add_age;
EXECUTE stmt_add_age;
DEALLOCATE PREPARE stmt_add_age;

-- Add workout_plan.category and client_membership delay payment columns (idempotent)
SET @has_plan_cat := (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'workout_plan' AND COLUMN_NAME = 'category'
);
SET @sql_add_plan_cat := IF(@has_plan_cat = 0, 'ALTER TABLE workout_plan ADD COLUMN category VARCHAR(80) NULL', 'SELECT 1');
PREPARE stmt_add_plan_cat FROM @sql_add_plan_cat;
EXECUTE stmt_add_plan_cat;
DEALLOCATE PREPARE stmt_add_plan_cat;

SET @has_delay_days := (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'client_membership' AND COLUMN_NAME = 'delay_days'
);
SET @sql_add_delay_days := IF(@has_delay_days = 0, 'ALTER TABLE client_membership ADD COLUMN delay_days INT NOT NULL DEFAULT 0', 'SELECT 1');
PREPARE stmt_add_delay_days FROM @sql_add_delay_days;
EXECUTE stmt_add_delay_days;
DEALLOCATE PREPARE stmt_add_delay_days;

SET @has_delay_until := (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'client_membership' AND COLUMN_NAME = 'delay_payment_until'
);
SET @sql_add_delay_until := IF(@has_delay_until = 0, 'ALTER TABLE client_membership ADD COLUMN delay_payment_until DATE NULL', 'SELECT 1');
PREPARE stmt_add_delay_until FROM @sql_add_delay_until;
EXECUTE stmt_add_delay_until;
DEALLOCATE PREPARE stmt_add_delay_until;

SET @has_delay_note := (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'client_membership' AND COLUMN_NAME = 'delay_note'
);
SET @sql_add_delay_note := IF(@has_delay_note = 0, 'ALTER TABLE client_membership ADD COLUMN delay_note VARCHAR(255) NULL', 'SELECT 1');
PREPARE stmt_add_delay_note FROM @sql_add_delay_note;
EXECUTE stmt_add_delay_note;
DEALLOCATE PREPARE stmt_add_delay_note;

SET @has_delayed_at := (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'client_membership' AND COLUMN_NAME = 'delayed_at'
);
SET @sql_add_delayed_at := IF(@has_delayed_at = 0, 'ALTER TABLE client_membership ADD COLUMN delayed_at DATE NULL', 'SELECT 1');
PREPARE stmt_add_delayed_at FROM @sql_add_delayed_at;
EXECUTE stmt_add_delayed_at;
DEALLOCATE PREPARE stmt_add_delayed_at;
