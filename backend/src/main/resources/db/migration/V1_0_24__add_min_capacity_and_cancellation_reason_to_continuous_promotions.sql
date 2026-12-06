-- Add min_capacity (default 1) and cancellation_reason (max 500) to continuous_promotions
-- Compatible with both PostgreSQL and H2

ALTER TABLE continuous_promotions
    ADD COLUMN IF NOT EXISTS min_capacity INTEGER NOT NULL DEFAULT 1;

ALTER TABLE continuous_promotions
    ADD COLUMN IF NOT EXISTS cancellation_reason VARCHAR(500);

ALTER TABLE continuous_promotions
    DROP CONSTRAINT IF EXISTS chk_continuous_promotions_min_capacity_positive;

ALTER TABLE continuous_promotions
    ADD CONSTRAINT chk_continuous_promotions_min_capacity_positive
        CHECK (min_capacity >= 1);
