-- V67: drop the explicit default-template mechanism (print-template-unbound-fallback,
-- user ruling 2026-12-09): the default IS the 类型 通用 template - the row carrying NO
-- modality bindings. Resolution falls back to the lowest-id unbound live row; the
-- seeded id=1 标准版式 (never bound) becomes that fallback untouched.
DROP INDEX IF EXISTS system.rep_print_template_live_default_uidx;
ALTER TABLE system.rep_print_template DROP COLUMN IF EXISTS is_default;
