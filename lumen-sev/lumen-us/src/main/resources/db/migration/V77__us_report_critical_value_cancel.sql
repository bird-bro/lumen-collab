-- V77__us_report_critical_value_cancel.sql - the explicit critical-value revocation
-- (us-report-critical-value-sev follow-up; user ruling 2026-12-18: a CONFIRMED event
-- is revocable too). CANCELLED is a first-class live state, not a field wipe: the
-- description and the prior report/confirm audit pairs remain on the row, while the
-- cancellation pair records who performed the revoke. The operation log is the
-- append-only audit trail.
ALTER TABLE us_report_critical_value
    ADD COLUMN IF NOT EXISTS cancelled_by integer,
    ADD COLUMN IF NOT EXISTS cancelled_at timestamp;
