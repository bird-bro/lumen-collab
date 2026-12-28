-- V6__exam_order_operation_log.sql - the canonical order-aggregate operation log.
-- Department hosts vendor-copy this DDL; rows are append-only and the operator rides
-- EntityBase create_by. The shape is the current US ledger shape after V66/V71/V73.
-- Comment lines carry no semicolons per the vendored-DDL replay rule.
CREATE TABLE exam_order_operation_log (
    id            serial PRIMARY KEY,
    order_id      integer      NOT NULL,
    report_id     integer,
    action        varchar(32)  NOT NULL,
    detail        varchar(255),
    operate_time  timestamp    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted       integer      NOT NULL DEFAULT 0,
    create_by     integer,
    create_time   timestamp    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by     integer,
    update_time   timestamp,
    changes       jsonb,
    snapshot      jsonb
);
CREATE INDEX idx_exam_order_oplog_order ON exam_order_operation_log (order_id);
