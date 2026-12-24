-- V68__print_template_modality_column.sql - the binding re-anchor collapses to a
-- column (user ruling 2026-12-09: 检查类型 binding becomes SINGLE-SELECT - one
-- print template serves ONE exam type): rep_print_template.modality (nullable -
-- NULL = the 通用 fallback, print-template-unbound-fallback) replaces the
-- rep_print_template_modality join table. The uniqueness "one template per
-- modality" becomes a DB partial unique index over LIVE rows - race-free, and
-- the app-side conflict probe retires with the table.
-- IDEMPOTENCE: IF NOT EXISTS / DROP IF EXISTS - re-runs converge (V66/V67
-- discipline; comment lines carry NO semicolons).

ALTER TABLE system.rep_print_template
    ADD COLUMN IF NOT EXISTS modality varchar(16);

-- one binding row per template today (single-select ruling) - first by id wins
-- for any multi-bound legacy shape; dropped types fall back to the 通用 row
UPDATE system.rep_print_template t
SET modality = (SELECT m.modality FROM system.rep_print_template_modality m
                WHERE m.template_id = t.id AND m.deleted = 0
                ORDER BY m.id LIMIT 1)
WHERE t.deleted = 0
  AND EXISTS (SELECT 1 FROM system.rep_print_template_modality m
              WHERE m.template_id = t.id AND m.deleted = 0);

DROP TABLE IF EXISTS system.rep_print_template_modality;

CREATE UNIQUE INDEX IF NOT EXISTS rep_print_template_modality_live_uidx
    ON system.rep_print_template (modality) WHERE deleted = 0 AND modality IS NOT NULL;
