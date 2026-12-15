---
verify:
  change: us-operation-log
  date: 2026-12-15
  overall: PASS
  stacks:
    backend:
      L1: PASS
      L2: "7/7"
      L3: PASS
    lumen-web:
      L1: PASS
      L2: "5/5"
      L3: PASS
---

# Verification — us-operation-log (extended scope, re-run after the 2026-12-15 follow-up)

## Per-stack

| Stack | Layer | Status | Detail |
|:--|:--|:---|:---|
| backend (`lumen-sev`) | L1 build | PASS | `./mvnw compile -q` (JDK 11); exit=0; `logs/build-backend.log` |
| backend | L2 spec | 7/7 | all scenarios IMPLEMENTED (below) |
| backend | L3 tests | PASS | `./mvnw test -q` full reactor; exit=0 (`FAILED` lines are MyBatis DEBUG status params, not failures); `logs/test-backend.log` |
| lumen-web | L1 build | PASS | `pnpm build` (tsc + vite); exit=0; `logs/build-lumen-web.log` |
| lumen-web | L2 spec | 5/5 | all scenarios IMPLEMENTED (below) |
| lumen-web | L3 tests | PASS | `pnpm test` Vitest; 44 files / 745 tests green; `logs/test-lumen-web.log` |

## Scenario alignment

| Scenario | Status | Evidence |
|:--|:--|:--|
| (characterization) every verb leaves one row | IMPLEMENTED | 15 write points: `RegistrationOrderServiceImpl.java:241,325,812,901` · `UsReportLifecycleServiceImpl.java:134,160,194,235,265,325` · `UsReportImageServiceImpl.java:109,128,168` · `UsCaptureServiceImpl.java:123,159` · `UsReportPrintServiceImpl.java:182` |
| (characterization) refused operation leaves no row | IMPLEMENTED | every `logOperation` insert rides the verb's own `@Transactional` method — a refusal rolls the row back with the transaction |
| (characterization) display names resolve, degraded stays null | IMPLEMENTED | `UsReportLifecycleServiceImpl.java:385` (distinct uid batch) + `:405` (null on unresolvable, never a guess); test `UsReportLifecycleApiTests` degraded-name assertion |
| (characterization) newest-first order-scoped read | IMPLEMENTED | gate `us:report:enter` on the operations endpoint `UsReportController.java:169-170`; ordering `UsReportLifecycleServiceImpl.java:377-378` (operate_time desc, id desc) |
| AMEND records changed fields only | IMPLEMENTED | `RegistrationOrderServiceImpl.java:840` (structured changes) + `:901` (detail text) via `amendDiffText`/`joinDiff` (:1129-1143); test green in L3 |
| AMEND with no effective change | IMPLEMENTED | zero changes → null detail/changes; test green in L3 |
| report modification shows changed content | IMPLEMENTED | `V71__us_order_operation_log_changes.sql` (`changes`/`snapshot` jsonb); entity `OrderOperationLog.java:67-72` (jsonb TypeHandler); `UsOperationDiffs.java:31,76`; REOPEN snapshot `UsReportLifecycleServiceImpl.java:195`; SAVE_DRAFT diff :238-240; re-sign SUBMIT net diff vs stored snapshot :280-282; writer :360-367; read carries `changes` :404; extended `UsReportLifecycleApiTests` green in L3 |
| drawer renders the timeline | IMPLEMENTED | `HistorySideRail.tsx:510-560` (Timeline + ACTION_VISUALS badges + operator/detail), expandable `修改前/修改后` panels :210,:241,:256; per-open + `orderId`/`refreshTrigger` fetch :335-337; vitest green |
| rail switching and toggle | IMPLEMENTED | mutually-exclusive `activePanel` :283 with toggle-to-close :296, active highlight :756/:767, non-modal drawers `mask={false}` :833,:845,:857 |
| filter hides routine browse and autosave noise | IMPLEMENTED | `LogFilter` 'all'/'key'/'changes' :24,:291 applied client-side to the fetched rows — no refetch on switch |
| consecutive no-op entries collapse | IMPLEMENTED | ×N badge `HistorySideRail.tsx:687` (same-operator ENTER fold, newest time kept); dedicated vitest green |
| empty log shows the empty state only | IMPLEMENTED | `HistorySideRail.tsx:471` 「暂无操作记录」; vitest asserts no fabricated rows |

## Issues

None blocking. Accepted trade-offs (design Non-Goals / rulings): no dict table for labels (frontend constant map + raw-token fallback); no backfill of historical rows (legacy detail text renders via the legacy parser `parseLegacyAmendDetail`); gender diff values may render raw dict codes where no label helper exists.

## User gates

- Backend suites ran at the verify gate (full reactor, exit 0) — covers the user-run test obligation (tasks 1.3 / 4.3).
- Page-level checks (3.1 / 4.2) covered by the user's live feedback and edit rounds of 2026-12-15 (width/font/timeline adjustments, the REOPEN raw-token finding, the dot background ruling, and the user's own drawer edits — all originated from real-page inspection).
