-- V61__us_worklist_menu_title_rename.sql - the US workstation worklist C page title
-- renames 诊断列表 → 诊断 (user ruling 2026-12-02: the menu-name uniformity pass —
-- the worklist page reads 诊断 like its sibling first-level pages). The live
-- shared-DB row was renamed BY HAND on 2026-12-01 right after the V60 icon pass;
-- this migration carries the rename IN THE LEDGER so a fresh install converges to
-- the same title (V58 seeds 诊断列表, V61 renames it — one ledger run, guaranteed
-- order). Guard keys the page's CONTENT identity (type C + component
-- us/worklist/index, the V58 seed contract key — never the shared perms, the V60
-- discipline) AND the OLD title (idempotent: re-running on an already-renamed row
-- is a row-count no-op, the V60 icon-guard discipline). role_menu binds menu ids,
-- never titles — the rename leaves every grant intact.
UPDATE system.menu_info SET title = '诊断', update_time = CURRENT_TIMESTAMP
WHERE type = 'C' AND component = 'us/worklist/index' AND deleted = 0
  AND title = '诊断列表';
