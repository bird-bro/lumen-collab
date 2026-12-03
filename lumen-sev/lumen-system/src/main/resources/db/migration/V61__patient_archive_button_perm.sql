-- V61__patient_archive_button_perm.sql - the patient-archive correction button
-- perm seed (patient-archive-page-sync, user review 2026-12-03): the
-- correction-sev design gated the write endpoints on patient:archive:update
-- (design D2) while its no-F non-goal left that perm UNGRANTABLE - no menu row
-- carried it and lumen keeps the explicit role_menu model with no wildcard admin
-- (the V15 header ruling) - so the 修正档案 button stayed invisible to every role
-- and the PUT answered A0301. This seed closes the deadlock the V15 way: ONE F
-- button node under the 患者档案 page + the role-1 auto-grant.
-- IDEMPOTENCE: every insert is NOT EXISTS-guarded among LIVE rows by its contract
-- string - re-runs converge (the V28 discipline; comment lines carry NO
-- semicolons - the re-execution test splits statements on semicolons). Proven by
-- PatientArchiveButtonPermSeedTests.

-- 1) the 修正档案 button node (type F = leaf action node - path/component/icon
--    stay NULL, the perms string is the payload; the V15 F-node idiom). Anchored
--    on the page PERMS contract, never an id (the V60 anchor discipline)
INSERT INTO system.menu_info (up_id, type, title, perms, sort)
SELECT (SELECT id FROM system.menu_info
         WHERE type = 'C' AND perms = 'patient:archive:list' AND deleted = 0),
       'F', '修正档案', 'patient:archive:update', 1
 WHERE NOT EXISTS (SELECT 1 FROM system.menu_info
                    WHERE type = 'F' AND perms = 'patient:archive:update' AND deleted = 0);

-- 2) the admin auto-grant (role 1, the V28 statement shape) - an ungranted button
--    would be invisible to the super administrator too (the V15 header ruling)
INSERT INTO system.role_menu (role_id, menu_id)
SELECT 1, m.id FROM system.menu_info m
 WHERE m.type = 'F' AND m.perms = 'patient:archive:update' AND m.deleted = 0
   AND NOT EXISTS (SELECT 1 FROM system.role_menu rm
                    WHERE rm.role_id = 1 AND rm.menu_id = m.id AND rm.deleted = 0);
