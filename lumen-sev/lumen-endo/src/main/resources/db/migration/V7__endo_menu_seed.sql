-- V7__endo_menu_seed.sql - the ENDO workstation menu bootstrap. Content-only anchors;
-- system tables are qualified explicitly; every statement re-runs as a row-count no-op.
-- The workstation W node is required, and this guard fails loudly if it is missing.
-- Comment lines intentionally carry no closing-parenthesis-plus-semicolon sequence.

SELECT 1 / CASE WHEN COUNT(*) = 1 THEN 1 ELSE 0 END
  AS endo_workstation_anchor_guard
  FROM system.menu_info
 WHERE up_id = 0 AND type = 'W' AND title = '内镜工作站' AND deleted = 0;

INSERT INTO system.menu_info (up_id, type, title, perms, path, component, icon, sort)
SELECT (SELECT id FROM system.menu_info
         WHERE up_id = 0 AND type = 'W' AND title = '内镜工作站' AND deleted = 0),
       'C', '登记', 'endo:order:list', 'registration', 'endo/registration/index', NULL, 1
 WHERE EXISTS (SELECT 1 FROM system.menu_info
                WHERE up_id = 0 AND type = 'W' AND title = '内镜工作站' AND deleted = 0)
   AND NOT EXISTS (SELECT 1 FROM system.menu_info
                    WHERE up_id = (SELECT id FROM system.menu_info
                                    WHERE up_id = 0 AND type = 'W'
                                      AND title = '内镜工作站' AND deleted = 0)
                      AND type = 'C' AND component = 'endo/registration/index'
                      AND deleted = 0);

INSERT INTO system.menu_info (up_id, type, title, perms, path, component, icon, sort)
SELECT (SELECT id FROM system.menu_info
         WHERE up_id = 0 AND type = 'W' AND title = '内镜工作站' AND deleted = 0),
       'C', '诊断列表', 'endo:order:list', 'worklist', 'endo/worklist/index', NULL, 2
 WHERE EXISTS (SELECT 1 FROM system.menu_info
                WHERE up_id = 0 AND type = 'W' AND title = '内镜工作站' AND deleted = 0)
   AND NOT EXISTS (SELECT 1 FROM system.menu_info
                    WHERE up_id = (SELECT id FROM system.menu_info
                                    WHERE up_id = 0 AND type = 'W'
                                      AND title = '内镜工作站' AND deleted = 0)
                      AND type = 'C' AND component = 'endo/worklist/index'
                      AND deleted = 0);

INSERT INTO system.menu_info (up_id, type, title, perms, path, component, icon, sort)
SELECT (SELECT id FROM system.menu_info
         WHERE type = 'C' AND component = 'endo/registration/index' AND deleted = 0),
       'F', '新建', 'endo:order:create', NULL, NULL, NULL, 1
 WHERE EXISTS (SELECT 1 FROM system.menu_info
                WHERE type = 'C' AND component = 'endo/registration/index'
                  AND deleted = 0)
   AND NOT EXISTS (SELECT 1 FROM system.menu_info
                    WHERE type = 'F' AND perms = 'endo:order:create' AND deleted = 0);

INSERT INTO system.menu_info (up_id, type, title, perms, path, component, icon, sort)
SELECT (SELECT id FROM system.menu_info
         WHERE type = 'C' AND component = 'endo/registration/index' AND deleted = 0),
       'F', '登记', 'endo:order:update', NULL, NULL, NULL, 2
 WHERE EXISTS (SELECT 1 FROM system.menu_info
                WHERE type = 'C' AND component = 'endo/registration/index'
                  AND deleted = 0)
   AND NOT EXISTS (SELECT 1 FROM system.menu_info
                    WHERE type = 'F' AND perms = 'endo:order:update' AND deleted = 0);

INSERT INTO system.menu_info (up_id, type, title, perms, path, component, icon, sort)
SELECT (SELECT id FROM system.menu_info
         WHERE type = 'C' AND component = 'endo/registration/index' AND deleted = 0),
       'F', '取消', 'endo:order:cancel', NULL, NULL, NULL, 3
 WHERE EXISTS (SELECT 1 FROM system.menu_info
                WHERE type = 'C' AND component = 'endo/registration/index'
                  AND deleted = 0)
   AND NOT EXISTS (SELECT 1 FROM system.menu_info
                    WHERE type = 'F' AND perms = 'endo:order:cancel' AND deleted = 0);

INSERT INTO system.role_menu (role_id, menu_id)
SELECT DISTINCT rm.role_id,
       (SELECT id FROM system.menu_info
         WHERE up_id = 0 AND type = 'W' AND title = '内镜工作站' AND deleted = 0)
  FROM system.role_menu rm
  JOIN system.menu_info m ON m.id = rm.menu_id
 WHERE m.type IN ('C', 'F')
   AND (m.component IN ('endo/registration/index', 'endo/worklist/index')
        OR m.perms IN ('endo:order:create', 'endo:order:update', 'endo:order:cancel'))
   AND m.deleted = 0 AND rm.deleted = 0
   AND EXISTS (SELECT 1 FROM system.menu_info
                WHERE up_id = 0 AND type = 'W' AND title = '内镜工作站' AND deleted = 0)
   AND NOT EXISTS (SELECT 1 FROM system.role_menu rm2
                    WHERE rm2.role_id = rm.role_id
                      AND rm2.menu_id = (SELECT id FROM system.menu_info
                                          WHERE up_id = 0 AND type = 'W'
                                            AND title = '内镜工作站' AND deleted = 0)
                      AND rm2.deleted = 0);

INSERT INTO system.role_menu (role_id, menu_id)
SELECT 1, m.id FROM system.menu_info m
 WHERE m.deleted = 0
   AND ((m.type = 'W' AND m.title = '内镜工作站' AND m.up_id = 0)
        OR m.component IN ('endo/registration/index', 'endo/worklist/index')
        OR m.perms IN ('endo:order:create', 'endo:order:update', 'endo:order:cancel'))
   AND NOT EXISTS (SELECT 1 FROM system.role_menu rm
                    WHERE rm.role_id = 1 AND rm.menu_id = m.id AND rm.deleted = 0);

SELECT setval(pg_get_serial_sequence('system.menu_info', 'id'),
              (SELECT MAX(id) FROM system.menu_info));
SELECT setval(pg_get_serial_sequence('system.role_menu', 'id'),
              (SELECT MAX(id) FROM system.role_menu));
