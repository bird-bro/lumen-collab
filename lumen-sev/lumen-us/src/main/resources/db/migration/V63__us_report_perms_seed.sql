-- V63__us_report_perms_seed.sql - the report action-perm family seed (us-report-workflow-sev
-- batch 1, task 1.5, specs/exam-report "Report Perms Seed"): the 报告 F-button family
-- (8 nodes - enter/draft/submit/abandon, capture, paste, order, history) hangs under
-- the EXISTING 诊断 C page (component us/worklist/index, the V58/V60/V61 contract key -
-- NEVER the shared perms, the V60 discipline: both US C pages ride us:order:list), and
-- the admin role (role 1) receives the family on seed. Structure:
--   1. the eight F nodes - DETERMINISTIC ids 900-907 (the seed's own contract,
--      stable across installs) with ON CONFLICT (id) DO NOTHING: the re-run is a
--      no-op that never overwrites operator edits (a hand-edited title survives, a
--      soft-deleted node stays dead - yield, never repair-and-diverge). The band sits
--      ABOVE every existing system.menu_info row, live or soft-deleted (the shared
--      server's ceiling was 118 at seed-authoring time, verified 2026-12-03. Probes
--      insert from the sequence, which the setval tails push PAST the band below) -
--      the V15 explicit-id lesson (dead ut-probe rows inside a low seed band silently
--      no-oping the whole seed) cannot recur above the ceiling. The parent anchor is
--      CONTENT-ONLY (an outer EXISTS guard, the V32 shape - a content guard never
--      invents the parent, a missing 诊断 page no-ops the whole seed).
--   2. the admin auto-grant (role 1, NOT-EXISTS among live rows, the V15 section-2
--      shape) for the whole family.
--   3. the setval tails on system.menu_info + system.role_menu (the V14/V59
--      discipline) - the application-side sequences land ABOVE the seeded band, so
--      operator-created menus and grants never collide with the deterministic ids.
-- Statement guards key only on NON-NULL columns (type/component/perms/deleted), every
-- system table is qualified EXPLICITLY (the us ledger's default schema is us), us
-- tables are never used here, and comment lines carry NO semicolons (the re-execution
-- test splits statements on semicolons - a semicolon inside a comment truncates a
-- statement mid-body). PRODUCTION GRANT NOTE: the us service's connection role needs
-- the cross-schema rights on system.menu_info + system.role_menu already documented
-- for the V3 seed (the commented GRANT block in docs/deployment/pg-init.sql).

-- ============ 1) the 报告 F-button family under the 诊断 C page ==================

INSERT INTO system.menu_info (id, up_id, type, title, perms, path, component, icon, sort)
SELECT 900,
       (SELECT id FROM system.menu_info
         WHERE type = 'C' AND component = 'us/worklist/index' AND deleted = 0),
       'F', '进入报告', 'us:report:enter', NULL, NULL, NULL, 1
 WHERE EXISTS (SELECT 1 FROM system.menu_info
                WHERE type = 'C' AND component = 'us/worklist/index' AND deleted = 0)
 ON CONFLICT (id) DO NOTHING;

INSERT INTO system.menu_info (id, up_id, type, title, perms, path, component, icon, sort)
SELECT 901,
       (SELECT id FROM system.menu_info
         WHERE type = 'C' AND component = 'us/worklist/index' AND deleted = 0),
       'F', '保存草稿', 'us:report:draft', NULL, NULL, NULL, 2
 WHERE EXISTS (SELECT 1 FROM system.menu_info
                WHERE type = 'C' AND component = 'us/worklist/index' AND deleted = 0)
 ON CONFLICT (id) DO NOTHING;

INSERT INTO system.menu_info (id, up_id, type, title, perms, path, component, icon, sort)
SELECT 902,
       (SELECT id FROM system.menu_info
         WHERE type = 'C' AND component = 'us/worklist/index' AND deleted = 0),
       'F', '提交报告', 'us:report:submit', NULL, NULL, NULL, 3
 WHERE EXISTS (SELECT 1 FROM system.menu_info
                WHERE type = 'C' AND component = 'us/worklist/index' AND deleted = 0)
 ON CONFLICT (id) DO NOTHING;

INSERT INTO system.menu_info (id, up_id, type, title, perms, path, component, icon, sort)
SELECT 903,
       (SELECT id FROM system.menu_info
         WHERE type = 'C' AND component = 'us/worklist/index' AND deleted = 0),
       'F', '放弃报告', 'us:report:abandon', NULL, NULL, NULL, 4
 WHERE EXISTS (SELECT 1 FROM system.menu_info
                WHERE type = 'C' AND component = 'us/worklist/index' AND deleted = 0)
 ON CONFLICT (id) DO NOTHING;

INSERT INTO system.menu_info (id, up_id, type, title, perms, path, component, icon, sort)
SELECT 904,
       (SELECT id FROM system.menu_info
         WHERE type = 'C' AND component = 'us/worklist/index' AND deleted = 0),
       'F', '采图', 'us:report:capture', NULL, NULL, NULL, 5
 WHERE EXISTS (SELECT 1 FROM system.menu_info
                WHERE type = 'C' AND component = 'us/worklist/index' AND deleted = 0)
 ON CONFLICT (id) DO NOTHING;

INSERT INTO system.menu_info (id, up_id, type, title, perms, path, component, icon, sort)
SELECT 905,
       (SELECT id FROM system.menu_info
         WHERE type = 'C' AND component = 'us/worklist/index' AND deleted = 0),
       'F', '贴图', 'us:report:paste', NULL, NULL, NULL, 6
 WHERE EXISTS (SELECT 1 FROM system.menu_info
                WHERE type = 'C' AND component = 'us/worklist/index' AND deleted = 0)
 ON CONFLICT (id) DO NOTHING;

INSERT INTO system.menu_info (id, up_id, type, title, perms, path, component, icon, sort)
SELECT 906,
       (SELECT id FROM system.menu_info
         WHERE type = 'C' AND component = 'us/worklist/index' AND deleted = 0),
       'F', '图片排序', 'us:report:order', NULL, NULL, NULL, 7
 WHERE EXISTS (SELECT 1 FROM system.menu_info
                WHERE type = 'C' AND component = 'us/worklist/index' AND deleted = 0)
 ON CONFLICT (id) DO NOTHING;

INSERT INTO system.menu_info (id, up_id, type, title, perms, path, component, icon, sort)
SELECT 907,
       (SELECT id FROM system.menu_info
         WHERE type = 'C' AND component = 'us/worklist/index' AND deleted = 0),
       'F', '历史对比', 'us:report:history', NULL, NULL, NULL, 8
 WHERE EXISTS (SELECT 1 FROM system.menu_info
                WHERE type = 'C' AND component = 'us/worklist/index' AND deleted = 0)
 ON CONFLICT (id) DO NOTHING;

-- ============ 2) the admin auto-grant (role 1) ===================================

INSERT INTO system.role_menu (role_id, menu_id)
SELECT 1, m.id FROM system.menu_info m
 WHERE m.type = 'F'
   AND m.perms IN ('us:report:enter', 'us:report:draft', 'us:report:submit',
                   'us:report:abandon', 'us:report:capture', 'us:report:paste',
                   'us:report:order', 'us:report:history')
   AND m.deleted = 0
   AND NOT EXISTS (SELECT 1 FROM system.role_menu rm
                    WHERE rm.role_id = 1 AND rm.menu_id = m.id AND rm.deleted = 0);

-- ============ 3) the setval tails (the V14/V59 discipline) =======================

SELECT setval(pg_get_serial_sequence('system.menu_info', 'id'),
              (SELECT MAX(id) FROM system.menu_info));
SELECT setval(pg_get_serial_sequence('system.role_menu', 'id'),
              (SELECT MAX(id) FROM system.role_menu));
