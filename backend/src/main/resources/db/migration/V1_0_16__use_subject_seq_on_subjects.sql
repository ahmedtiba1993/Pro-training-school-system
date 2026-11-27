-- Migrate subjects primary key generation to dedicated sequence subject_seq (allocationSize = 1)
-- Target: PostgreSQL (application-prod.yml)
CREATE SEQUENCE IF NOT EXISTS subject_seq START WITH 1 INCREMENT BY 1;

ALTER TABLE subjects ALTER COLUMN id DROP IDENTITY IF EXISTS;
ALTER TABLE subjects ALTER COLUMN id DROP DEFAULT;

SELECT setval('subject_seq', COALESCE((SELECT MAX(id) FROM subjects), 0) + 1, false);
