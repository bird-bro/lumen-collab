-- V76__us_report_critical_value_free_text.sql - the 2026-12-18 user ruling supersedes the
-- draft dictionary-code projection: critical wording is doctor-entered free text. The
-- lifecycle state stays a FIRST-CLASS field: status = REPORTED / CONFIRMED, with explicit
-- reporter and confirmer audit pairs.
ALTER TABLE us_report_critical_value DROP COLUMN IF EXISTS critical_code;
