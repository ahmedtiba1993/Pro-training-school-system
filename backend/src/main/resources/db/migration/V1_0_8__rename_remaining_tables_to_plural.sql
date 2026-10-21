-- Migration to rename remaining entity tables to plural form for consistency
-- Compatible with both PostgreSQL and H2
ALTER TABLE IF EXISTS class_assignment RENAME TO class_assignments;
ALTER TABLE IF EXISTS class_group RENAME TO class_groups;
ALTER TABLE IF EXISTS enrollment_document_submission RENAME TO enrollment_document_submissions;
ALTER TABLE IF EXISTS attendance_record RENAME TO attendance_records;
ALTER TABLE IF EXISTS course_session RENAME TO course_sessions;
ALTER TABLE IF EXISTS parent RENAME TO parents;
ALTER TABLE IF EXISTS ref_teacher_specialty RENAME TO ref_teacher_specialties;
ALTER TABLE IF EXISTS student RENAME TO students;
ALTER TABLE IF EXISTS student_parent RENAME TO student_parents;
ALTER TABLE IF EXISTS teacher RENAME TO teachers;
ALTER TABLE IF EXISTS schedule RENAME TO schedules;
ALTER TABLE IF EXISTS time_slot_definition RENAME TO time_slot_definitions;
ALTER TABLE IF EXISTS timetable_slot RENAME TO timetable_slots;
ALTER TABLE IF EXISTS subject RENAME TO subjects;
