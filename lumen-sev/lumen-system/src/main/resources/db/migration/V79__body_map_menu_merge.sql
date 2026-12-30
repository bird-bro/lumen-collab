-- V79__body_map_menu_merge.sql - re-home body-map buttons under 检查部位 and
-- retire the standalone page. The list perm must remain a grantable F row after
-- the C page goes away, so non-admin roles can still receive the API gate.
SELECT 1 / CASE WHEN COUNT(*) = 1 THEN 1 ELSE 0 END
  AS exam_body_anchor_guard
  FROM system.menu_info
 WHERE type = 'C' AND component = 'setting/exam-body/index' AND deleted = 0;

INSERT INTO system.menu_info (up_id, type, title, perms, sort)
SELECT c.id, 'F', '示意图配置', 'setting:bodymap:list', 5
  FROM system.menu_info c
 WHERE c.type = 'C' AND c.component = 'setting/exam-body/index'
   AND c.deleted = 0
   AND NOT EXISTS (SELECT 1 FROM system.menu_info f
                    WHERE f.type = 'F' AND f.perms = 'setting:bodymap:list'
                      AND f.deleted = 0);

UPDATE system.menu_info
   SET up_id = (SELECT c.id FROM system.menu_info c
                 WHERE c.type = 'C'
                   AND c.component = 'setting/exam-body/index'
                   AND c.deleted = 0)
 WHERE type = 'F'
   AND perms IN ('setting:bodymap:create', 'setting:bodymap:update',
                 'setting:bodymap:delete')
   AND deleted = 0
   AND up_id <> (SELECT c.id FROM system.menu_info c
                  WHERE c.type = 'C'
                    AND c.component = 'setting/exam-body/index'
                    AND c.deleted = 0);

INSERT INTO system.role_menu (role_id, menu_id)
SELECT 1, f.id
  FROM system.menu_info f
  JOIN system.menu_info c ON c.id = f.up_id
 WHERE f.type = 'F' AND f.perms = 'setting:bodymap:list' AND f.deleted = 0
   AND c.type = 'C' AND c.component = 'setting/exam-body/index'
   AND c.deleted = 0
   AND NOT EXISTS (SELECT 1 FROM system.role_menu rm
                    WHERE rm.role_id = 1 AND rm.menu_id = f.id
                      AND rm.deleted = 0);

DELETE FROM system.role_menu rm
 WHERE EXISTS (SELECT 1 FROM system.menu_info m
                WHERE m.id = rm.menu_id AND m.type = 'C'
                  AND m.component = 'setting/body-map/index'
                  AND m.deleted = 0);

DELETE FROM system.menu_info
 WHERE type = 'C' AND component = 'setting/body-map/index' AND deleted = 0;

SELECT setval(pg_get_serial_sequence('system.menu_info', 'id'),
              (SELECT MAX(id) FROM system.menu_info));
SELECT setval(pg_get_serial_sequence('system.role_menu', 'id'),
              (SELECT MAX(id) FROM system.role_menu));
