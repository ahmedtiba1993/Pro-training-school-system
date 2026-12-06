-- Move start_date and end_date from promotions to short-term promotion tables (accelerated_promotions, continuous_promotions)
-- Accredited promotions derive their dates from academic_years
-- Compatible with both PostgreSQL and H2

ALTER TABLE accelerated_promotions ADD COLUMN IF NOT EXISTS start_date DATE;
ALTER TABLE accelerated_promotions ADD COLUMN IF NOT EXISTS end_date DATE;

ALTER TABLE continuous_promotions ADD COLUMN IF NOT EXISTS start_date DATE;
ALTER TABLE continuous_promotions ADD COLUMN IF NOT EXISTS end_date DATE;

UPDATE accelerated_promotions ap
SET start_date = (SELECT p.start_date FROM promotions p WHERE p.id = ap.id),
    end_date = (SELECT p.end_date FROM promotions p WHERE p.id = ap.id)
WHERE ap.start_date IS NULL OR ap.end_date IS NULL;

UPDATE continuous_promotions cp
SET start_date = (SELECT p.start_date FROM promotions p WHERE p.id = cp.id),
    end_date = (SELECT p.end_date FROM promotions p WHERE p.id = cp.id)
WHERE cp.start_date IS NULL OR cp.end_date IS NULL;

ALTER TABLE accelerated_promotions ALTER COLUMN start_date SET NOT NULL;
ALTER TABLE accelerated_promotions ALTER COLUMN end_date SET NOT NULL;

ALTER TABLE continuous_promotions ALTER COLUMN start_date SET NOT NULL;
ALTER TABLE continuous_promotions ALTER COLUMN end_date SET NOT NULL;

DROP INDEX IF EXISTS idx_promotions_status_start_date;

CREATE INDEX IF NOT EXISTS idx_promotions_status
    ON promotions (status);

CREATE INDEX IF NOT EXISTS idx_accelerated_promotions_start_date
    ON accelerated_promotions (start_date);

CREATE INDEX IF NOT EXISTS idx_continuous_promotions_start_date
    ON continuous_promotions (start_date);

ALTER TABLE promotions DROP COLUMN IF EXISTS start_date;
ALTER TABLE promotions DROP COLUMN IF EXISTS end_date;
