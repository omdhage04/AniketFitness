-- ============================================================================
-- AniketFitness — MySQL 8.0 Database Schema
-- Covers Auth/OTP, Memberships & Payments, Workouts & Set Logs,
-- Body Progress & Reports, Attendance, 24h Shared Videos & Notifications
-- ============================================================================

CREATE DATABASE IF NOT EXISTS aniket
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE aniket;

-- ----------------------------------------------------------------------------
-- 1. Users (Email OTP + Google OAuth2, Role-based Routing)
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS users (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  member_code VARCHAR(20) UNIQUE,
  full_name VARCHAR(100) NOT NULL,
  phone VARCHAR(20) NOT NULL UNIQUE,
  email VARCHAR(120) NOT NULL UNIQUE,
  age INT NULL,
  role ENUM('CLIENT', 'TRAINER', 'ADMIN') NOT NULL DEFAULT 'CLIENT',
  is_active BOOLEAN NOT NULL DEFAULT TRUE,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;

-- ----------------------------------------------------------------------------
-- 2. Memberships & UPI Payments (₹499 Monthly / Renewals)
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS memberships (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  plan_name VARCHAR(80) NOT NULL DEFAULT 'Monthly Membership',
  amount_inr DECIMAL(10,2) NOT NULL DEFAULT 499.00,
  start_date DATE NOT NULL,
  end_date DATE NOT NULL,
  last_paid_at DATE,
  status ENUM('ACTIVE', 'EXPIRING', 'EXPIRED') NOT NULL DEFAULT 'ACTIVE',
  INDEX idx_membership_user (user_id),
  CONSTRAINT fk_membership_user
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS membership_payments (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  membership_id BIGINT NOT NULL,
  amount_inr DECIMAL(10,2) NOT NULL,
  upi_id VARCHAR(100) DEFAULT '7410173005@kotakbank',
  utr_reference VARCHAR(100),
  status ENUM('PENDING', 'PAID', 'FAILED') NOT NULL DEFAULT 'PAID',
  paid_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_payment_user
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  CONSTRAINT fk_payment_membership
    FOREIGN KEY (membership_id) REFERENCES memberships(id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- ----------------------------------------------------------------------------
-- 3. Exercise Library, Workout Plans & Schedules
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS exercises (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(120) NOT NULL,
  muscle_group VARCHAR(50) NOT NULL,
  equipment_type VARCHAR(50),
  is_active BOOLEAN NOT NULL DEFAULT TRUE,
  INDEX idx_exercise_muscle (muscle_group)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS workout_plans (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  trainer_id BIGINT NOT NULL,
  plan_name VARCHAR(120) NOT NULL,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_plan_trainer
    FOREIGN KEY (trainer_id) REFERENCES users(id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS workout_plan_days (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  plan_id BIGINT NOT NULL,
  day_of_week ENUM('MON','TUE','WED','THU','FRI','SAT','SUN') NOT NULL,
  split_title VARCHAR(100) NOT NULL,
  is_rest_day BOOLEAN NOT NULL DEFAULT FALSE,
  CONSTRAINT fk_plan_day_plan
    FOREIGN KEY (plan_id) REFERENCES workout_plans(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS workout_plan_exercises (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  plan_day_id BIGINT NOT NULL,
  exercise_id BIGINT NOT NULL,
  sort_order INT NOT NULL DEFAULT 1,
  target_sets INT NOT NULL,
  target_reps INT NOT NULL,
  target_weight_kg DECIMAL(6,2),
  rest_seconds INT NOT NULL DEFAULT 90,
  coach_tip VARCHAR(255),
  CONSTRAINT fk_plan_ex_day
    FOREIGN KEY (plan_day_id) REFERENCES workout_plan_days(id) ON DELETE CASCADE,
  CONSTRAINT fk_plan_ex_exercise
    FOREIGN KEY (exercise_id) REFERENCES exercises(id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS client_workout_assignments (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  client_id BIGINT NOT NULL,
  plan_id BIGINT NOT NULL,
  assigned_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  is_active BOOLEAN NOT NULL DEFAULT TRUE,
  CONSTRAINT fk_assign_client
    FOREIGN KEY (client_id) REFERENCES users(id) ON DELETE CASCADE,
  CONSTRAINT fk_assign_plan
    FOREIGN KEY (plan_id) REFERENCES workout_plans(id)
) ENGINE=InnoDB;

-- ----------------------------------------------------------------------------
-- 4. Workout Sessions & Immutable Set Logs
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS workout_sessions (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  client_id BIGINT NOT NULL,
  plan_day_id BIGINT,
  session_date DATE NOT NULL,
  duration_minutes INT DEFAULT 0,
  calories_burned INT DEFAULT 0,
  status ENUM('IN_PROGRESS', 'COMPLETED') NOT NULL DEFAULT 'IN_PROGRESS',
  INDEX idx_session_client_date (client_id, session_date),
  CONSTRAINT fk_session_client
    FOREIGN KEY (client_id) REFERENCES users(id) ON DELETE CASCADE,
  CONSTRAINT fk_session_plan_day
    FOREIGN KEY (plan_day_id) REFERENCES workout_plan_days(id) ON DELETE SET NULL
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS exercise_set_logs (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  session_id BIGINT NOT NULL,
  exercise_id BIGINT NOT NULL,
  set_number INT NOT NULL,
  weight_kg DECIMAL(6,2) NOT NULL,
  reps INT NOT NULL,
  volume_kg DECIMAL(10,2) GENERATED ALWAYS AS (weight_kg * reps) STORED,
  logged_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_set_session
    FOREIGN KEY (session_id) REFERENCES workout_sessions(id) ON DELETE CASCADE,
  CONSTRAINT fk_set_exercise
    FOREIGN KEY (exercise_id) REFERENCES exercises(id)
) ENGINE=InnoDB;

-- ----------------------------------------------------------------------------
-- 5. Body Measurements, Progress Photos & Health Reports
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS body_measurements (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  client_id BIGINT NOT NULL,
  recorded_date DATE NOT NULL,
  weight_kg DECIMAL(5,2),
  body_fat_pct DECIMAL(4,1),
  muscle_mass_kg DECIMAL(5,2),
  bmi DECIMAL(4,1),
  waist_cm DECIMAL(5,1),
  chest_cm DECIMAL(5,1),
  arms_cm DECIMAL(5,1),
  INDEX idx_measure_client_date (client_id, recorded_date),
  CONSTRAINT fk_measure_client
    FOREIGN KEY (client_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS progress_photos (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  client_id BIGINT NOT NULL,
  file_path VARCHAR(255) NOT NULL,
  pose_label VARCHAR(50),
  taken_at DATE NOT NULL,
  CONSTRAINT fk_photo_client
    FOREIGN KEY (client_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS health_reports (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  client_id BIGINT NOT NULL,
  report_title VARCHAR(120) NOT NULL,
  file_path VARCHAR(255) NOT NULL,
  uploaded_at DATE NOT NULL,
  CONSTRAINT fk_report_client
    FOREIGN KEY (client_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- ----------------------------------------------------------------------------
-- 6. Attendance, 24h Shared Videos & Notifications
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS attendance_logs (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  client_id BIGINT NOT NULL,
  attendance_date DATE NOT NULL,
  check_in_time TIME,
  status ENUM('PRESENT', 'ABSENT') NOT NULL DEFAULT 'PRESENT',
  UNIQUE KEY uq_client_date (client_id, attendance_date),
  CONSTRAINT fk_attendance_client
    FOREIGN KEY (client_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS training_videos (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  trainer_id BIGINT NOT NULL,
  title VARCHAR(150) NOT NULL,
  muscle_group VARCHAR(50),
  video_url VARCHAR(255) NOT NULL,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_video_trainer
    FOREIGN KEY (trainer_id) REFERENCES users(id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS shared_video_access (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  video_id BIGINT NOT NULL,
  client_id BIGINT NOT NULL,
  access_token VARCHAR(64) NOT NULL UNIQUE,
  expires_at DATETIME NOT NULL,
  CONSTRAINT fk_share_video
    FOREIGN KEY (video_id) REFERENCES training_videos(id) ON DELETE CASCADE,
  CONSTRAINT fk_share_client
    FOREIGN KEY (client_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS notifications (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  title VARCHAR(100) NOT NULL,
  message VARCHAR(255) NOT NULL,
  is_read BOOLEAN NOT NULL DEFAULT FALSE,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_notif_user_read (user_id, is_read),
  CONSTRAINT fk_notif_user
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB;


USE aniket;

-- 1. Trainer's YouTube video library
CREATE TABLE IF NOT EXISTS training_video (
    id BINARY(16) NOT NULL,
    trainer_id BINARY(16) NOT NULL,
    title VARCHAR(150) NOT NULL,
    muscle_group VARCHAR(60) NULL,
    youtube_video_id CHAR(11) NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),

    KEY ix_video_trainer (trainer_id, is_active, created_at),

    CONSTRAINT fk_video_trainer
        FOREIGN KEY (trainer_id)
        REFERENCES app_user(id)
        ON DELETE RESTRICT
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci;


-- 2. Client-specific 24-hour video access
CREATE TABLE IF NOT EXISTS shared_video_access (
    id BINARY(16) NOT NULL,
    video_id BINARY(16) NOT NULL,
    client_id BINARY(16) NOT NULL,
    shared_by BINARY(16) NOT NULL,

    shared_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    expires_at DATETIME(6) NOT NULL,
    revoked_at DATETIME(6) NULL,

    PRIMARY KEY (id),

    KEY ix_shared_video_client (
        client_id,
        expires_at,
        revoked_at
    ),

    KEY ix_shared_video_video (video_id),

    CONSTRAINT fk_shared_video
        FOREIGN KEY (video_id)
        REFERENCES training_video(id)
        ON DELETE CASCADE,

    CONSTRAINT fk_shared_client
        FOREIGN KEY (client_id)
        REFERENCES app_user(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_shared_by
        FOREIGN KEY (shared_by)
        REFERENCES app_user(id)
        ON DELETE RESTRICT,

    CONSTRAINT ck_shared_video_expiry
        CHECK (expires_at > shared_at)
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci;
-- ----------------------------------------------------------------------------
-- Deployment Cleanup & Schema Migration (idempotent for MySQL 8.0+)
-- ----------------------------------------------------------------------------
DROP TABLE IF EXISTS otp_verifications;

SET @has_users_pwd := (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'users' AND COLUMN_NAME = 'password_hash'
);
SET @sql_drop_users_pwd := IF(@has_users_pwd > 0, 'ALTER TABLE users DROP COLUMN password_hash', 'SELECT 1');
PREPARE stmt_drop_users_pwd FROM @sql_drop_users_pwd;
EXECUTE stmt_drop_users_pwd;
DEALLOCATE PREPARE stmt_drop_users_pwd;

SET @has_users_age := (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'users' AND COLUMN_NAME = 'age'
);
SET @sql_add_users_age := IF(@has_users_age = 0, 'ALTER TABLE users ADD COLUMN age INT NULL', 'SELECT 1');
PREPARE stmt_add_users_age FROM @sql_add_users_age;
EXECUTE stmt_add_users_age;
DEALLOCATE PREPARE stmt_add_users_age;
