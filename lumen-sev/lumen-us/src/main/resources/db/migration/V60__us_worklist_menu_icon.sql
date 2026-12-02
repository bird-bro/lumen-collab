-- V60__us_worklist_menu_icon.sql - the US workstation 诊断 page icon UPDATE (user ask
-- 2026-12-01, the lumen-system V58__register_menu_icon.sql 登记 sibling): the frontend
-- rail maps icon 'worklist' (BasicLayout MENU_ICON_BY_NAME -> DiagnosisIcon, the EIS
-- icon-zhenduan stethoscope port), so the V58-seeded 诊断 C page row gains its icon
-- here. The update rides the SAME us ledger as the V58 seed - on a fresh install the
-- icon lands in the same ledger run right after the page insert (guaranteed ledger
-- order, no cross-ledger boot-order race). Guard keys the page's CONTENT identity component
-- us/worklist/index (the V58 seed's own contract key): NEVER the shared perms (both
-- US C pages ride us:order:list - a perms-keyed guard would patch the 登记 page too)
-- and never the title (the live shared-DB row was renamed 诊断列表 to 诊断 after the
-- seed ran, 2026-12-01). The icon guard is NULL-safe (icon <> alone silently skips
-- NULL rows): re-running on an already-patched row is a row-count no-op. The
-- cross-schema UPDATE right is the V3 PRODUCTION GRANT NOTE block (documentation-only,
-- decision 7).

UPDATE system.menu_info SET icon = 'worklist', update_time = CURRENT_TIMESTAMP
WHERE type = 'C' AND component = 'us/worklist/index' AND deleted = 0
  AND (icon IS NULL OR icon <> 'worklist');
