-- Backfill and enforce positive, non-null default_coefficient on subjects
-- Compatible with both PostgreSQL and H2
UPDATE subjects
SET default_coefficient = 1.0
WHERE default_coefficient IS NULL OR default_coefficient <= 0;

ALTER TABLE subjects ALTER COLUMN default_coefficient SET NOT NULL;

ALTER TABLE subjects
    ADD CONSTRAINT chk_subjects_default_coefficient_positive CHECK (default_coefficient > 0);
