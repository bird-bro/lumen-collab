-- V67__us_report_release_completed_locks.sql - the stale signed-report lock sweep
-- (user ruling 2026-12-08, the RCP-aligned status-keyed lock: a COMPLETED report is
-- signed, never "being written" - the enter-lock pair must not survive the sign
-- landing). The submit path releases the pair going forward (the lifecycle's
-- releaseOnSubmit); this migration sweeps the EXISTING signed rows whose pair was
-- written before the release existed (a stale pair answers another doctor's enter
-- with the lock-conflict mask on a report nobody is editing). The pair is
-- regenerable state (the enter re-grabs), never data loss. PRINTED carries no
-- enter flow yet (the print family is a separate proposal) and stays untouched.
--
-- House DDL rules honored: COMMENT LINES CARRY NO SEMICOLONS (the V36 house lesson).
UPDATE us_report SET lock_owner_uid = NULL, lock_at = NULL
WHERE status = 'COMPLETED' AND lock_owner_uid IS NOT NULL AND deleted = 0;
