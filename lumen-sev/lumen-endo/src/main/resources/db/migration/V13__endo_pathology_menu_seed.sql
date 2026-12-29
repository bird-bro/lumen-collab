-- V12__endo_pathology_menu_seed.sql - stage-D report buttons under the V9 worklist
-- family. Content-only anchors, admin carry-over and setval tails re-run as no-ops.
SELECT 1 / CASE WHEN COUNT(*) = 1 THEN 1 ELSE 0 END
  AS endo_workstation_anchor_guard
  FROM system.menu_info
 WHERE up_id = 0 AND type = 'W' AND title = '内镜工作站' AND deleted = 0;

INSERT INTO system.menu_info (up_id, type, title, perms, path, component, icon, sort)
SELECT (SELECT id FROM system.menu_info
         WHERE type = 'C' AND component = 'endo/worklist/index' AND deleted = 0),
       'F', '病理信息', 'endo:report:pathology', NULL, NULL, NULL, 9
 WHERE EXISTS (SELECT 1 FROM system.menu_info
                WHERE type = 'C' AND component = 'endo/worklist/index' AND deleted = 0)
   AND NOT EXISTS (SELECT 1 FROM system.menu_info
                    WHERE type = 'F' AND perms = 'endo:report:pathology'
                      AND deleted = 0);

INSERT INTO system.menu_info (up_id, type, title, perms, path, component, icon, sort)
SELECT (SELECT id FROM system.menu_info
         WHERE type = 'C' AND component = 'endo/worklist/index' AND deleted = 0),
       'F', '病理回填', 'endo:report:backfill', NULL, NULL, NULL, 10
 WHERE EXISTS (SELECT 1 FROM system.menu_info
                WHERE type = 'C' AND component = 'endo/worklist/index' AND deleted = 0)
   AND NOT EXISTS (SELECT 1 FROM system.menu_info
                    WHERE type = 'F' AND perms = 'endo:report:backfill'
                      AND deleted = 0);

INSERT INTO system.role_menu (role_id, menu_id)
SELECT 1, m.id
  FROM system.menu_info m
 WHERE m.type = 'F' AND m.perms IN ('endo:report:pathology',
                                    'endo:report:backfill')
   AND m.deleted = 0
   AND NOT EXISTS (SELECT 1 FROM system.role_menu rm
                    WHERE rm.role_id = 1 AND rm.menu_id = m.id
                      AND rm.deleted = 0);

SELECT setval(pg_get_serial_sequence('system.menu_info', 'id'),
              (SELECT MAX(id) FROM system.menu_info));
SELECT setval(pg_get_serial_sequence('system.role_menu', 'id'),
              (SELECT MAX(id) FROM system.role_menu));
