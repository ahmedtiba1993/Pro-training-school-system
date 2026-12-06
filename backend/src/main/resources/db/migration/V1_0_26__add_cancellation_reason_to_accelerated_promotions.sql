-- Add cancellation_reason (max 500) to accelerated_promotions
-- Compatible with both PostgreSQL and H2

ALTER TABLE accelerated_promotions
    ADD COLUMN IF NOT EXISTS cancellation_reason VARCHAR(500);
