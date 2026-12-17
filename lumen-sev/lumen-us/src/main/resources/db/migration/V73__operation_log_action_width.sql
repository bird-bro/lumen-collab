-- V73__operation_log_action_width.sql - widen the order operation action token
-- (us-report-record-doctor-sev task 1.2 follow-up; SET_RECORD_DOCTOR is 17 chars and
-- exceeds V66's varchar(16) slot). varchar(32) leaves room for explicit verb tokens
-- without changing the append-only log shape.
ALTER TABLE us_order_operation_log ALTER COLUMN action TYPE varchar(32);
