-- Migration to allow multiple user accounts per person (differentiated by role)
-- Compatible with PostgreSQL and H2

ALTER TABLE users DROP CONSTRAINT IF EXISTS uk_users_person;
ALTER TABLE users DROP CONSTRAINT IF EXISTS users_person_id_key;
DROP INDEX IF EXISTS uk_users_person;
DROP INDEX IF EXISTS uk_users_person_id;
DROP INDEX IF EXISTS users_person_id_key;

-- Add composite unique index ensuring at most one account per role for a given person
CREATE UNIQUE INDEX IF NOT EXISTS uk_users_person_role ON users (person_id, role);
