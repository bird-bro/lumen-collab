-- D4 dormancy (report-pdf-at-complete): the print log's archive face is DORMANT -
-- the archive state lives on the us_report_pdf_version chain. The vestigial column
-- stays (the latest-log view reads it) and answers NULL for every post-deploy row.
ALTER TABLE us_report_print_log ALTER COLUMN archive_status DROP DEFAULT;
ALTER TABLE us_report_print_log ALTER COLUMN archive_status DROP NOT NULL;
UPDATE us_report_print_log SET archive_status = NULL;
