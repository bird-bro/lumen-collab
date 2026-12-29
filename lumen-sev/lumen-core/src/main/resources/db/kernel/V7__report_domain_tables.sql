-- V7__report_domain_tables.sql - the canonical department-neutral report-domain DDL.
-- Department hosts vendor-copy this DDL; shapes are the current US ledger shape after
-- V62/V68/V69/V72/V74/V75/V76/V77, with the print-log archive face dormant. Logical
-- references stay service-level and audit columns ride the EntityBase block. Comment
-- lines carry no semicolons per the vendored-DDL replay rule.
CREATE TABLE exam_report_document (
    id             serial PRIMARY KEY,
    order_id       integer      NOT NULL UNIQUE,
    content        jsonb,
    status         varchar(32)  NOT NULL,
    lock_owner_uid integer,
    lock_at        timestamp,
    signed_by      integer,
    signed_at      timestamp,
    deleted        integer      NOT NULL DEFAULT 0,
    create_by      integer,
    create_time    timestamp    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by      integer,
    update_time    timestamp    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    rep_temp_id    integer,
    record_by      integer
);
CREATE INDEX idx_exam_report_document_content_gin
    ON exam_report_document USING gin (content);

CREATE TABLE exam_report_image (
    id              serial PRIMARY KEY,
    report_id       integer      NOT NULL,
    capture_file_id integer      NOT NULL,
    url             varchar(255),
    number_no       integer      NOT NULL,
    deleted         integer      NOT NULL DEFAULT 0,
    create_by       integer,
    create_time     timestamp    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by       integer,
    update_time     timestamp    NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE UNIQUE INDEX uk_exam_report_image_pair
    ON exam_report_image (capture_file_id, report_id) WHERE deleted = 0;
CREATE INDEX idx_exam_report_image_number
    ON exam_report_image (report_id, number_no);

CREATE TABLE exam_capture_file (
    id          serial PRIMARY KEY,
    order_id    integer      NOT NULL,
    url         varchar(255),
    mime        varchar(64),
    file_name   varchar(255),
    deleted     integer      NOT NULL DEFAULT 0,
    create_by   integer,
    create_time timestamp    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by   integer,
    update_time timestamp    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    upload_id   varchar(64)
);
CREATE INDEX idx_exam_capture_file_order ON exam_capture_file (order_id);
CREATE UNIQUE INDEX uk_exam_capture_file_upload
    ON exam_capture_file (order_id, upload_id)
    WHERE upload_id IS NOT NULL AND deleted = 0;

CREATE TABLE exam_report_critical_value (
    id             serial PRIMARY KEY,
    order_id       integer      NOT NULL,
    report_id      integer      NOT NULL,
    critical_text  varchar(255) NOT NULL,
    status         varchar(32)  NOT NULL,
    reported_by    integer,
    reported_at    timestamp    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    confirmed_by   integer,
    confirmed_at   timestamp,
    deleted        integer      NOT NULL DEFAULT 0,
    create_by      integer,
    create_time    timestamp    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by      integer,
    update_time    timestamp    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    cancelled_by   integer,
    cancelled_at   timestamp
);
CREATE INDEX idx_exam_report_critical_value_order
    ON exam_report_critical_value (order_id);
CREATE UNIQUE INDEX uk_exam_report_critical_value_live
    ON exam_report_critical_value (report_id) WHERE deleted = 0;

CREATE TABLE exam_report_print_log (
    id             serial PRIMARY KEY,
    report_id      integer      NOT NULL,
    template_id    integer,
    pdf_url        varchar(255),
    archive_status varchar(16),
    print_by       integer,
    print_time     timestamp    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted        integer      NOT NULL DEFAULT 0,
    create_by      integer,
    create_time    timestamp    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by      integer,
    update_time    timestamp    NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_exam_report_print_log_report
    ON exam_report_print_log (report_id);

CREATE TABLE exam_report_pdf_version (
    id             serial PRIMARY KEY,
    report_id      integer      NOT NULL,
    version        integer      NOT NULL,
    pdf_url        varchar(255),
    archive_status varchar(16)  NOT NULL DEFAULT 'PENDING',
    trigger_source varchar(16)  NOT NULL,
    generated_by   integer,
    generated_time timestamp    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted        integer      NOT NULL DEFAULT 0,
    create_by      integer,
    create_time    timestamp    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by      integer,
    update_time    timestamp    NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_exam_report_pdf_version_report
    ON exam_report_pdf_version (report_id);
