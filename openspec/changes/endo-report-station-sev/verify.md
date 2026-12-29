---
verify:
  change: endo-report-station-sev
  date: 2026-12-29
  overall: PASS
  stacks:
    backend:
      L1: PASS
      L2: "7/7"
      L3: PASS
---

# Verification: endo-report-station-sev

Overall: **PASS**

## Stack Summary

| Stack | L1 Build | L2 Spec | L3 Tests | Log |
|:--|:--|:--|:--|:--|
| backend | PASS | 7/7 | PASS | `/tmp/endo-c-sev-verify-reactor2.log` (reactor = compile + test) |

L3: full reactor on the FINAL merged content — **1146 tests / 0 failures / 0 errors /
0 skipped, exit 0** (common 4 / core 121 / endo 247 / patient 70 / system 426 / us 278).

## Scenario Alignment

### `specs/endo-report/spec.md` (ADDED, new `endo-report` capability)

| Scenario | Status | Evidence |
|:--|:--|:--|
| Report lifecycle endpoints mirror the US contract | IMPLEMENTED | `EndoReportController.java:69` (`/api/v1/endo/reports`) + `EndoReportTemplateController.java:46`; parity suites in `lumen-sev/lumen-endo/src/test/java/org/birdbro/lumen/endo/report/` (13 classes) |
| Capture pool rides the neutral table | IMPLEMENTED | `EndoCaptureController.java:40` (`/api/v1/endo/captures`); rows land in `endo.exam_capture_file` (live-DB verified); `orderId + uploadId` idempotency covered by parity suites |
| Seed applies to a fresh database and re-runs as a no-op | IMPLEMENTED | `V9__endo_report_menu_seed.sql:14+` (F buttons only — the over-seeded report C page was REMOVED per the US V63 shape, PM ruling 2026-12-29); `EndoReportSeedTests` 6/6 incl. the no-C-page pin |
| One-level chain resolves on the ENDO worklist and report | IMPLEMENTED | system `V74__endo_report_status_one_level.sql:5,16,18,20` (已取消 103309 / 已审核 103306 / 已打印 103307, dormant audit rows untouched); `EndoReportStatusDictTests` 114 lines |
| Fresh endo schema carries the neutral report tables | IMPLEMENTED | endo ledger `V8__report_domain_tables.sql` = canonical `db/kernel/V7__report_domain_tables.sql` content (statement-identical; D11 content-identity with a self-naming header line); `EndoKernelDdlIdentityTests` |
| The us rename preserves rows | IMPLEMENTED | us `V80__report_tables_neutral_rename.sql` (6 RENAMEs); live-DB verified: us schema holds only `exam_*` report tables; US suites green in the reactor |
| Mirrored parity suite passes | IMPLEMENTED | 13 lumen-endo report test classes green in the reactor; `@TableName("exam_report_document")` at `ReportInstance.java:40` is the single SQL source |

### `specs/exam-report/spec.md` (MODIFIED: Capture Staging Pool, Image Paste and Ordering)

| Change | Status | Evidence |
|:--|:--|:--|
| `us_capture_file` → `exam_capture_file` | IMPLEMENTED | V80 rename + the shared `CaptureServiceImpl` writes the neutral name; US capture suites green |
| `us_report_image` → `exam_report_image` | IMPLEMENTED | V80 rename + `ReportImage` mapper; US image suites green |

## Issues

- Manual smoke gate: **user-confirmed 2026-12-29** (report workbench on real backend: capture
  pool, paste/reorder, 1033 chips, print, exit navigation; found and fixed during verification:
  the V9 report-C-page over-seed and the /profile serving split — both folded into this change).
- D11 deviation accepted: the endo V8 copy carries a self-naming header comment (statements
  identical to canonical V7).
- `/profile` file namespace is shared across departments (system logos / us captures / endo
  captures) — the dev proxy narrows to `/profile/captures`; the department-prefixed namespace
  proposal is a follow-up ruling, not a stage-C blocker.

## Notes

- Runtime fixes folded in during verification: V9 seed correction (+ test flips), the
  title-agnostic `EndoMenuSeedTests` (the user's committed V10 renames 诊断列表 → 诊断 —
  titles are never contract), the dev `upload.home` absolute pin.
