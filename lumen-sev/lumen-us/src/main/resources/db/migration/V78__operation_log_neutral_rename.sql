-- V78__operation_log_neutral_rename.sql - the stage-A US-prefixed artifact becomes the
-- department-neutral kernel name. Rows are preserved and only the physical name moves.
ALTER TABLE us_order_operation_log RENAME TO exam_order_operation_log;
