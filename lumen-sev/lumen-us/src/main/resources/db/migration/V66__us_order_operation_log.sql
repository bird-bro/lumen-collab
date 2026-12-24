-- V66__us_order_operation_log.sql - the order aggregate's full-lifecycle operation
-- log (user ruling 2026-12-08: 登记/登记单修改/报告的 EVERY operation leaves a
-- record - who did what and when, 相当于日志; the page surfaces the timeline in the
-- 操作记录 modal).
--
-- The write points span the registration family (REGISTER/AMEND/CANCEL - the station
-- service), the report lifecycle (ENTER/REOPEN/SAVE_DRAFT/SUBMIT/ABANDON), the image
-- family (PASTE/UNPIN/REORDER) and the capture family (CAPTURE/DELETE_CAPTURE) - all
-- stamp the action token + the free-form detail; the operator rides the EntityBase
-- create_by meta-fill and the display name resolves through the system user directory
-- at READ time (never stored). report_id is NULLABLE: the registration family and the
-- capture family write before any report row exists. The log is APPEND-ONLY (refused
-- operations roll back with their transaction - a refusal never leaves a row; no
-- UPDATE path exists).
--
-- House DDL rules honored: the EntityBase audit block on EVERY table, and COMMENT
-- LINES CARRY NO SEMICOLONS (the V36 house lesson).
CREATE TABLE us_order_operation_log (
    id           serial PRIMARY KEY,
    order_id     integer      NOT NULL,
    report_id    integer,
    action       varchar(16)  NOT NULL,
    detail       varchar(255),
    operate_time timestamp    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted        integer      NOT NULL DEFAULT 0,
    create_by      integer,
    create_time    timestamp    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by      integer,
    update_time    timestamp
);
CREATE INDEX idx_us_order_oplog_order ON us_order_operation_log (order_id);
