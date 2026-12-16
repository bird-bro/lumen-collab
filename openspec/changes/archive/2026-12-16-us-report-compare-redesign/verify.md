---
verify:
  change: us-report-compare-redesign
  date: 2026-12-16
  overall: PASS
  stacks:
    backend:
      L1: SKIP
      L2: SKIP
      L3: SKIP
    lumen-web:
      L1: PASS
      L2: "7/7"
      L3: PASS
---

# Verification: us-report-compare-redesign

## Stack results

| Stack | Layer | Status | Detail |
|:--|:--|:--|:--|
| backend | L1 build | SKIP | frontend-only change — backend untouched |
| backend | L3 tests | SKIP | frontend-only change |
| lumen-web | L1 build | PASS | `pnpm build`; exit=0; logs/build-lumen-web.log |
| lumen-web | L2 spec | 7/7 | all scenarios IMPLEMENTED (below) |
| lumen-web | L3 tests | PASS | `pnpm test`; exit=0; 44 files / 760 tests passed; logs/test-lumen-web.log |

## Scenario alignment (specs/web-us-station/spec.md — MODIFIED History Compare Side Rail)

| Scenario | Status | Evidence |
|:--|:--|:--|
| Checking history rows enables the compare drawer | IMPLEMENTED | HistorySideRail.tsx:480-487 (picked rows in list order), ReportCompareDrawer.tsx:113-118 (current pinned first + picked concat), :155/:179-183 (panel + header meta), :301 (adaptive title); test us-report-page.test.tsx:764-812 |
| Hiding and restoring report panels | IMPLEMENTED | ReportCompareDrawer.tsx:121-131 (hide with min-one guard + message), :118/:316-327 (restore chips), :163-175 (hide control on non-current panels only — last panel structurally kept); test us-report-page.test.tsx:816-832 |
| Measure sections render per panel | IMPLEMENTED | ReportCompareDrawer.tsx:224-261 (own-skeleton sections band + `1fr 1fr` grid, `data-mv` blank values, no cross-report union — union machinery deleted in the 方案 A rework); test us-report-page.test.tsx:889-932 |
| 贴图 thumbnails preview per panel | IMPLEMENTED | ReportCompareDrawer.tsx:280-290 (image block only when `images.length > 0`, antd Image preview); test us-report-page.test.tsx:953-970 |
| 插入 appends the picked report's prose pair | IMPLEMENTED | index.tsx:754-766 (newline-concat append + scheduleAutosave), ReportCompareDrawer.tsx:204-216 (插入 op on non-current editable panel); test us-report-page.test.tsx:972-983 |
| 替换 overwrites behind confirm | IMPLEMENTED | index.tsx:767-777 (Modal.confirm naming 检查号 + 检查项目, overwrite onOk, cancel no-op); test us-report-page.test.tsx:985-1015 |
| Write-back hides without an editable surface | IMPLEMENTED | ReportCompareDrawer.tsx:204 (`editable && hasWritePair` gate), index.tsx:742 (`editable = status IN_DIAGNOSIS`); test us-report-page.test.tsx:1017-1041 |

## Issues

None. Two walkthrough-driven reworks are already folded into the delta before this verify
(2026-12-15: real stored content carries no measure codes → 方案 A dropped the union
entirely, design decision 5; 2026-12-16: compare as a standalone modal with the selection
popover persisting — user rulings recorded in design.md and tasks groups 5-6).
