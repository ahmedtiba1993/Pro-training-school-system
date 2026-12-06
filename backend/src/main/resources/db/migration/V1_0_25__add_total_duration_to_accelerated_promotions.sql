-- Add total_duration column to accelerated_promotions
-- Compatible with both PostgreSQL and H2

ALTER TABLE accelerated_promotions
    ADD COLUMN IF NOT EXISTS total_duration INTEGER;

UPDATE accelerated_promotions
SET total_duration = duration_value
WHERE total_duration IS NULL AND duration_value IS NOT NULL;

ALTER TABLE accelerated_promotions
    DROP CONSTRAINT IF EXISTS chk_accelerated_promotions_total_duration_positive;

ALTER TABLE accelerated_promotions
    ADD CONSTRAINT chk_accelerated_promotions_total_duration_positive
        CHECK (total_duration IS NULL OR total_duration >= 1);
