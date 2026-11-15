-- Brings databases that existed before Flyway (baselined at version 1) up to the V1 schema.
-- Every statement is safe to run again, and is a no-op on a database created by V1.

-- Formerly applied at startup by config/DatabaseSchemaPatcher.
ALTER TABLE IF EXISTS business_lines ADD COLUMN IF NOT EXISTS uses_fa_pipeline BOOLEAN DEFAULT false;
UPDATE business_lines SET uses_fa_pipeline = false WHERE uses_fa_pipeline IS NULL;
ALTER TABLE IF EXISTS business_lines ALTER COLUMN uses_fa_pipeline SET NOT NULL;

ALTER TABLE IF EXISTS opportunities ADD COLUMN IF NOT EXISTS pipeline VARCHAR(20) DEFAULT 'GENERAL';
UPDATE opportunities SET pipeline = 'GENERAL' WHERE pipeline IS NULL;
ALTER TABLE IF EXISTS opportunities ALTER COLUMN pipeline SET NOT NULL;
ALTER TABLE IF EXISTS opportunities ADD COLUMN IF NOT EXISTS project_value NUMERIC(18, 2);
ALTER TABLE IF EXISTS opportunities ADD COLUMN IF NOT EXISTS project_fee NUMERIC(18, 2);
ALTER TABLE IF EXISTS opportunities ADD COLUMN IF NOT EXISTS commission_percent NUMERIC(5, 2);

ALTER TABLE IF EXISTS files ADD COLUMN IF NOT EXISTS account_id UUID;
ALTER TABLE IF EXISTS files ADD COLUMN IF NOT EXISTS contact_id UUID;

-- follow_ups.is_done is NOT NULL; ddl-auto could never add it to a table that already had rows.
ALTER TABLE IF EXISTS follow_ups ADD COLUMN IF NOT EXISTS is_done BOOLEAN NOT NULL DEFAULT false;
UPDATE follow_ups SET is_done = false WHERE is_done IS NULL;

-- Contact fields the form and import collect (audit API-2 / DB-9).
ALTER TABLE IF EXISTS contacts ADD COLUMN IF NOT EXISTS country VARCHAR(100);
ALTER TABLE IF EXISTS contacts ADD COLUMN IF NOT EXISTS department VARCHAR(150);
ALTER TABLE IF EXISTS contacts ADD COLUMN IF NOT EXISTS interview_date DATE;
