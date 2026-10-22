-- Migration to add unique constraint on name and code columns in rooms table
-- Compatible with both PostgreSQL and H2
CREATE UNIQUE INDEX IF NOT EXISTS uk_rooms_name ON rooms (name);
CREATE UNIQUE INDEX IF NOT EXISTS uk_rooms_name_lower ON rooms (LOWER(name));
CREATE UNIQUE INDEX IF NOT EXISTS uk_rooms_code_lower ON rooms (LOWER(code));
