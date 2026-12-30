-- V10__report_document_row_link.sql - the content row gains its status-row link
-- (report-partition-sev task 4; the batch-1 partition dropped the order_id UNIQUE, so
-- the 1:1 order-based link and the acquireEnterLock ON CONFLICT(order_id) target both
-- retired): report_id references exam_report.id (logical, no FK) - one document row
-- per report row; the unique index is the ON CONFLICT target of the per-row
-- acquireEnterLockRow statement (NULLs never conflict - a never-entered report row
-- has no document row yet)
ALTER TABLE exam_report_document ADD COLUMN report_id integer;

-- backfill: every pre-existing document row belongs to the order's single status row
UPDATE exam_report_document d
SET report_id = r.id
FROM exam_report r
WHERE r.order_id = d.order_id AND r.deleted = 0;

CREATE UNIQUE INDEX uk_exam_report_document_report
    ON exam_report_document (report_id);
