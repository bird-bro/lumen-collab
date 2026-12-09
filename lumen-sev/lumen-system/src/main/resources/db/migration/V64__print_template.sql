-- V64__print_template.sql - the print-template storage + seed (report-print-template,
-- batch 1 tasks 1.1/1.7 - spec deltas exam-setting "Print Template Columns" /
-- "Print Template Menu and Perms Seed"). Two tables in the SYSTEM schema (the
-- 2026-11-13 merge ruling - one service = one schema = one Flyway ledger):
--   rep_print_template       the department-agnostic print template (config jsonb
--                            carries the layout knobs verbatim; GIN indexed per the
--                            flexible-structure convention; the LIVE default carries a
--                            partial unique backstop - the service switch is atomic,
--                            the index is the race-safe belt as in V29);
--   rep_print_template_type  the exam-type bindings (type_id -> the rep_temp DIRECTORY
--                            row the writing templates hang under, UNIQUE among LIVE
--                            rows - one template per exam type; zero physical FKs, the
--                            V29 reference discipline).
-- The seed ships the deterministic-id DEFAULT US template (id 1, title
-- 超声检查报告单, the full default knob set - the dict-seed convention so rebuilds
-- are reproducible; guarded by id NOT EXISTS so a replay never resurrects a
-- user-deleted row), the 打印模板 page under the V32 报告配置 group + the
-- setting:printTemp:* F-button family (every non-page perm is grantable - the V61
-- deadlock lesson), the admin role-1 auto-grant, and the carry-over to roles holding
-- setting:temp:list (the V32 sibling-page rule). Rows are anchored BY CONTRACT
-- STRING (perms/component - NEVER a title id: user-edited menu titles have drifted,
-- design D7); the 报告配置 GROUP itself has no perms contract and resolves by its
-- V32 anchor (title under the 设置 root) with an EXISTS guard so a missing group
-- never orphans the page.
-- IDEMPOTENCE: every insert is NOT EXISTS-guarded among LIVE rows by its contract
-- string and every DDL is IF NOT EXISTS - re-runs converge (the V28/V29 discipline;
-- comment lines carry NO semicolons - the re-execution test splits statements on
-- semicolons; the seed config JSON contains none either). Proven by
-- PrintTemplateSeedTests / PrintTemplateMenuSeedTests.

-- ================= 1) the print template tables ================================

CREATE TABLE IF NOT EXISTS rep_print_template (
    id          serial PRIMARY KEY,
    name        varchar(128) NOT NULL,
    title       varchar(128),
    config      jsonb,
    is_default  integer      NOT NULL DEFAULT 0,
    enable      integer      NOT NULL DEFAULT 1,
    deleted     integer      NOT NULL DEFAULT 0,
    create_by   integer,
    create_time timestamp,
    update_by   integer,
    update_time timestamp
);
CREATE INDEX IF NOT EXISTS rep_print_template_config_gin
    ON rep_print_template USING GIN (config);
CREATE UNIQUE INDEX IF NOT EXISTS rep_print_template_live_default_uidx
    ON rep_print_template (is_default) WHERE deleted = 0 AND is_default = 1;

CREATE TABLE IF NOT EXISTS rep_print_template_type (
    id          serial PRIMARY KEY,
    template_id integer      NOT NULL,
    type_id     integer      NOT NULL,
    deleted     integer      NOT NULL DEFAULT 0,
    create_by   integer,
    create_time timestamp,
    update_by   integer,
    update_time timestamp
);
CREATE UNIQUE INDEX IF NOT EXISTS rep_print_template_type_live_type_uidx
    ON rep_print_template_type (type_id) WHERE deleted = 0;
CREATE INDEX IF NOT EXISTS rep_print_template_type_template_idx
    ON rep_print_template_type (template_id);

-- ================= 2) the deterministic default US template ====================

INSERT INTO system.rep_print_template (id, name, title, config, is_default, enable)
SELECT 1, '标准版式', '超声检查报告单',
       '{"version":1,"page":{"margins":[15,15,15,18]},"header":{"title":"超声检查报告单","titleAlign":"center","hospitalName":"","qr":true},"sections":{"strip":true,"imgs":true,"measure":true,"finding":true,"impression":true,"crit":true,"sign":true,"condensed":true},"strip":{"fontSize":14,"align":"left","fields":[{"key":"name","show":true},{"key":"genderAge","show":true},{"key":"imgno","show":true},{"key":"accno","show":true},{"break":true},{"key":"room","show":true},{"key":"device","show":true},{"key":"applydoc","show":true},{"key":"diag","show":true},{"break":true},{"key":"examitem","show":true}]},"image":{"singleWidthPct":60,"align":"center"},"measure":{"groupCount":2},"fonts":{"imgs":14,"measure":13,"finding":14,"impression":14,"sign":13,"findingAlign":"left","impressionAlign":"left"},"footer":{"note":"本报告仅作临床参考"}}'::jsonb,
       1, 1
 WHERE NOT EXISTS (SELECT 1 FROM system.rep_print_template WHERE id = 1);

SELECT setval(pg_get_serial_sequence('system.rep_print_template', 'id'),
              (SELECT MAX(id) FROM system.rep_print_template));

-- ================= 3) the 打印模板 page (the V32/V60 anchor shape) =============

INSERT INTO system.menu_info (up_id, type, title, perms, path, component, icon, sort)
SELECT (SELECT id FROM system.menu_info
         WHERE type = 'M' AND title = '报告配置' AND deleted = 0
           AND up_id = (SELECT id FROM system.menu_info
                         WHERE up_id = 0 AND type = 'M' AND title = '设置' AND deleted = 0)),
       'C', '打印模板', 'setting:printTemp:list', 'print-template',
       'setting/print-template/index', NULL, 5
 WHERE EXISTS (SELECT 1 FROM system.menu_info
                WHERE type = 'M' AND title = '报告配置' AND deleted = 0
                  AND up_id = (SELECT id FROM system.menu_info
                                WHERE up_id = 0 AND type = 'M' AND title = '设置'
                                  AND deleted = 0))
   AND NOT EXISTS (SELECT 1 FROM system.menu_info
                    WHERE type = 'C' AND perms = 'setting:printTemp:list' AND deleted = 0);

-- ================= 4) the F button family (the V61 grantability rule) ==========

INSERT INTO system.menu_info (up_id, type, title, perms, sort)
SELECT (SELECT id FROM system.menu_info
         WHERE type = 'C' AND perms = 'setting:printTemp:list' AND deleted = 0),
       'F', '查看模板', 'setting:printTemp:get', 1
 WHERE NOT EXISTS (SELECT 1 FROM system.menu_info
                    WHERE type = 'F' AND perms = 'setting:printTemp:get' AND deleted = 0);

INSERT INTO system.menu_info (up_id, type, title, perms, sort)
SELECT (SELECT id FROM system.menu_info
         WHERE type = 'C' AND perms = 'setting:printTemp:list' AND deleted = 0),
       'F', '保存模板', 'setting:printTemp:save', 2
 WHERE NOT EXISTS (SELECT 1 FROM system.menu_info
                    WHERE type = 'F' AND perms = 'setting:printTemp:save' AND deleted = 0);

INSERT INTO system.menu_info (up_id, type, title, perms, sort)
SELECT (SELECT id FROM system.menu_info
         WHERE type = 'C' AND perms = 'setting:printTemp:list' AND deleted = 0),
       'F', '编辑模板', 'setting:printTemp:update', 3
 WHERE NOT EXISTS (SELECT 1 FROM system.menu_info
                    WHERE type = 'F' AND perms = 'setting:printTemp:update' AND deleted = 0);

INSERT INTO system.menu_info (up_id, type, title, perms, sort)
SELECT (SELECT id FROM system.menu_info
         WHERE type = 'C' AND perms = 'setting:printTemp:list' AND deleted = 0),
       'F', '删除模板', 'setting:printTemp:delete', 4
 WHERE NOT EXISTS (SELECT 1 FROM system.menu_info
                    WHERE type = 'F' AND perms = 'setting:printTemp:delete' AND deleted = 0);

INSERT INTO system.menu_info (up_id, type, title, perms, sort)
SELECT (SELECT id FROM system.menu_info
         WHERE type = 'C' AND perms = 'setting:printTemp:list' AND deleted = 0),
       'F', '绑定类型', 'setting:printTemp:bind', 5
 WHERE NOT EXISTS (SELECT 1 FROM system.menu_info
                    WHERE type = 'F' AND perms = 'setting:printTemp:bind' AND deleted = 0);

INSERT INTO system.menu_info (up_id, type, title, perms, sort)
SELECT (SELECT id FROM system.menu_info
         WHERE type = 'C' AND perms = 'setting:printTemp:list' AND deleted = 0),
       'F', '打印渲染器', 'setting:printTemp:renderer', 6
 WHERE NOT EXISTS (SELECT 1 FROM system.menu_info
                    WHERE type = 'F' AND perms = 'setting:printTemp:renderer' AND deleted = 0);

-- ================= 5) the admin auto-grant (role 1, the V28 shape) =============

INSERT INTO system.role_menu (role_id, menu_id)
SELECT 1, m.id FROM system.menu_info m
 WHERE ((m.type = 'C' AND m.perms = 'setting:printTemp:list')
        OR m.perms IN ('setting:printTemp:get', 'setting:printTemp:save',
                       'setting:printTemp:update', 'setting:printTemp:delete',
                       'setting:printTemp:bind', 'setting:printTemp:renderer'))
   AND m.deleted = 0
   AND NOT EXISTS (SELECT 1 FROM system.role_menu rm
                    WHERE rm.role_id = 1 AND rm.menu_id = m.id AND rm.deleted = 0);

-- ================= 6) the carry-over (roles holding the sibling page) ==========

INSERT INTO system.role_menu (role_id, menu_id)
SELECT DISTINCT rm.role_id,
       (SELECT id FROM system.menu_info
         WHERE type = 'C' AND perms = 'setting:printTemp:list' AND deleted = 0)
  FROM system.role_menu rm
  JOIN system.menu_info m ON m.id = rm.menu_id
 WHERE m.type = 'C' AND m.perms = 'setting:temp:list'
   AND m.deleted = 0 AND rm.deleted = 0
   AND EXISTS (SELECT 1 FROM system.menu_info
                WHERE type = 'C' AND perms = 'setting:printTemp:list' AND deleted = 0)
   AND NOT EXISTS (SELECT 1 FROM system.role_menu rm2
                    WHERE rm2.role_id = rm.role_id
                      AND rm2.menu_id = (SELECT id FROM system.menu_info
                                          WHERE type = 'C'
                                            AND perms = 'setting:printTemp:list'
                                            AND deleted = 0)
                      AND rm2.deleted = 0);

-- ================= 7) the setval tails (V14 discipline) ========================

SELECT setval(pg_get_serial_sequence('system.menu_info', 'id'),
              (SELECT MAX(id) FROM system.menu_info));
SELECT setval(pg_get_serial_sequence('system.role_menu', 'id'),
              (SELECT MAX(id) FROM system.role_menu));
