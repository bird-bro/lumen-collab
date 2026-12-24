-- V75__us_report_critical_value.sql - the report critical-value closed-loop event
-- (us-report-critical-value-sev task 1; coordination
-- openspec/coordination/us-report-critical-value.md). One live row per report:
-- REPORTED is persisted but not clinically confirmed; CONFIRMED is immutable. The
-- display text snapshot is written at report time, so print/history does not drift
-- with later dictionary edits. Superseded unconfirmed rows are soft-deleted; the
-- operation log is the audit history.
-- House DDL rules honored: EntityBase audit block, serial integer ids, logical
-- references with NO physical FK, varchar state/text columns, COMMENT LINES CARRY NO
-- SEMICOLONS (the V36 house lesson), live-row partial unique index (the V62 shape).
CREATE TABLE us_report_critical_value (
    id             serial PRIMARY KEY,
    order_id       integer      NOT NULL,          -- the owning order (logical, no FK)
    report_id      integer      NOT NULL,          -- the owning report instance (logical, no FK)
    critical_code  integer      NOT NULL,          -- dict_detail.code in catalog 1035
    critical_text  varchar(255) NOT NULL,          -- dict value snapshot at report time
    status         varchar(32)  NOT NULL,          -- REPORTED / CONFIRMED
    reported_by    integer,                        -- the reporting operator uid
    reported_at    timestamp    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    confirmed_by   integer,                        -- the confirming operator uid (NULL until confirmed)
    confirmed_at   timestamp,                      -- the confirmation moment (NULL until confirmed)
    deleted        integer      NOT NULL DEFAULT 0,
    create_by      integer,
    create_time    timestamp    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by      integer,
    update_time    timestamp    NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_us_report_critical_value_order ON us_report_critical_value (order_id);
CREATE UNIQUE INDEX uk_us_report_critical_value_live ON us_report_critical_value (report_id)
    WHERE deleted = 0;
