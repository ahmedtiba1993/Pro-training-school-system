-- Convert default_coefficient to exact NUMERIC(5, 2) and enforce [0.50, 20.00] bounds
-- Compatible with both PostgreSQL and H2
UPDATE subjects
SET default_coefficient = 0.50
WHERE default_coefficient IS NULL OR default_coefficient < 0.50;

UPDATE subjects
SET default_coefficient = 20.00
WHERE default_coefficient > 20.00;

ALTER TABLE subjects ALTER COLUMN default_coefficient SET DATA TYPE NUMERIC(5, 2);

ALTER TABLE subjects DROP CONSTRAINT IF EXISTS chk_subjects_default_coefficient_positive;

ALTER TABLE subjects
    ADD CONSTRAINT chk_subjects_default_coefficient_range
        CHECK (default_coefficient >= 0.50 AND default_coefficient <= 20.00);
