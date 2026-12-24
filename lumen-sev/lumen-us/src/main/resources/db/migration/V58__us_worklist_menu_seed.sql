-- V58__us_worklist_menu_seed.sql - the US workstation 诊断列表 page seed (us-worklist-web
-- batch 1, task 1.1, specs/us-station "Menu and Perms Seed" - the worklist scenario):
-- the menu seed rides the US module's Flyway ledger and writes CROSS-SCHEMA into
-- system.menu_info/role_menu - the ruled V22/V32 CONTENT-guard discipline, the
-- lumen-patient V2 precedent (ids are data, perms/titles/components are the contract,
-- every statement re-runs as a row-count no-op once applied). The version follows the
-- us ledger's LIVE TAIL (V57 applied, V58 next): a mid-ledger version number would
-- apply out of order and Flyway rejects it. Structure (the V3__us_menu_seed.sql
-- statement shapes, MINUS the F-button section - the scenario rules NO F children):
--   1. the 诊断列表 C page (path worklist, component us/worklist/index, perms
--      us:order:list, icon NULL, sort 2) under the EXISTING US workstation W node -
--      anchored by CONTENT ONLY (up_id 0 + type W + title 超声工作站, the V22 contract
--      keys - the node was seeded by lumen-system V22, ids never assumed)
--   2. grant carry-over: any role holding a node of the us:order:list family receives
--      the W ancestor (the V3 section-3 shape - TreeUtils drops subtrees whose ancestor
--      chain is broken). NOTE: us:order:list is now the SHARED list-permission family -
--      it rides BOTH C pages (the V3 登记 page AND this 诊断列表 page), so the carry-over
--      JOIN brings registration-page holders out too. That is the EXPECTED behavior:
--      every role holding a us:order:list node deserves the W ancestor. Copy of the V3
--      shape, documented here per the change's ruling.
--   3. the admin auto-grant (role 1, NOT-EXISTS, the V3 section-4 shape) for the NEW
--      page + the W ancestor (the whole chain the console needs)
--   4. the setval tails on system.menu_info + system.role_menu (V14 discipline)
-- PERM-REUSE NOTE: no new perm is minted - the worklist page rides us:order:list (the
-- shared list-permission family, the scenario's explicit ruling), so this migration's
-- OWN guard keys on the page's unique content identity component us/worklist/index,
-- NEVER on the shared perms value (a perms-keyed guard would see the V3 registration
-- page and silently no-op the whole seed). Statement guards key only on NON-NULL
-- columns (up_id/type/title/component/deleted - component is NOT NULL for this C page),
-- the NULL-anchor case (the W node missing) is handled by the outer EXISTS guards (the
-- V32 shape), and every system table is qualified EXPLICITLY (the us ledger's default
-- schema is us), us tables are never qualified. Comment lines carry NO semicolons (the
-- re-execution test splits statements on semicolons - a semicolon inside a comment
-- truncates a statement mid-body). The US workstation W node is a REQUIRED anchor: if
-- it is missing the EXISTS guards no-op the whole seed (a content guard never invents
-- the parent).
-- PRODUCTION GRANT NOTE: the us service's connection role needs the cross-schema rights
-- on system.menu_info + system.role_menu already documented for the V3 seed (the
-- commented GRANT block in docs/deployment/pg-init.sql - documentation-only, decision 7).

-- ============ 1) the 诊断列表 C page under the US workstation W node ==============

INSERT INTO system.menu_info (up_id, type, title, perms, path, component, icon, sort)
SELECT (SELECT id FROM system.menu_info
         WHERE up_id = 0 AND type = 'W' AND title = '超声工作站' AND deleted = 0),
       'C', '诊断列表', 'us:order:list', 'worklist', 'us/worklist/index', NULL, 2
 WHERE EXISTS (SELECT 1 FROM system.menu_info
                WHERE up_id = 0 AND type = 'W' AND title = '超声工作站' AND deleted = 0)
   AND NOT EXISTS (SELECT 1 FROM system.menu_info
                    WHERE up_id = (SELECT id FROM system.menu_info
                                    WHERE up_id = 0 AND type = 'W'
                                      AND title = '超声工作站' AND deleted = 0)
                      AND type = 'C' AND component = 'us/worklist/index' AND deleted = 0);

-- ============ 2) grant carry-over: us:order:list holders get the W ancestor =======

INSERT INTO system.role_menu (role_id, menu_id)
SELECT DISTINCT rm.role_id,
       (SELECT id FROM system.menu_info
         WHERE up_id = 0 AND type = 'W' AND title = '超声工作站' AND deleted = 0)
  FROM system.role_menu rm
  JOIN system.menu_info m ON m.id = rm.menu_id
 WHERE m.type IN ('C', 'F')
   AND m.perms IN ('us:order:list')
   AND m.deleted = 0 AND rm.deleted = 0
   AND EXISTS (SELECT 1 FROM system.menu_info
                WHERE up_id = 0 AND type = 'W' AND title = '超声工作站' AND deleted = 0)
   AND NOT EXISTS (SELECT 1 FROM system.role_menu rm2
                    WHERE rm2.role_id = rm.role_id
                      AND rm2.menu_id = (SELECT id FROM system.menu_info
                                          WHERE up_id = 0 AND type = 'W'
                                            AND title = '超声工作站' AND deleted = 0)
                      AND rm2.deleted = 0);

-- ============ 3) the admin auto-grant (role 1) ===================================

INSERT INTO system.role_menu (role_id, menu_id)
SELECT 1, m.id FROM system.menu_info m
 WHERE m.deleted = 0
   AND ((m.type = 'W' AND m.title = '超声工作站' AND m.up_id = 0)
        OR (m.type = 'C' AND m.component = 'us/worklist/index'))
   AND NOT EXISTS (SELECT 1 FROM system.role_menu rm
                    WHERE rm.role_id = 1 AND rm.menu_id = m.id AND rm.deleted = 0);

-- ============ 4) the setval tails (V14 discipline) ===============================

SELECT setval(pg_get_serial_sequence('system.menu_info', 'id'),
              (SELECT MAX(id) FROM system.menu_info));
SELECT setval(pg_get_serial_sequence('system.role_menu', 'id'),
              (SELECT MAX(id) FROM system.role_menu));
