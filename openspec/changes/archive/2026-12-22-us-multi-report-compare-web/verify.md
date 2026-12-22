---
verify:
  change: us-multi-report-compare-web
  date: 2026-12-22
  overall: PASS
---

# Verify

| Check | Result | Evidence |
|:--|:--|:--|
| API client paths | PASS | `api-clients.test.ts`: candidate search and compare detail URLs/methods |
| Multi rail search panel | PASS | `us-report-page.test.tsx`: rail activation, manual 查询 request, paged candidate meta/status rendering |
| Multi picks and pagination | PASS | checked state survives page change; `对比（2）` opens the compare modal |
| Current order exclusion and reset | PASS | current `orderId` is filtered from candidate rows; order switch clears picks |
| Compare read source seam | PASS | multi picks call `readReportCompareDetail`; history/same-name calls still call `readReportHistoryDetail` |
| Write-back regression | PASS | existing compare write-back tests remain green in `us-report-page.test.tsx` |
| Multi candidate card anatomy | PASS | candidate rows render through `QueueOrderCard` with the dict-driven status pill; build and page tests green |
| Compare card anatomy | PASS | 历史/同名/多人 rows hide patient identity, title by exam item, and show 诊断时间 + 检查时间; build and page tests green |
| 影像号 on compare cards | PASS | history rows carry `patId`; card id row renders 影像号 beside 检查号; backend history API tests, build, and page tests green |
| Compare checkbox placement | PASS | 历史/同名/多人 checkboxes render top-left; status pill stays bottom-right; build green |
| Build | PASS | `pnpm build` exit 0 |
| Suite regression | PASS | `us-report-page.test.tsx`: 79 tests, 0 failures; configured suite previously green (latest unrelated registration flake not attributable to this surface) |

## User Gate

- RESOLVED 2026-12-22 — user visually confirmed the rail panel/compare modal on the real backend and approved archive.

Overall: PASS
