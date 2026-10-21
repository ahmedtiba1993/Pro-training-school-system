-- Migration to rename promotion tables and sequence to plural/standard form
-- Compatible with both PostgreSQL and H2
ALTER TABLE IF EXISTS promotion RENAME TO promotions;
ALTER TABLE IF EXISTS accredited_promotion RENAME TO accredited_promotions;
ALTER TABLE IF EXISTS accelerated_promotion RENAME TO accelerated_promotions;
ALTER TABLE IF EXISTS continuous_promotion RENAME TO continuous_promotions;
ALTER TABLE IF EXISTS promotion_subject RENAME TO promotion_subjects;

ALTER SEQUENCE IF EXISTS promotion_sequence RENAME TO promotion_seq;
CREATE SEQUENCE IF NOT EXISTS promotion_seq START WITH 1 INCREMENT BY 1;
