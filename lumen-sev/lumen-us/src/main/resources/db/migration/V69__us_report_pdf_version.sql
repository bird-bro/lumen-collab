-- V69__us_report_pdf_version.sql - the versioned PDF archive chain (report-pdf-at-complete,
-- tasks 1.1/1.2, design D1): one row per sign event (submit, incl. the compound-print
-- sign), 1-based version per instance - the report's change-history chain so a signed
-- report owns an archived PDF regardless of whether it was ever printed (the
-- cloud-report scenario). pdf_url + archive_status record the pipeline's outcome AFTER
-- the sign transaction commits - PENDING/FAILED are NORMAL states, never sign refusals;
-- prior versions are immutable history (repair = re-sign -> version N+1). The
-- us_report_print_log archive columns go dormant (kept, no longer written).
-- House DDL rules honored: the EntityBase audit block, serial integer ids, logical
-- references with NO physical FK, varchar text for token/url columns, COMMENT LINES
-- CARRY NO SEMICOLONS (the V36 house lesson). No data seeds.
CREATE TABLE us_report_pdf_version (
    id             serial PRIMARY KEY,
    report_id      integer      NOT NULL,          -- the signed report row (logical)
    version        integer      NOT NULL,          -- 1-based per instance (next = max+1)
    pdf_url        varchar(255),                   -- the archived PDF fetch url (NULL until ARCHIVED)
    archive_status varchar(16)  NOT NULL DEFAULT 'PENDING',  -- PENDING/ARCHIVED/FAILED
    trigger_source varchar(16)  NOT NULL,          -- SUBMIT / COMPOUND_PRINT
    generated_by   integer,                        -- the signing operator uid
    generated_time timestamp    NOT NULL DEFAULT CURRENT_TIMESTAMP,  -- the sign moment
    deleted        integer      NOT NULL DEFAULT 0,
    create_by      integer,
    create_time    timestamp    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by      integer,
    update_time    timestamp    NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_us_report_pdf_version_report ON us_report_pdf_version (report_id);
