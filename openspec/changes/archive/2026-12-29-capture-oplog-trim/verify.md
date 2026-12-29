---
verify:
  change: capture-oplog-trim
  date: 2026-12-29
  overall: PASS
  stacks:
    backend:
      L1: PASS
      L2: "2/2"
      L3: PASS
---

# Verification: capture-oplog-trim

Overall: **PASS**

## Stack Summary

| Stack | L1 Build | L2 Spec | L3 Tests | Log |
|:--|:--|:--|:--|:--|
| backend | PASS | 2/2 | PASS | `/tmp/oplog-trim-reactor2.log` |

L3: full reactor on the final content — **1148 tests / 0 failures / 0 errors / 0 skipped,
exit 0** (the 1146 stage-C suite + the two new no-stamp pins).

## Scenario Alignment

### `specs/us-operation-log/spec.md` (MODIFIED: Operation recording on lifecycle verbs)

| Scenario | Status | Evidence |
|:--|:--|:--|
| (characterization) every verb leaves one row | IMPLEMENTED | unchanged behavior for the recorded verbs — the stage-C parity suites + lifecycle suites all green in the reactor |
| Staging captures leave no operation row | IMPLEMENTED | the RED→GREEN pin `stagingVerbsLeaveNoOperationRow` in `UsReportCaptureApiTests` + `EndoReportCaptureApiTests` (capture + delete → zero CAPTURE/DELETE_CAPTURE rows, the recorded-verb rows untouched); the stamps removed at `CaptureServiceImpl` (the two `logOperation` call sites + the writer + the field) |

## Issues

(none — the first RED run also corrected the test's own delete-envelope assumption: the house
void-delete answers code 204, pinned identically on both sides)

## Notes

- Kernel-wide ruling: both departments stop stamping the staging verbs (shared
  `CaptureServiceImpl`). PASTE/UNPIN/REORDER keep stamping.
- Existing CAPTURE/DELETE_CAPTURE rows stay (append-only ledger, no rewrite) — historical
  rows remain visible in the 操作记录 drawer.
- User ruling 2026-12-29 given during the stage-C verification walkthrough.
