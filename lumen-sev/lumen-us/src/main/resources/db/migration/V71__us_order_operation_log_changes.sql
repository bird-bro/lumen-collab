-- V71__us_order_operation_log_changes.sql - structured field-diff payload and
-- pre-reopen/signed snapshot on us_order_operation_log (us-operation-log)
--
-- changes: jsonb array of {field, before, after} pairs for AMEND / SAVE_DRAFT /
-- re-sign SUBMIT so the UI renders expandable before-after diffs without truncating
-- long report text at the 255-char detail column
-- snapshot: internal pre-reopen/signed ReportContent snapshot used to compute the
-- net modification diff across REOPEN -> edits -> SUBMIT (not serialized to the API)
ALTER TABLE us_order_operation_log
    ADD COLUMN changes  jsonb,
    ADD COLUMN snapshot jsonb;
