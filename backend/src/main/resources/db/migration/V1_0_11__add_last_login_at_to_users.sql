-- Migration to add last_login_at timestamp on users table
-- Compatible with PostgreSQL and H2

ALTER TABLE users ADD COLUMN IF NOT EXISTS last_login_at TIMESTAMP WITH TIME ZONE;

CREATE INDEX IF NOT EXISTS idx_users_last_login_at ON users (last_login_at);
