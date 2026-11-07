-- Migration to add unique constraint and case-insensitive indexes on label and code columns in levels and specialties tables
-- Compatible with both PostgreSQL and H2
CREATE UNIQUE INDEX IF NOT EXISTS uk_levels_label ON levels (label);
CREATE UNIQUE INDEX IF NOT EXISTS uk_levels_label_lower ON levels (LOWER(label));
CREATE UNIQUE INDEX IF NOT EXISTS uk_levels_code_lower ON levels (LOWER(code));

CREATE UNIQUE INDEX IF NOT EXISTS uk_specialties_label ON specialties (label);
CREATE UNIQUE INDEX IF NOT EXISTS uk_specialties_label_lower ON specialties (LOWER(label));
CREATE UNIQUE INDEX IF NOT EXISTS uk_specialties_code_lower ON specialties (LOWER(code));
