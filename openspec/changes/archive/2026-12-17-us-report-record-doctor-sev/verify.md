# Verification: us-report-record-doctor-sev

## Evidence

- Backend targeted Maven run (JDK 11, `lumen-us` + upstream reactor): exit 0.
- Surefire total: 76 tests, 0 failures, 0 errors, 0 skipped.
- Per-suite: RecordDoctor 5/0/0; Lifecycle 21/0/0; Image 19/0/0; Print 11/0/0;
  PrintSchema 11/0/0; Schema 7/0/0; SystemUserFallback 2/0/0.
- Real-backend browser pass (user confirmed 2026-12-17): the endpoint family works against the
  running backend.

## Gate

PASS
