-- us-wide-band-collapse-web follow-up (user ask 2026-12-01): the US 登记 promoted
-- C leaf renders the EIS dengji pen-form glyph — the frontend map keys 'register'
-- (BasicLayout MENU_ICON_BY_NAME → RegistrationFormIcon). The seed UPDATE claimed
-- by the V53-era code comment never landed in any migration, so the row still
-- carries NULL and the rail falls back to the radar glyph. Idempotent: re-running
-- on an already-patched row is a no-op.
UPDATE system.menu_info SET icon = 'register', update_time = CURRENT_TIMESTAMP
WHERE id = 97 AND perms = 'us:order:list' AND (icon IS NULL OR icon <> 'register');
