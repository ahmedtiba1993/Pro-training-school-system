-- Migration to rename tables to plural form for consistency
-- Compatible with both PostgreSQL and H2
ALTER TABLE IF EXISTS specialty RENAME TO specialties;
ALTER TABLE IF EXISTS level RENAME TO levels;
ALTER TABLE IF EXISTS training RENAME TO trainings;
ALTER TABLE IF EXISTS academic_year RENAME TO academic_years;
ALTER TABLE IF EXISTS period RENAME TO periods;
ALTER TABLE IF EXISTS holiday RENAME TO holidays;
ALTER TABLE IF EXISTS enrollment_document RENAME TO enrollment_documents;
