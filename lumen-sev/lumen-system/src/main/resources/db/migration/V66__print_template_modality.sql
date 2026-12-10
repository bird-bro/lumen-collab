-- V66__print_template_modality.sql - the print-template binding re-anchor
-- (user ruling 2026-12-09: 检查类型 = the dict-1024 modality VALUE token, e.g.
-- US / CT - the ExamItemRef.modality shape - NOT the rep_temp directory rows the
-- V64 design D4 anchored; the directories are 检查部位, the writing side's own
-- catalog). Replaces rep_print_template_type (created by V64, no live rows to
-- carry over - pre-release) with rep_print_template_modality:
--   modality  the dict-1024 VALUE token, UNIQUE among LIVE rows - one print
--             template per modality; the resolution chain becomes report
--             modality → bound template → THE default (通用兜底).
-- The DEFAULT template holds NO bindings by contract - it IS the fallback for
-- every unbound modality, so a binding on it would deadlock the uniqueness
-- (the service refuses; nothing to migrate - the seed never bound it).
-- IDEMPOTENCE: DDL is IF NOT EXISTS / DROP IF EXISTS - re-runs converge (the
-- V28/V29 discipline; comment lines carry NO semicolons).

DROP TABLE IF EXISTS system.rep_print_template_type;

CREATE TABLE IF NOT EXISTS system.rep_print_template_modality (
    id          serial PRIMARY KEY,
    template_id integer      NOT NULL,
    modality    varchar(16)  NOT NULL,
    deleted     integer      NOT NULL DEFAULT 0,
    create_by   integer,
    create_time timestamp,
    update_by   integer,
    update_time timestamp
);
CREATE UNIQUE INDEX IF NOT EXISTS rep_print_template_modality_live_uidx
    ON system.rep_print_template_modality (modality) WHERE deleted = 0;
CREATE INDEX IF NOT EXISTS rep_print_template_modality_template_idx
    ON system.rep_print_template_modality (template_id);

SELECT setval(pg_get_serial_sequence('system.rep_print_template_modality', 'id'),
              (SELECT MAX(id) FROM system.rep_print_template_modality));
