-- V60__patient_archive_menu.sql - the patient-archive governance menu seed
-- (patient-archive-correction-sev, user ruling A 案 2026-12-02): the THREE-LEVEL
-- 数据 → 档案 → 患者档案 tree joins the console beside the 系统/设置 roots. The L1
-- root is the user's taxonomy call (the B-案 渐进 alternative stays recorded in the
-- coordination doc - the V28→V30 promotion contract covers future growth); the L2
-- 档案 group is the V5 pure-directory idiom (path NULL) and the L3 page anchors on
-- its component (the V58 contract key - never an id). Perms: the page carries
-- patient:archive:list (the correction/merge actions ride patient:archive:update on
-- the controller - NO F button nodes, the V58 no-F rule).
-- IDEMPOTENCE: every insert is NOT EXISTS-guarded among LIVE rows by its contract
-- string - re-runs converge (the V28 discipline; comment lines carry NO semicolons -
-- the re-execution test splits statements on semicolons). Proven by
-- PatientArchiveMenuSeedTests.

-- ================= 1) the 数据 root (beside 系统/设置, up_id 0) =================
INSERT INTO system.menu_info (up_id, type, title, perms, path, component, icon, sort)
SELECT 0, 'M', '数据', NULL, NULL, NULL, 'database', 6
 WHERE NOT EXISTS (SELECT 1 FROM system.menu_info
                    WHERE up_id = 0 AND type = 'M' AND title = '数据' AND deleted = 0);

-- ================= 2) the 档案 group (the V5 pure-directory idiom) ==============
INSERT INTO system.menu_info (up_id, type, title, perms, path, component, icon, sort)
SELECT (SELECT id FROM system.menu_info
         WHERE up_id = 0 AND type = 'M' AND title = '数据' AND deleted = 0),
       'M', '档案', NULL, NULL, NULL, 'folder', 1
 WHERE NOT EXISTS (SELECT 1 FROM system.menu_info
                    WHERE type = 'M' AND title = '档案'
                      AND up_id = (SELECT id FROM system.menu_info
                                    WHERE up_id = 0 AND type = 'M' AND title = '数据'
                                    AND deleted = 0)
                      AND deleted = 0);

-- ================= 3) the 患者档案 page (the V58 component key) =================
INSERT INTO system.menu_info (up_id, type, title, perms, path, component, icon, sort)
SELECT (SELECT id FROM system.menu_info
         WHERE type = 'M' AND title = '档案'
           AND up_id = (SELECT id FROM system.menu_info
                         WHERE up_id = 0 AND type = 'M' AND title = '数据' AND deleted = 0)
           AND deleted = 0),
       'C', '患者档案', 'patient:archive:list', 'patients', 'system/patients/index',
       NULL, 1
 WHERE NOT EXISTS (SELECT 1 FROM system.menu_info
                    WHERE type = 'C' AND perms = 'patient:archive:list' AND deleted = 0);

-- ============== 4) the admin auto-grant (role 1, the V28 shape) ================
INSERT INTO system.role_menu (role_id, menu_id)
SELECT 1, m.id FROM system.menu_info m
 WHERE ((m.type = 'M' AND m.title = '数据' AND m.up_id = 0)
        OR (m.type = 'M' AND m.title = '档案'
            AND m.up_id = (SELECT id FROM system.menu_info
                            WHERE up_id = 0 AND type = 'M' AND title = '数据' AND deleted = 0))
        OR (m.type = 'C' AND m.perms = 'patient:archive:list'))
   AND m.deleted = 0
   AND NOT EXISTS (SELECT 1 FROM system.role_menu rm
                    WHERE rm.role_id = 1 AND rm.menu_id = m.id AND rm.deleted = 0);
