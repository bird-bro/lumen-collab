-- V72__us_report_record_doctor.sql - the report's 记录医生 anchor
-- (us-report-record-doctor-sev task 1.1; coordination
-- openspec/coordination/us-report-record-doctor.md).
--
-- us_report gains record_by integer NULL: the explicitly selected record doctor's uid.
-- NULL is the unsigned "no explicit pick" state - submit later falls back to the submitting
-- operator. Display names and signature paths resolve from the system user directory; no
-- name snapshot is stored. STACKS AFTER V71.
ALTER TABLE us_report ADD COLUMN IF NOT EXISTS record_by integer;