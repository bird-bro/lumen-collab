-- V9__endo_report_menu_seed.sql - the ENDO report page and action family.
-- Content-only anchors bind to the seeded workstation and diagnosis page; no explicit
-- menu ids and never the shared list permission. Every statement re-runs as a no-op.
-- The workstation anchor guard fails loudly if the stage-B bootstrap is missing.
-- Comment lines carry no semicolons per the seed replay rule.

SELECT 1 / CASE WHEN COUNT(*) = 1 THEN 1 ELSE 0 END
  AS endo_workstation_anchor_guard
  FROM system.menu_info
 WHERE up_id = 0 AND type = 'W' AND title = '内镜工作站' AND deleted = 0;

INSERT INTO system.menu_info (up_id, type, title, perms, path, component, icon, sort)
SELECT (SELECT id FROM system.menu_info
         WHERE up_id = 0 AND type = 'W' AND title = '内镜工作站' AND deleted = 0),
       'C', '报告', 'endo:report:enter', 'report', 'endo/report/index', NULL, 3
 WHERE EXISTS (SELECT 1 FROM system.menu_info
                WHERE up_id = 0 AND type = 'W' AND title = '内镜工作站' AND deleted = 0)
   AND NOT EXISTS (SELECT 1 FROM system.menu_info
                    WHERE type = 'C' AND component = 'endo/report/index' AND deleted = 0);

INSERT INTO system.menu_info (up_id, type, title, perms, path, component, icon, sort)
SELECT (SELECT id FROM system.menu_info
         WHERE type = 'C' AND component = 'endo/worklist/index' AND deleted = 0),
       'F', '进入报告', 'endo:report:enter', NULL, NULL, NULL, 1
 WHERE EXISTS (SELECT 1 FROM system.menu_info
                WHERE type = 'C' AND component = 'endo/worklist/index' AND deleted = 0)
   AND NOT EXISTS (SELECT 1 FROM system.menu_info
                    WHERE type = 'F' AND perms = 'endo:report:enter' AND deleted = 0);

INSERT INTO system.menu_info (up_id, type, title, perms, path, component, icon, sort)
SELECT (SELECT id FROM system.menu_info
         WHERE type = 'C' AND component = 'endo/worklist/index' AND deleted = 0),
       'F', '保存草稿', 'endo:report:draft', NULL, NULL, NULL, 2
 WHERE EXISTS (SELECT 1 FROM system.menu_info
                WHERE type = 'C' AND component = 'endo/worklist/index' AND deleted = 0)
   AND NOT EXISTS (SELECT 1 FROM system.menu_info
                    WHERE type = 'F' AND perms = 'endo:report:draft' AND deleted = 0);

INSERT INTO system.menu_info (up_id, type, title, perms, path, component, icon, sort)
SELECT (SELECT id FROM system.menu_info
         WHERE type = 'C' AND component = 'endo/worklist/index' AND deleted = 0),
       'F', '提交报告', 'endo:report:submit', NULL, NULL, NULL, 3
 WHERE EXISTS (SELECT 1 FROM system.menu_info
                WHERE type = 'C' AND component = 'endo/worklist/index' AND deleted = 0)
   AND NOT EXISTS (SELECT 1 FROM system.menu_info
                    WHERE type = 'F' AND perms = 'endo:report:submit' AND deleted = 0);

INSERT INTO system.menu_info (up_id, type, title, perms, path, component, icon, sort)
SELECT (SELECT id FROM system.menu_info
         WHERE type = 'C' AND component = 'endo/worklist/index' AND deleted = 0),
       'F', '放弃报告', 'endo:report:abandon', NULL, NULL, NULL, 4
 WHERE EXISTS (SELECT 1 FROM system.menu_info
                WHERE type = 'C' AND component = 'endo/worklist/index' AND deleted = 0)
   AND NOT EXISTS (SELECT 1 FROM system.menu_info
                    WHERE type = 'F' AND perms = 'endo:report:abandon' AND deleted = 0);

INSERT INTO system.menu_info (up_id, type, title, perms, path, component, icon, sort)
SELECT (SELECT id FROM system.menu_info
         WHERE type = 'C' AND component = 'endo/worklist/index' AND deleted = 0),
       'F', '采图', 'endo:report:capture', NULL, NULL, NULL, 5
 WHERE EXISTS (SELECT 1 FROM system.menu_info
                WHERE type = 'C' AND component = 'endo/worklist/index' AND deleted = 0)
   AND NOT EXISTS (SELECT 1 FROM system.menu_info
                    WHERE type = 'F' AND perms = 'endo:report:capture' AND deleted = 0);

INSERT INTO system.menu_info (up_id, type, title, perms, path, component, icon, sort)
SELECT (SELECT id FROM system.menu_info
         WHERE type = 'C' AND component = 'endo/worklist/index' AND deleted = 0),
       'F', '贴图', 'endo:report:paste', NULL, NULL, NULL, 6
 WHERE EXISTS (SELECT 1 FROM system.menu_info
                WHERE type = 'C' AND component = 'endo/worklist/index' AND deleted = 0)
   AND NOT EXISTS (SELECT 1 FROM system.menu_info
                    WHERE type = 'F' AND perms = 'endo:report:paste' AND deleted = 0);

INSERT INTO system.menu_info (up_id, type, title, perms, path, component, icon, sort)
SELECT (SELECT id FROM system.menu_info
         WHERE type = 'C' AND component = 'endo/worklist/index' AND deleted = 0),
       'F', '图片排序', 'endo:report:order', NULL, NULL, NULL, 7
 WHERE EXISTS (SELECT 1 FROM system.menu_info
                WHERE type = 'C' AND component = 'endo/worklist/index' AND deleted = 0)
   AND NOT EXISTS (SELECT 1 FROM system.menu_info
                    WHERE type = 'F' AND perms = 'endo:report:order' AND deleted = 0);

INSERT INTO system.menu_info (up_id, type, title, perms, path, component, icon, sort)
SELECT (SELECT id FROM system.menu_info
         WHERE type = 'C' AND component = 'endo/worklist/index' AND deleted = 0),
       'F', '历史对比', 'endo:report:history', NULL, NULL, NULL, 8
 WHERE EXISTS (SELECT 1 FROM system.menu_info
                WHERE type = 'C' AND component = 'endo/worklist/index' AND deleted = 0)
   AND NOT EXISTS (SELECT 1 FROM system.menu_info
                    WHERE type = 'F' AND perms = 'endo:report:history' AND deleted = 0);

INSERT INTO system.role_menu (role_id, menu_id)
SELECT DISTINCT rm.role_id,
       (SELECT id FROM system.menu_info
         WHERE type = 'C' AND component = 'endo/report/index' AND deleted = 0)
  FROM system.role_menu rm
  JOIN system.menu_info m ON m.id = rm.menu_id
 WHERE m.type = 'C' AND m.component = 'endo/worklist/index'
   AND m.deleted = 0 AND rm.deleted = 0
   AND EXISTS (SELECT 1 FROM system.menu_info
                WHERE type = 'C' AND component = 'endo/report/index' AND deleted = 0)
   AND NOT EXISTS (SELECT 1 FROM system.role_menu rm2
                    WHERE rm2.role_id = rm.role_id
                      AND rm2.menu_id = (SELECT id FROM system.menu_info
                                          WHERE type = 'C'
                                            AND component = 'endo/report/index'
                                            AND deleted = 0)
                      AND rm2.deleted = 0);

INSERT INTO system.role_menu (role_id, menu_id)
SELECT 1, m.id FROM system.menu_info m
 WHERE m.deleted = 0
   AND ((m.type = 'W' AND m.title = '内镜工作站' AND m.up_id = 0)
        OR m.type = 'C' AND m.component = 'endo/report/index'
        OR m.type = 'F' AND m.perms LIKE 'endo:report:%')
   AND NOT EXISTS (SELECT 1 FROM system.role_menu rm
                    WHERE rm.role_id = 1 AND rm.menu_id = m.id AND rm.deleted = 0);

SELECT setval(pg_get_serial_sequence('system.menu_info', 'id'),
              (SELECT MAX(id) FROM system.menu_info));
SELECT setval(pg_get_serial_sequence('system.role_menu', 'id'),
              (SELECT MAX(id) FROM system.role_menu));
