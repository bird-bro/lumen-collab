-- V77__body_map_menu_seed.sql - the body-map setting page under the current 设置 chain.
SELECT 1 / CASE WHEN COUNT(*) = 1 THEN 1 ELSE 0 END
  AS settings_anchor_guard
  FROM system.menu_info
 WHERE up_id = 0 AND type = 'M' AND title = '设置' AND deleted = 0;

INSERT INTO system.menu_info (up_id, type, title, perms, path, component, icon, sort)
SELECT (SELECT id FROM system.menu_info
         WHERE up_id = 0 AND type = 'M' AND title = '设置' AND deleted = 0),
       'C', '部位示意图配置', 'setting:bodymap:list', 'body-map',
       'setting/body-map/index', NULL, 5
 WHERE EXISTS (SELECT 1 FROM system.menu_info
                WHERE up_id = 0 AND type = 'M' AND title = '设置' AND deleted = 0)
   AND NOT EXISTS (SELECT 1 FROM system.menu_info
                    WHERE type = 'C' AND perms = 'setting:bodymap:list'
                      AND deleted = 0);

INSERT INTO system.menu_info (up_id, type, title, perms, sort)
SELECT (SELECT id FROM system.menu_info
         WHERE type = 'C' AND perms = 'setting:bodymap:list' AND deleted = 0),
       'F', '上传底图', 'setting:bodymap:update', 1
 WHERE EXISTS (SELECT 1 FROM system.menu_info
                WHERE type = 'C' AND perms = 'setting:bodymap:list' AND deleted = 0)
   AND NOT EXISTS (SELECT 1 FROM system.menu_info
                    WHERE type = 'F' AND perms = 'setting:bodymap:update'
                      AND deleted = 0);

INSERT INTO system.menu_info (up_id, type, title, perms, sort)
SELECT (SELECT id FROM system.menu_info
         WHERE type = 'C' AND perms = 'setting:bodymap:list' AND deleted = 0),
       'F', '新建标签', 'setting:bodymap:create', 2
 WHERE EXISTS (SELECT 1 FROM system.menu_info
                WHERE type = 'C' AND perms = 'setting:bodymap:list' AND deleted = 0)
   AND NOT EXISTS (SELECT 1 FROM system.menu_info
                    WHERE type = 'F' AND perms = 'setting:bodymap:create'
                      AND deleted = 0);

INSERT INTO system.menu_info (up_id, type, title, perms, sort)
SELECT (SELECT id FROM system.menu_info
         WHERE type = 'C' AND perms = 'setting:bodymap:list' AND deleted = 0),
       'F', '编辑标签', 'setting:bodymap:update', 3
 WHERE EXISTS (SELECT 1 FROM system.menu_info
                WHERE type = 'C' AND perms = 'setting:bodymap:list' AND deleted = 0)
   AND NOT EXISTS (SELECT 1 FROM system.menu_info
                    WHERE type = 'F' AND perms = 'setting:bodymap:update'
                      AND deleted = 0);

INSERT INTO system.menu_info (up_id, type, title, perms, sort)
SELECT (SELECT id FROM system.menu_info
         WHERE type = 'C' AND perms = 'setting:bodymap:list' AND deleted = 0),
       'F', '删除标签', 'setting:bodymap:delete', 4
 WHERE EXISTS (SELECT 1 FROM system.menu_info
                WHERE type = 'C' AND perms = 'setting:bodymap:list' AND deleted = 0)
   AND NOT EXISTS (SELECT 1 FROM system.menu_info
                    WHERE type = 'F' AND perms = 'setting:bodymap:delete'
                      AND deleted = 0);

INSERT INTO system.role_menu (role_id, menu_id)
SELECT 1, m.id
  FROM system.menu_info m
 WHERE m.deleted = 0 AND ((m.type = 'C' AND m.perms = 'setting:bodymap:list')
       OR (m.type = 'F' AND m.perms IN ('setting:bodymap:create',
                                        'setting:bodymap:update',
                                        'setting:bodymap:delete')))
   AND NOT EXISTS (SELECT 1 FROM system.role_menu rm
                    WHERE rm.role_id = 1 AND rm.menu_id = m.id
                      AND rm.deleted = 0);

SELECT setval(pg_get_serial_sequence('system.menu_info', 'id'),
              (SELECT MAX(id) FROM system.menu_info));
SELECT setval(pg_get_serial_sequence('system.role_menu', 'id'),
              (SELECT MAX(id) FROM system.role_menu));
