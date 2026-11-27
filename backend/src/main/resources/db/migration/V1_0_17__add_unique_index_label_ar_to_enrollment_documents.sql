-- Migration to enforce uniqueness on label_ar in enrollment_documents table
-- Compatible with both PostgreSQL and H2
CREATE UNIQUE INDEX IF NOT EXISTS uk_enrollment_documents_label_ar ON enrollment_documents (label_ar);
