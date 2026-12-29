-- V80__report_tables_neutral_rename.sql - the US-prefixed report-domain artifact becomes
-- the department-neutral kernel names. Rows and columns are preserved by definition.
ALTER TABLE us_report RENAME TO exam_report_document;
ALTER TABLE us_capture_file RENAME TO exam_capture_file;
ALTER TABLE us_report_critical_value RENAME TO exam_report_critical_value;
ALTER TABLE us_report_image RENAME TO exam_report_image;
ALTER TABLE us_report_pdf_version RENAME TO exam_report_pdf_version;
ALTER TABLE us_report_print_log RENAME TO exam_report_print_log;
