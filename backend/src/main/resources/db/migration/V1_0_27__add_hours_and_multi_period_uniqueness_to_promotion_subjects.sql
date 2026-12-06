-- Add snapshot hour columns (theory_hours, practical_hours, total_hours) and switch uniqueness to multi-period on promotion_subjects
-- Compatible with PostgreSQL 15+ and H2 2.2+

ALTER TABLE promotion_subjects ADD COLUMN IF NOT EXISTS theory_hours INTEGER;
ALTER TABLE promotion_subjects ADD COLUMN IF NOT EXISTS practical_hours INTEGER;
ALTER TABLE promotion_subjects ADD COLUMN IF NOT EXISTS total_hours INTEGER;

UPDATE promotion_subjects ps
SET theory_hours = COALESCE((SELECT s.theory_hours FROM subjects s WHERE s.id = ps.subject_id), 0),
    practical_hours = COALESCE((SELECT s.practical_hours FROM subjects s WHERE s.id = ps.subject_id), 0)
WHERE ps.theory_hours IS NULL OR ps.practical_hours IS NULL;

UPDATE promotion_subjects
SET total_hours = theory_hours + practical_hours
WHERE total_hours IS NULL OR total_hours <> theory_hours + practical_hours;

ALTER TABLE promotion_subjects ALTER COLUMN theory_hours SET NOT NULL;
ALTER TABLE promotion_subjects ALTER COLUMN practical_hours SET NOT NULL;
ALTER TABLE promotion_subjects ALTER COLUMN total_hours SET NOT NULL;

ALTER TABLE promotion_subjects DROP CONSTRAINT IF EXISTS chk_promotion_subjects_hours_consistency;
ALTER TABLE promotion_subjects
    ADD CONSTRAINT chk_promotion_subjects_hours_consistency
        CHECK (theory_hours >= 0 AND practical_hours >= 0 AND total_hours = theory_hours + practical_hours);

ALTER TABLE promotion_subjects DROP CONSTRAINT IF EXISTS uk_promotion_subjects_promotion_subject;
DROP INDEX IF EXISTS uk_promotion_subjects_promotion_subject;

ALTER TABLE promotion_subjects DROP CONSTRAINT IF EXISTS uk_promotion_subjects_promotion_subject_period;
DROP INDEX IF EXISTS uk_promotion_subjects_promotion_subject_period;

ALTER TABLE promotion_subjects
    ADD CONSTRAINT uk_promotion_subjects_promotion_subject_period
        UNIQUE NULLS NOT DISTINCT (promotion_id, subject_id, academic_period_id);

CREATE INDEX IF NOT EXISTS idx_promotion_subjects_subject
    ON promotion_subjects (subject_id);
