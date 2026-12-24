-- V56__number_rule_menu_seed.sql - FRESH-REPLAY SEED for the 号码规则 console surface
-- (the local-base migration 2026-11-30). The V40/V41 menu section only UPDATEs the
-- hand-made 号码规则 C node (remote id 976) through its perms/path/component renames -
-- on a fresh replay every UPDATE matches 0 rows, the menu never exists, and the whole
-- number-rule surface dies behind A0301 (NumberRuleApiTests + NumberRuleSeedTests
-- first-run evidence). This migration seeds the FINAL contract state directly and
-- converges whatever partial state the update chain produced on older ledgers -
-- the V40 REPAIR-PATH NOTE philosophy, one step further.
--
-- CONTENT-ANCHORED (the V40 philosophy: ids are data, perms are the contract): the
-- parent group resolves by title (系统配置 under the L1 系统 root - fresh-replay id 15,
-- the NumberRuleSeedTests.consoleEntryMovedToSystemGroup contract), every INSERT is
-- NOT-EXISTS-guarded by perms among live rows (the V15/V51 discipline), and the admin
-- auto-grant is the V51 NOT-EXISTS shape. IDEMPOTENCE: every statement re-runs as a
-- row-count no-op once applied. Comment lines carry NO semicolons (the V36 lesson).

-- ============ 1) the 号码规则 C leaf under the 系统配置 group =====================

INSERT INTO system.menu_info (up_id, type, title, perms, path, component, sort)
SELECT (SELECT id FROM system.menu_info
         WHERE type = 'M' AND title = '系统配置' AND deleted = 0
           AND up_id = (SELECT id FROM system.menu_info
                         WHERE up_id = 0 AND type = 'M' AND title = '系统'
                           AND deleted = 0)),
       'C', '号码规则', 'system:number:list', 'number-rules',
       'system/number-rule/index', 3
 WHERE EXISTS (SELECT 1 FROM system.menu_info
                WHERE type = 'M' AND title = '系统配置' AND deleted = 0
                  AND up_id = (SELECT id FROM system.menu_info
                                WHERE up_id = 0 AND type = 'M' AND title = '系统'
                                  AND deleted = 0))
   AND NOT EXISTS (SELECT 1 FROM system.menu_info
                    WHERE type = 'C' AND perms = 'system:number:list'
                      AND deleted = 0);

-- ============ 2) converge legacy-shape rows onto the final contract ==============
-- (older ledgers may carry the row with stale path/component from the update chain;
-- the perms string is the stable key - align the volatile columns)

UPDATE system.menu_info
   SET up_id = (SELECT id FROM system.menu_info
                 WHERE type = 'M' AND title = '系统配置' AND deleted = 0
                   AND up_id = (SELECT id FROM system.menu_info
                                 WHERE up_id = 0 AND type = 'M' AND title = '系统'
                                   AND deleted = 0)),
       path = 'number-rules',
       component = 'system/number-rule/index',
       update_time = CURRENT_TIMESTAMP
 WHERE type = 'C' AND perms = 'system:number:list' AND deleted = 0
   AND (path <> 'number-rules' OR component <> 'system/number-rule/index'
        OR up_id <> (SELECT id FROM system.menu_info
                      WHERE type = 'M' AND title = '系统配置' AND deleted = 0
                        AND up_id = (SELECT id FROM system.menu_info
                                      WHERE up_id = 0 AND type = 'M' AND title = '系统'
                                        AND deleted = 0)));

-- ============ 3) the three number-rule F buttons (the V15 CONTENT-guard) =========

INSERT INTO system.menu_info (up_id, type, title, perms, sort)
SELECT (SELECT id FROM system.menu_info
         WHERE type = 'C' AND perms = 'system:number:list' AND deleted = 0),
       'F', '新建', 'system:number:create', 1
 WHERE NOT EXISTS (SELECT 1 FROM system.menu_info
                    WHERE type = 'F' AND perms = 'system:number:create'
                      AND deleted = 0);

INSERT INTO system.menu_info (up_id, type, title, perms, sort)
SELECT (SELECT id FROM system.menu_info
         WHERE type = 'C' AND perms = 'system:number:list' AND deleted = 0),
       'F', '编辑', 'system:number:update', 2
 WHERE NOT EXISTS (SELECT 1 FROM system.menu_info
                    WHERE type = 'F' AND perms = 'system:number:update'
                      AND deleted = 0);

INSERT INTO system.menu_info (up_id, type, title, perms, sort)
SELECT (SELECT id FROM system.menu_info
         WHERE type = 'C' AND perms = 'system:number:list' AND deleted = 0),
       'F', '删除', 'system:number:delete', 3
 WHERE NOT EXISTS (SELECT 1 FROM system.menu_info
                    WHERE type = 'F' AND perms = 'system:number:delete'
                      AND deleted = 0);

-- ============ 4) the admin auto-grant (the V51 NOT-EXISTS shape) =================

INSERT INTO system.role_menu (role_id, menu_id)
SELECT 1, m.id
  FROM system.menu_info m
 WHERE m.perms IN ('system:number:list', 'system:number:create',
                   'system:number:update', 'system:number:delete')
   AND m.deleted = 0
   AND NOT EXISTS (SELECT 1 FROM system.role_menu rm
                    WHERE rm.role_id = 1 AND rm.menu_id = m.id AND rm.deleted = 0);
