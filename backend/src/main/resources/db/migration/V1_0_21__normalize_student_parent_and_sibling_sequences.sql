-- Normalize student_parent_seq and student_sibling_seq to snake_case with INCREMENT BY 1
-- Compatible with both PostgreSQL and H2
CREATE SEQUENCE IF NOT EXISTS student_parent_seq START WITH 1 INCREMENT BY 1;
ALTER SEQUENCE student_parent_seq INCREMENT BY 1;

ALTER SEQUENCE IF EXISTS studentsibling_seq RENAME TO student_sibling_seq;
CREATE SEQUENCE IF NOT EXISTS student_sibling_seq START WITH 1 INCREMENT BY 1;
ALTER SEQUENCE student_sibling_seq INCREMENT BY 1;
