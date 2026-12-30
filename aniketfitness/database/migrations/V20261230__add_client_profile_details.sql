-- Adds extended client personal and residential address columns to client_profile.
-- Note: SchemaMigrationRunner.java also applies these columns automatically on app startup.

ALTER TABLE client_profile
    ADD COLUMN IF NOT EXISTS date_of_birth DATE NULL,
    ADD COLUMN IF NOT EXISTS whatsapp_number VARCHAR(20) NULL,
    ADD COLUMN IF NOT EXISTS house_no VARCHAR(80) NULL,
    ADD COLUMN IF NOT EXISTS building_name VARCHAR(120) NULL,
    ADD COLUMN IF NOT EXISTS street VARCHAR(160) NULL,
    ADD COLUMN IF NOT EXISTS area VARCHAR(120) NULL,
    ADD COLUMN IF NOT EXISTS city VARCHAR(80) NULL;
