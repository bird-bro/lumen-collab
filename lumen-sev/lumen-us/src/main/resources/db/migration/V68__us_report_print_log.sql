-- V68__us_report_print_log.sql - the print log + the applied-writing-template anchor
-- (report-print-template batch 3, tasks 3.1/3.2, design D5/D4):
--   us_report_print_log    one row per print action of a signed report: the resolved
--                          template id (the binding chain's answer, nullable on
--                          degrade), the operator, the print moment; pdf_url +
--                          archive_status record the PDF pipeline's outcome AFTER the
--                          print transaction commits - the sidecar is runtime-optional
--                          so PENDING/FAILED are NORMAL states, never print refusals
--   us_report.rep_temp_id  ADDITIVE column: the applied writing-template id recorded
--                          on the draft save (the print-resolution chain's input -
--                          repTempId → writing template → directory → bound template;
--                          free-written reports leave it NULL and resolve the default
--                          template; re-applying overwrites with the latest id)
-- House DDL rules honored: the EntityBase audit block on the new table, serial integer
-- ids, logical references with NO physical FK (the kernel shape), varchar text for
-- token/url columns, COMMENT LINES CARRY NO SEMICOLONS (the V36 house lesson). No data
-- seeds.
ALTER TABLE us_report ADD COLUMN rep_temp_id integer;

CREATE TABLE us_report_print_log (
    id             serial PRIMARY KEY,
    report_id      integer      NOT NULL,          -- the printed report row (logical)
    template_id    integer,                        -- the resolved print template (nullable on degrade)
    pdf_url        varchar(255),                   -- the archived PDF fetch url (NULL on fail)
    archive_status varchar(16)  NOT NULL DEFAULT 'PENDING',  -- PENDING/ARCHIVED/FAILED
    print_by       integer,                        -- the printing operator uid
    print_time     timestamp    NOT NULL DEFAULT CURRENT_TIMESTAMP,  -- the print moment
    deleted        integer      NOT NULL DEFAULT 0,
    create_by      integer,
    create_time    timestamp    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by      integer,
    update_time    timestamp    NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_us_report_print_log_report ON us_report_print_log (report_id);
