-- Migration to add unique constraint and case-insensitive indexes on label and code columns in enrollment_documents table
-- Note: PostgreSQL supports LOWER(...) expression indexes; H2 2.4.x rejects expression indexes in CREATE UNIQUE INDEX.
CREATE UNIQUE INDEX IF NOT EXISTS uk_enrollment_documents_label ON enrollment_documents (label);
CREATE UNIQUE INDEX IF NOT EXISTS uk_enrollment_documents_label_lower ON enrollment_documents (LOWER(label));
CREATE UNIQUE INDEX IF NOT EXISTS uk_enrollment_documents_code_lower ON enrollment_documents (LOWER(code));
