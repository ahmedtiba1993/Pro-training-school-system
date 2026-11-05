-- Migration to add password_changed_at timestamp on users table
-- Compatible with PostgreSQL and H2

ALTER TABLE users ADD COLUMN IF NOT EXISTS password_changed_at TIMESTAMP WITH TIME ZONE;
