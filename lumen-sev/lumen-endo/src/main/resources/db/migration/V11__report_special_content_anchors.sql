-- V8__report_special_content_anchors.sql - additive report-instance/image anchors.
-- Department hosts vendor-copy this DDL at their own independent versions.
-- Logical references stay service-level; zero physical foreign keys.
ALTER TABLE exam_report_document
    ADD COLUMN sketch_url varchar(255),
    ADD COLUMN scope_device_id integer,
    ADD COLUMN scope_device_text varchar(160);
ALTER TABLE exam_report_image
    ADD COLUMN lesion_tag_name varchar(64),
    ADD COLUMN lesion_tag_color varchar(16),
    ADD COLUMN lesion_coord_x numeric(5, 2),
    ADD COLUMN lesion_coord_y numeric(5, 2);
ALTER TABLE exam_report_pdf_version
    ALTER COLUMN trigger_source TYPE varchar(32);
