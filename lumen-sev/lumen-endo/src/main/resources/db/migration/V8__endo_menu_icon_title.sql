-- V8__endo_menu_icon_title.sql - the ENDO workstation menu polish (user ask 2026-12-29):
-- 登记 gains the RCP register glyph and the worklist C page is renamed 诊断列表 → 诊断
-- with the US 诊断 sibling glyph. Fresh installs converge after V7 in ledger order.
-- Guards key CONTENT identity (component), never the shared list permission or titles.
UPDATE system.menu_info SET icon = 'register', update_time = CURRENT_TIMESTAMP
WHERE type = 'C' AND component = 'endo/registration/index' AND deleted = 0
  AND (icon IS NULL OR icon <> 'register');

UPDATE system.menu_info
   SET title = '诊断', icon = 'worklist', update_time = CURRENT_TIMESTAMP
WHERE type = 'C' AND component = 'endo/worklist/index' AND deleted = 0
  AND (icon IS NULL OR icon <> 'worklist' OR title <> '诊断');
