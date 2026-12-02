-- =============================================================================
-- AniketFitness — Complete MySQL 8.x Database Schema, Indexes, Triggers & Seed
-- Based on README.md Section 5 (Database Design)
-- =============================================================================

CREATE DATABASE IF NOT EXISTS aniketfitness
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE aniketfitness;

SET NAMES utf8mb4;
SET time_zone = '+05:30';

-- =============================================================================
-- 1. AUTHENTICATION & USER TABLES
-- =============================================================================

CREATE TABLE IF NOT EXISTS users (
  id             BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  full_name      VARCHAR(150)    NOT NULL,
  email          VARCHAR(150)    NOT NULL,
  phone          VARCHAR(20)     NULL,
  -- Store BCrypt ($2a$12$..., 60 chars) from Spring Security BCryptPasswordEncoder
  password_hash  VARCHAR(255)    NOT NULL,
  role           ENUM('TRAINER', 'CLIENT', 'ADMIN') NOT NULL DEFAULT 'CLIENT',
  status         ENUM('ACTIVE', 'INACTIVE', 'SUSPENDED') NOT NULL DEFAULT 'ACTIVE',
  created_at     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uq_users_email (email),
  UNIQUE KEY uq_users_phone (phone),
  KEY idx_users_role_status (role, status),
  CONSTRAINT chk_users_password_hashed CHECK (CHAR_LENGTH(password_hash) >= 60)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS client_profiles (
  id                 BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  user_id            BIGINT UNSIGNED NOT NULL,
  member_code        VARCHAR(30)     NULL,
  date_of_birth      DATE            NULL,
  gender             ENUM('MALE', 'FEMALE', 'OTHER') NULL,
  joining_date       DATE            NOT NULL DEFAULT (CURRENT_DATE),
  profile_photo_url  VARCHAR(500)    NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_client_profiles_user (user_id),
  UNIQUE KEY uq_client_profiles_member_code (member_code),
  CONSTRAINT fk_client_profiles_user
    FOREIGN KEY (user_id) REFERENCES users (id)
    ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS coach_profiles (
  id               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  user_id          BIGINT UNSIGNED NULL,
  coach_name       VARCHAR(150)    NOT NULL,
  profession       VARCHAR(150)    NOT NULL,
  experience       VARCHAR(100)    NULL,
  introduction     TEXT            NULL,
  fitness_mindset  LONGTEXT        NULL,
  whatsapp         VARCHAR(30)     NULL,
  instagram        VARCHAR(255)    NULL,
  email            VARCHAR(150)    NULL,
  website          VARCHAR(255)    NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_coach_profiles_user (user_id),
  CONSTRAINT fk_coach_profiles_user
    FOREIGN KEY (user_id) REFERENCES users (id)
    ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =============================================================================
-- 2. PROGRESS TABLES
-- =============================================================================

CREATE TABLE IF NOT EXISTS body_progress (
  id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  client_id     BIGINT UNSIGNED NOT NULL,
  -- First day of the month (e.g. '2026-11-01') for monthly uniqueness
  record_month  DATE            NOT NULL,
  body_weight   DECIMAL(5,2)    NULL,
  arm           DECIMAL(5,2)    NULL,
  chest         DECIMAL(5,2)    NULL,
  waist         DECIMAL(5,2)    NULL,
  hips          DECIMAL(5,2)    NULL,
  thighs        DECIMAL(5,2)    NULL,
  created_at    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uq_body_progress_client_month (client_id, record_month),
  CONSTRAINT fk_body_progress_client
    FOREIGN KEY (client_id) REFERENCES users (id)
    ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS progress_photos (
  id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  client_id     BIGINT UNSIGNED NOT NULL,
  record_month  DATE            NOT NULL,
  photo_type    ENUM('FRONT', 'SIDE', 'BACK') NOT NULL,
  image_url     VARCHAR(500)    NOT NULL,
  created_at    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_progress_photos_client_month (client_id, record_month),
  CONSTRAINT fk_progress_photos_client
    FOREIGN KEY (client_id) REFERENCES users (id)
    ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS health_reports (
  id           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  client_id    BIGINT UNSIGNED NOT NULL,
  report_name  VARCHAR(200)    NOT NULL,
  file_url     VARCHAR(500)    NOT NULL,
  file_type    VARCHAR(50)     NOT NULL,
  uploaded_at  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_health_reports_client (client_id, uploaded_at),
  CONSTRAINT fk_health_reports_client
    FOREIGN KEY (client_id) REFERENCES users (id)
    ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =============================================================================
-- 3. EXERCISE TABLES
-- =============================================================================

CREATE TABLE IF NOT EXISTS muscle_groups (
  id         BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  name       VARCHAR(100)    NOT NULL,
  image_url  VARCHAR(500)    NULL,
  status     ENUM('ACTIVE', 'INACTIVE') NOT NULL DEFAULT 'ACTIVE',
  PRIMARY KEY (id),
  UNIQUE KEY uq_muscle_groups_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS exercises (
  id                   BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  muscle_group_id      BIGINT UNSIGNED NOT NULL,
  exercise_name        VARCHAR(150)    NOT NULL,
  description          TEXT            NULL,
  demonstration_image  VARCHAR(500)    NULL,
  demonstration_video  VARCHAR(500)    NULL,
  status               ENUM('ACTIVE', 'INACTIVE') NOT NULL DEFAULT 'ACTIVE',
  PRIMARY KEY (id),
  KEY idx_exercises_muscle_group (muscle_group_id, status),
  CONSTRAINT fk_exercises_muscle_group
    FOREIGN KEY (muscle_group_id) REFERENCES muscle_groups (id)
    ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS exercise_media (
  id           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  exercise_id  BIGINT UNSIGNED NOT NULL,
  media_type   ENUM('IMAGE', 'VIDEO', 'GIF') NOT NULL,
  media_url    VARCHAR(500)    NOT NULL,
  description  VARCHAR(255)    NULL,
  PRIMARY KEY (id),
  KEY idx_exercise_media_exercise (exercise_id),
  CONSTRAINT fk_exercise_media_exercise
    FOREIGN KEY (exercise_id) REFERENCES exercises (id)
    ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =============================================================================
-- 4. WORKOUT TABLES
-- =============================================================================

CREATE TABLE IF NOT EXISTS workout_templates (
  id             BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  trainer_id     BIGINT UNSIGNED NOT NULL,
  template_name  VARCHAR(150)    NOT NULL,
  description    TEXT            NULL,
  created_at     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_workout_templates_trainer (trainer_id),
  CONSTRAINT fk_workout_templates_trainer
    FOREIGN KEY (trainer_id) REFERENCES users (id)
    ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS workout_template_exercises (
  id                 BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  template_id        BIGINT UNSIGNED NOT NULL,
  exercise_id        BIGINT UNSIGNED NOT NULL,
  sequence_number    INT UNSIGNED    NOT NULL,
  prescribed_sets    INT UNSIGNED    NOT NULL DEFAULT 3,
  prescribed_reps    VARCHAR(30)     NOT NULL DEFAULT '10',
  prescribed_weight  DECIMAL(6,2)    NULL,
  rest_seconds       INT UNSIGNED    NOT NULL DEFAULT 90,
  duration_minutes   INT UNSIGNED    NULL,
  trainer_notes      TEXT            NULL,
  PRIMARY KEY (id),
  KEY idx_wte_template_seq (template_id, sequence_number),
  CONSTRAINT fk_wte_template
    FOREIGN KEY (template_id) REFERENCES workout_templates (id)
    ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_wte_exercise
    FOREIGN KEY (exercise_id) REFERENCES exercises (id)
    ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS workout_assignments (
  id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  template_id   BIGINT UNSIGNED NULL,
  client_id     BIGINT UNSIGNED NOT NULL,
  assigned_by   BIGINT UNSIGNED NOT NULL,
  workout_date  DATE            NOT NULL,
  workout_time  TIME            NULL,
  status        ENUM('SCHEDULED', 'UNLOCKED', 'IN_PROGRESS', 'COMPLETED', 'MISSED') NOT NULL DEFAULT 'SCHEDULED',
  created_at    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_wa_client_date (client_id, workout_date),
  KEY idx_wa_assigned_by (assigned_by),
  CONSTRAINT fk_wa_template
    FOREIGN KEY (template_id) REFERENCES workout_templates (id)
    ON DELETE SET NULL ON UPDATE CASCADE,
  CONSTRAINT fk_wa_client
    FOREIGN KEY (client_id) REFERENCES users (id)
    ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_wa_assigned_by
    FOREIGN KEY (assigned_by) REFERENCES users (id)
    ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS workout_assignment_exercises (
  id                     BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  workout_assignment_id  BIGINT UNSIGNED NOT NULL,
  exercise_id            BIGINT UNSIGNED NOT NULL,
  sequence_number        INT UNSIGNED    NOT NULL,
  prescribed_sets        INT UNSIGNED    NOT NULL DEFAULT 3,
  prescribed_reps        VARCHAR(30)     NOT NULL DEFAULT '10',
  prescribed_weight      DECIMAL(6,2)    NULL,
  rest_seconds           INT UNSIGNED    NOT NULL DEFAULT 90,
  duration_minutes       INT UNSIGNED    NULL,
  trainer_notes          TEXT            NULL,
  PRIMARY KEY (id),
  KEY idx_wae_assignment_seq (workout_assignment_id, sequence_number),
  CONSTRAINT fk_wae_assignment
    FOREIGN KEY (workout_assignment_id) REFERENCES workout_assignments (id)
    ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_wae_exercise
    FOREIGN KEY (exercise_id) REFERENCES exercises (id)
    ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =============================================================================
-- 5. WORKOUT PERFORMANCE TABLES (IMMUTABLE SETS)
-- =============================================================================

CREATE TABLE IF NOT EXISTS workout_sessions (
  id                     BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  workout_assignment_id  BIGINT UNSIGNED NOT NULL,
  client_id              BIGINT UNSIGNED NOT NULL,
  started_at             DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
  completed_at           DATETIME        NULL,
  status                 ENUM('IN_PROGRESS', 'COMPLETED', 'ABANDONED') NOT NULL DEFAULT 'IN_PROGRESS',
  total_volume           DECIMAL(10,2)   NOT NULL DEFAULT 0.00,
  PRIMARY KEY (id),
  UNIQUE KEY uq_ws_assignment (workout_assignment_id),
  KEY idx_ws_client_started (client_id, started_at),
  CONSTRAINT fk_ws_assignment
    FOREIGN KEY (workout_assignment_id) REFERENCES workout_assignments (id)
    ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_ws_client
    FOREIGN KEY (client_id) REFERENCES users (id)
    ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS workout_exercise_sessions (
  id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  workout_session_id  BIGINT UNSIGNED NOT NULL,
  exercise_id         BIGINT UNSIGNED NOT NULL,
  sequence_number     INT UNSIGNED    NOT NULL,
  total_volume        DECIMAL(10,2)   NOT NULL DEFAULT 0.00,
  PRIMARY KEY (id),
  KEY idx_wes_session_seq (workout_session_id, sequence_number),
  CONSTRAINT fk_wes_session
    FOREIGN KEY (workout_session_id) REFERENCES workout_sessions (id)
    ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_wes_exercise
    FOREIGN KEY (exercise_id) REFERENCES exercises (id)
    ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS workout_sets (
  id                           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  workout_exercise_session_id  BIGINT UNSIGNED NOT NULL,
  set_number                   INT UNSIGNED    NOT NULL,
  weight_kg                    DECIMAL(6,2)    NOT NULL,
  repetitions                  INT UNSIGNED    NOT NULL,
  volume                       DECIMAL(10,2)   GENERATED ALWAYS AS (weight_kg * repetitions) STORED,
  submitted_at                 DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uq_workout_sets_session_setnum (workout_exercise_session_id, set_number),
  CONSTRAINT chk_workout_sets_positive CHECK (weight_kg >= 0 AND repetitions > 0),
  CONSTRAINT fk_workout_sets_wes
    FOREIGN KEY (workout_exercise_session_id) REFERENCES workout_exercise_sessions (id)
    ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Enforce set immutability at the database level (README Section 5.5)
DROP TRIGGER IF EXISTS trg_workout_sets_no_update;
DROP TRIGGER IF EXISTS trg_workout_sets_no_delete;
DELIMITER $$
CREATE TRIGGER trg_workout_sets_no_update
BEFORE UPDATE ON workout_sets
FOR EACH ROW
BEGIN
  SIGNAL SQLSTATE '45000'
    SET MESSAGE_TEXT = 'Saved workout sets are immutable and cannot be modified.';
END$$

CREATE TRIGGER trg_workout_sets_no_delete
BEFORE DELETE ON workout_sets
FOR EACH ROW
BEGIN
  SIGNAL SQLSTATE '45000'
    SET MESSAGE_TEXT = 'Saved workout sets are immutable and cannot be deleted.';
END$$
DELIMITER ;

-- =============================================================================
-- 6. ATTENDANCE & NOTIFICATIONS
-- =============================================================================

CREATE TABLE IF NOT EXISTS attendance_confirmations (
  id                     BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  workout_assignment_id  BIGINT UNSIGNED NOT NULL,
  client_id              BIGINT UNSIGNED NOT NULL,
  response_status        ENUM('PENDING', 'CONFIRMED', 'DECLINED') NOT NULL DEFAULT 'PENDING',
  response_time          DATETIME        NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_attendance_assignment_client (workout_assignment_id, client_id),
  CONSTRAINT fk_att_assignment
    FOREIGN KEY (workout_assignment_id) REFERENCES workout_assignments (id)
    ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_att_client
    FOREIGN KEY (client_id) REFERENCES users (id)
    ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS notification_logs (
  id                 BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  user_id            BIGINT UNSIGNED NOT NULL,
  notification_type  VARCHAR(50)     NOT NULL,
  title              VARCHAR(200)    NOT NULL,
  message            TEXT            NOT NULL,
  scheduled_at       DATETIME        NULL,
  sent_at            DATETIME        NULL,
  delivery_status    ENUM('PENDING', 'SENT', 'FAILED', 'READ') NOT NULL DEFAULT 'PENDING',
  read_at            DATETIME        NULL,
  PRIMARY KEY (id),
  KEY idx_notif_user_status (user_id, delivery_status, scheduled_at),
  CONSTRAINT fk_notif_user
    FOREIGN KEY (user_id) REFERENCES users (id)
    ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =============================================================================
-- 7. VIDEO SHARING TABLES (24-HOUR SERVER-VERIFIED ACCESS)
-- =============================================================================

CREATE TABLE IF NOT EXISTS exercise_videos (
  id               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  trainer_id       BIGINT UNSIGNED NOT NULL,
  exercise_id      BIGINT UNSIGNED NOT NULL,
  video_name       VARCHAR(200)    NOT NULL,
  storage_type     ENUM('YOUTUBE', 'CLOUDFLARE_STREAM', 'BUNNY_STREAM', 'S3_SIGNED', 'LOCAL') NOT NULL DEFAULT 'YOUTUBE',
  video_reference  VARCHAR(500)    NOT NULL,
  created_at       DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_ev_trainer_exercise (trainer_id, exercise_id),
  CONSTRAINT fk_ev_trainer
    FOREIGN KEY (trainer_id) REFERENCES users (id)
    ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_ev_exercise
    FOREIGN KEY (exercise_id) REFERENCES exercises (id)
    ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS video_shares (
  id             BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  video_id       BIGINT UNSIGNED NOT NULL,
  client_id      BIGINT UNSIGNED NOT NULL,
  scheduled_at   DATETIME        NOT NULL,
  activated_at   DATETIME        NULL,
  expires_at     DATETIME        NOT NULL,
  access_status  ENUM('SCHEDULED', 'ACTIVE', 'EXPIRED', 'REVOKED') NOT NULL DEFAULT 'SCHEDULED',
  PRIMARY KEY (id),
  KEY idx_vs_client_expiry (client_id, expires_at, access_status),
  CONSTRAINT fk_vs_video
    FOREIGN KEY (video_id) REFERENCES exercise_videos (id)
    ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_vs_client
    FOREIGN KEY (client_id) REFERENCES users (id)
    ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =============================================================================
-- 8. INITIAL SEED DATA (HASHED PASSWORDS + SAMPLE COACH & VIDEO)
-- Note: For Spring Security BCryptPasswordEncoder, replace SHA2(...) below with
--       BCrypt ($2a$12$...) hashes generated by your Spring Boot DataInitializer.
-- =============================================================================

INSERT IGNORE INTO users (id, full_name, email, phone, password_hash, role, status) VALUES
  (1, 'Coach Aniket', 'aniket@aniketfitness.com', '+919876500001', SHA2('Trainer@123', 256), 'TRAINER', 'ACTIVE'),
  (2, 'Rohan Patil',  'rohan@aniketfitness.com',  '+919876543210', SHA2('Client@123',  256), 'CLIENT',  'ACTIVE');

INSERT IGNORE INTO client_profiles (user_id, member_code, gender, joining_date) VALUES
  (2, 'ANF1024', 'MALE', '2026-07-01');

INSERT IGNORE INTO coach_profiles (user_id, coach_name, profession, experience, introduction, instagram, email) VALUES
  (1, 'Coach Aniket', 'Certified Personal Trainer & Strength Coach', '5+ Years',
   'Structured strength training, progressive overload tracking, and sustainable fitness.',
   '@fit_aniket0909', 'aniket@aniketfitness.com');

INSERT IGNORE INTO muscle_groups (id, name, status) VALUES
  (1, 'Chest', 'ACTIVE'),
  (2, 'Legs', 'ACTIVE'),
  (3, 'Back', 'ACTIVE'),
  (4, 'Shoulders', 'ACTIVE'),
  (5, 'Arms', 'ACTIVE');

INSERT IGNORE INTO exercises (id, muscle_group_id, exercise_name, description, status) VALUES
  (1, 1, 'Barbell Bench Press', 'Flat bench barbell press for chest strength and hypertrophy.', 'ACTIVE'),
  (2, 2, 'Barbell Back Squat',  'Compound lower-body strength movement.', 'ACTIVE');

INSERT IGNORE INTO exercise_videos (id, trainer_id, exercise_id, video_name, storage_type, video_reference) VALUES
  (1, 1, 1, 'Coach Form Breakdown — Short Demo', 'YOUTUBE', 'dElWPCCx9g0');
