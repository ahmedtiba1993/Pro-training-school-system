-- Enforce case-insensitive composite uniqueness of subject name within the same training
-- Target: PostgreSQL (expression index on LOWER(name))
CREATE UNIQUE INDEX IF NOT EXISTS uk_subjects_training_name_lower
    ON subjects (training_id, LOWER(name));
