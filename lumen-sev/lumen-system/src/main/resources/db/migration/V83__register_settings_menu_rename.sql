-- V80__register_settings_menu_rename.sql - the slot page grows the 报告划分 column
-- (V79), so the 放号设置 title narrows the page below its content - rename to
-- 登记设置 (report-partition-sev task 2.4). By-perms locate + converge-in-one-
-- statement idempotency (the V62 discipline: fresh-replay and legacy ledgers alike)
UPDATE system.menu_info
   SET title = '登记设置',
       update_time = CURRENT_TIMESTAMP
 WHERE type = 'C'
   AND perms = 'setting:slot:list'
   AND deleted = 0
   AND title <> '登记设置';
