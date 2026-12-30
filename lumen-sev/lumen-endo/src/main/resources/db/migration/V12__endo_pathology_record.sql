-- V11__endo_pathology_record.sql - the department-specific 1:1 pathology extension.
-- All fields optional; report_id is the live-row logical anchor with no physical FK.
CREATE TABLE exam_report_pathology (
    id                serial PRIMARY KEY,
    report_id         integer      NOT NULL,
    pathology_no      varchar(64),
    biopsy_site       varchar(255),
    patho_finding     text,
    patho_impression  text,
    hp                varchar(16),
    hbsag             varchar(16),
    hcv_ab            varchar(16),
    hiv_ab            varchar(16),
    tp_ab             varchar(16),
    backfill_by       integer,
    backfill_at       timestamp,
    deleted           integer      NOT NULL DEFAULT 0,
    create_by         integer,
    create_time       timestamp    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by         integer,
    update_time       timestamp    NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE UNIQUE INDEX uk_exam_report_pathology_live
    ON exam_report_pathology (report_id) WHERE deleted = 0;
CREATE INDEX idx_exam_report_pathology_report
    ON exam_report_pathology (report_id);
