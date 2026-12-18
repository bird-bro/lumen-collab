-- V70__critical_value_dict_cleanup.sql - the draft critical-value dictionary catalog is
-- removed after the 2026-12-18 user ruling: critical wording varies with the actual
-- finding and is doctor-entered free text, not an operator-enumerated vocabulary. V69
-- remains in migration history; no dict detail rows were seeded.
DELETE FROM public.dict_catal WHERE id = 1035;

SELECT setval(pg_get_serial_sequence('public.dict_catal', 'id'),
              (SELECT MAX(id) FROM public.dict_catal));
