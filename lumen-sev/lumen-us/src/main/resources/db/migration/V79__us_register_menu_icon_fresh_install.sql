-- V79__us_register_menu_icon_fresh_install.sql - the fresh-install 登记 icon twin.
-- The guarded UPDATE keys the page's CONTENT identity, never the shared list perm.
-- The guard is NULL-safe and re-runs as a row-count no-op after the row is patched.
-- Cross-schema UPDATE rights are the existing V3 production grant block.
UPDATE system.menu_info SET icon = 'register', update_time = CURRENT_TIMESTAMP
WHERE type = 'C' AND component = 'us/registration/index' AND deleted = 0
  AND (icon IS NULL OR icon <> 'register');
