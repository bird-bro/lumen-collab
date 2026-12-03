-- V62__booking_rules_group.sql - the L1 「设置」 gains the L2 「预约规则」 group and
-- the two booking-pipeline rule pages re-group under it (menu-name user ruling
-- 2026-12-03): the 放号设置 leaf (ex 预约设置 - the V51 seed titled it 预约设置 under
-- the then-检查配置 group, 拍板 06-A) leaves the exam-catalog family, and the 号码规则
-- leaf leaves the 系统→配置 platform family - both are the rules the booking pipeline
-- consumes (the slot policy decides when/how much can be booked, the number rules
-- decide how the numbers issue). The 检查配置 group stays PURE CATALOG (项目/部位/方法)
-- and 系统→配置 stays PURE PLATFORM MACHINERY (字典/菜单) - the L1 split sharpens to
-- 设置=业务配置, 系统=平台配置.
--
-- CONTENT-ANCHORED (the V32/V56 philosophy: ids are data, perms are the contract):
-- the L1 设置 row resolves by up_id 0 + type M + title 设置, the new group by its
-- title under that row, the two leaves by their PERMS strings - which NEVER move
-- (setting:slot:* / system:number:* stay the contract keys; the F buttons hang off
-- the C nodes and ride along unaddressed). role_menu binds menu_id, so the move
-- leaves every existing page grant intact; only the new GROUP row needs granting.
-- Grant chain: every role holding either moved page receives the group (the V32
-- carry-over shape - TreeUtils drops subtrees whose ancestor chain is broken), then
-- the admin auto-grant (NOT-EXISTS, the V51 shape) and the setval tails (V14).
-- IDEMPOTENCE: every statement re-runs as a row-count no-op once applied (proven by
-- AuthBookingRulesMenuMoveTests). Comment lines carry NO semicolons (the V36
-- lesson - the replay tests split statements on semicolons).

-- ============ 1) the L2 「预约规则」 directory under the L1 「设置」 row =========

INSERT INTO system.menu_info (up_id, type, title, perms, path, component, icon, sort)
SELECT (SELECT id FROM system.menu_info
         WHERE up_id = 0 AND type = 'M' AND title = '设置' AND deleted = 0),
       'M', '预约规则', NULL, NULL, NULL, 'schedule', 3
 WHERE EXISTS (SELECT 1 FROM system.menu_info
                WHERE up_id = 0 AND type = 'M' AND title = '设置' AND deleted = 0)
   AND NOT EXISTS (SELECT 1 FROM system.menu_info
                    WHERE up_id = (SELECT id FROM system.menu_info
                                    WHERE up_id = 0 AND type = 'M'
                                      AND title = '设置' AND deleted = 0)
                      AND type = 'M' AND title = '预约规则' AND deleted = 0);

-- ============ 2) grant carry-over: holders of either page receive the group =====

INSERT INTO system.role_menu (role_id, menu_id)
SELECT DISTINCT rm.role_id,
       (SELECT id FROM system.menu_info
         WHERE type = 'M' AND title = '预约规则' AND deleted = 0
           AND up_id = (SELECT id FROM system.menu_info
                         WHERE up_id = 0 AND type = 'M' AND title = '设置'
                           AND deleted = 0))
  FROM system.role_menu rm
  JOIN system.menu_info m ON m.id = rm.menu_id
 WHERE m.type = 'C'
   AND m.perms IN ('setting:slot:list', 'system:number:list')
   AND m.deleted = 0 AND rm.deleted = 0
   AND EXISTS (SELECT 1 FROM system.menu_info
                WHERE type = 'M' AND title = '预约规则' AND deleted = 0
                  AND up_id = (SELECT id FROM system.menu_info
                                WHERE up_id = 0 AND type = 'M' AND title = '设置'
                                  AND deleted = 0))
   AND NOT EXISTS (SELECT 1 FROM system.role_menu rm2
                    WHERE rm2.role_id = rm.role_id
                      AND rm2.menu_id = (SELECT id FROM system.menu_info
                                          WHERE type = 'M' AND title = '预约规则'
                                            AND deleted = 0
                                            AND up_id = (SELECT id FROM system.menu_info
                                                          WHERE up_id = 0 AND type = 'M'
                                                            AND title = '设置'
                                                            AND deleted = 0))
                      AND rm2.deleted = 0);

-- ============ 3) the 放号设置 leaf re-parents + renames BY PERMS =================
-- (the ex 预约设置 leaf: V51 seeded it under 检查配置 sort 4; the V62 move rides the
-- perms anchor - title rename + re-parent + re-sort converge in ONE statement, the
-- V56 convergence discipline, fresh-replay and legacy ledgers alike)

UPDATE system.menu_info c
   SET up_id = (SELECT id FROM system.menu_info
                 WHERE type = 'M' AND title = '预约规则' AND deleted = 0
                   AND up_id = (SELECT id FROM system.menu_info
                                 WHERE up_id = 0 AND type = 'M' AND title = '设置'
                                   AND deleted = 0)),
       title = '放号设置',
       sort = 1,
       update_time = CURRENT_TIMESTAMP
 WHERE c.type = 'C'
   AND c.perms = 'setting:slot:list'
   AND c.deleted = 0
   AND EXISTS (SELECT 1 FROM system.menu_info
                WHERE type = 'M' AND title = '预约规则' AND deleted = 0
                  AND up_id = (SELECT id FROM system.menu_info
                                WHERE up_id = 0 AND type = 'M' AND title = '设置'
                                  AND deleted = 0))
   AND (c.up_id <> (SELECT id FROM system.menu_info
                     WHERE type = 'M' AND title = '预约规则' AND deleted = 0
                       AND up_id = (SELECT id FROM system.menu_info
                                     WHERE up_id = 0 AND type = 'M' AND title = '设置'
                                       AND deleted = 0))
        OR c.title <> '放号设置'
        OR c.sort <> 1);

-- ============ 4) the 号码规则 leaf re-parents BY PERMS ===========================

UPDATE system.menu_info c
   SET up_id = (SELECT id FROM system.menu_info
                 WHERE type = 'M' AND title = '预约规则' AND deleted = 0
                   AND up_id = (SELECT id FROM system.menu_info
                                 WHERE up_id = 0 AND type = 'M' AND title = '设置'
                                   AND deleted = 0)),
       sort = 2,
       update_time = CURRENT_TIMESTAMP
 WHERE c.type = 'C'
   AND c.perms = 'system:number:list'
   AND c.deleted = 0
   AND EXISTS (SELECT 1 FROM system.menu_info
                WHERE type = 'M' AND title = '预约规则' AND deleted = 0
                  AND up_id = (SELECT id FROM system.menu_info
                                WHERE up_id = 0 AND type = 'M' AND title = '设置'
                                  AND deleted = 0))
   AND (c.up_id <> (SELECT id FROM system.menu_info
                     WHERE type = 'M' AND title = '预约规则' AND deleted = 0
                       AND up_id = (SELECT id FROM system.menu_info
                                     WHERE up_id = 0 AND type = 'M' AND title = '设置'
                                       AND deleted = 0))
        OR c.sort <> 2);

-- ============ 5) the admin auto-grant (role 1) ==================================

INSERT INTO system.role_menu (role_id, menu_id)
SELECT 1, m.id FROM system.menu_info m
 WHERE m.type = 'M' AND m.title = '预约规则'
   AND m.up_id = (SELECT id FROM system.menu_info
                   WHERE up_id = 0 AND type = 'M' AND title = '设置' AND deleted = 0)
   AND m.deleted = 0
   AND NOT EXISTS (SELECT 1 FROM system.role_menu rm
                    WHERE rm.role_id = 1 AND rm.menu_id = m.id AND rm.deleted = 0);

-- ============ 6) the setval tails (V14 discipline) ==============================

SELECT setval(pg_get_serial_sequence('system.menu_info', 'id'),
              (SELECT MAX(id) FROM system.menu_info));
SELECT setval(pg_get_serial_sequence('system.role_menu', 'id'),
              (SELECT MAX(id) FROM system.role_menu));
