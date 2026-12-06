-- Harden promotions optimistic locking, promotion_subjects coefficient precision/bounds, uniqueness, and indexes
-- Compatible with both PostgreSQL and H2
ALTER TABLE promotions ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;

UPDATE promotion_subjects
SET coefficient = 0.50
WHERE coefficient IS NULL OR coefficient < 0.50;

UPDATE promotion_subjects
SET coefficient = 20.00
WHERE coefficient > 20.00;

ALTER TABLE promotion_subjects ALTER COLUMN coefficient SET DATA TYPE NUMERIC(5, 2);

ALTER TABLE promotion_subjects DROP CONSTRAINT IF EXISTS chk_promotion_subjects_coefficient_range;

ALTER TABLE promotion_subjects
    ADD CONSTRAINT chk_promotion_subjects_coefficient_range
        CHECK (coefficient >= 0.50 AND coefficient <= 20.00);

CREATE SEQUENCE IF NOT EXISTS promotion_subject_seq START WITH 1 INCREMENT BY 1;

CREATE UNIQUE INDEX IF NOT EXISTS uk_promotion_subjects_promotion_subject
    ON promotion_subjects (promotion_id, subject_id);

CREATE INDEX IF NOT EXISTS idx_promotions_training_status
    ON promotions (training_id, status);

CREATE INDEX IF NOT EXISTS idx_promotions_status_start_date
    ON promotions (status, start_date);

CREATE INDEX IF NOT EXISTS idx_accredited_promotions_academic_year
    ON accredited_promotions (academic_year_id);

CREATE INDEX IF NOT EXISTS idx_promotion_subjects_period
    ON promotion_subjects (academic_period_id);
