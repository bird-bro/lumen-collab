---
verify:
  change: endo-special-content-web
  date: 2026-12-29
  overall: PASS
  stacks:
    lumen-web:
      L1: PASS
      L2: "14/14"
      L3: PASS
---

# Verification: endo-special-content-web

Overall: **PASS**

## Stack Summary

| Stack | L1 Build | L2 Spec | L3 Tests | Log |
|:--|:--|:--|:--|:--|
| lumen-web | PASS | 14/14 | PASS | `/tmp/pm-web-fix-build.log`, `/tmp/pm-web-fix-vitest.log` |

L1: `cd lumen-web && pnpm build` exit 0 (PM independent re-run on the final worktree state,
after the rework rounds; worker runs corroborate ×4).
L3: `pnpm vitest run` — **871 tests / 870 passed / 1 failed in the PM full-suite run**, the
one failure being `us-registration-page.test.tsx` "MATCHED identity backfills…" — a
**pre-existing load-flake** (400 ms resolve-backfill race under full-suite parallelism; the
file is untouched by this change) that **passes solo 123/123** (`pnpm vitest run
src/test/us-registration-page.test.tsx`). Worker full-suite runs passed 3×. Recorded, not
chased (no stage-D surface involved).
L2: reviewer-style audit (independent agent over the implementation tree) + PM re-verification
of every finding; the one PARTIAL found (backfill drawer locked the result section — MAIN
finding) was fixed in rework 2 with page+component-level typed-and-save assertions.

## Scenario Alignment

### `specs/web-endo-report/spec.md` (MODIFIED Route Module + ADDED 5 requirements) — 11/11

| Scenario | Status | Evidence |
|:--|:--|:--|
| Report route renders shared workbench with ENDO config | IMPLEMENTED | `src/pages/endo/report/station.tsx:18-87` (extension slot `:44-80`); lazy route `src/router.tsx:54,111`; `endo-report-page.test.tsx` |
| No report menu entry exists | IMPLEMENTED | `src/routes/menu-paths.ts:57-61`; test `#registers the report route with no menu entry` |
| Paste with tag shows the chip | IMPLEMENTED | picker `ImagePanel.tsx:87-118` + `lesion-tag-picker.tsx:30-75` (不标记 `:59-72`); snapshot paste `report/index.tsx:804-808`; strip chips + 改选 `:1786-1817`; tests (page + components) |
| US workbench renders unchanged | IMPLEMENTED | `pages/us/report/station.tsx:39-48` omits `specialContent`; gates `index.tsx:557,630,1066,1108,1644,1976,2056,2120`; two-arg paste `:804-808`; component test asserts the US branch; optional ReportApi methods keep `us-report.ts` conformant (`report-contracts.ts:354-359`) |
| Sketch: joined 「2·5」 dots + legend | IMPLEMENTED | `sketch-panel.tsx:15-24,42,61,65-72`; joined-numbering test asserts `胃窦 2·5` |
| No base map renders no sketch | IMPLEMENTED | `index.tsx:1064-1071,1893-1936` (dx-row only when bodyMap); page test `queryByLabelText 部位示意图` absent |
| Submit uploads composed snapshot first | IMPLEMENTED | `sketch-snapshot.ts:21-63`; ordering `index.tsx:1218-1232` (flushAutosave → prepareSketchSnapshot → submit) + print `:1234-1248`; invocationCallOrder test; failure branch blocks + visible error `:1195-1198` with test (rework 2) |
| Diagnosis-window drawer saves full record | IMPLEMENTED | `pathology-drawer.tsx` (540/maskClosable=false/footer, Segmented 三态 + HP 未做); save `index.tsx:1134-1146`; page test |
| Backfill edits only the result section | IMPLEMENTED | rework 2 fix: `diagnosisLocked = mode !== 'edit'` locks screens/HP/活检部位 ONLY (`pathology-drawer.tsx:65,102-125`), result fields stay writable; typed-and-save assertions at page + component levels (the audit's MAIN finding) |
| Picker defaults to registered device | IMPLEMENTED | report-owned options feed `api/endo-reports.ts:497-506`; 「名（型号）」 `station.tsx:68-74`; default `index.tsx:1075`; save-path materialization `:556-570,611-612,630-636` (null/undefined unified per D07); explicit-clear persistence test |
| Positive screen marks patient strip | IMPLEMENTED | POSITIVE-only filter `index.tsx:1094-1099`; red tag `:1753-1764`; presence/absence tests |

### `specs/web-system-console/spec.md` (ADDED: 部位示意图配置 page) — 3/3

| Scenario | Status | Evidence |
|:--|:--|:--|
| Tree selection drives the editor | IMPLEMENTED | `pages/setting/body-map/index.tsx:232-321` (tree, preview, upload/replace, tag table); route `router.tsx:146` + `menu-paths.ts:44`; real `/api/v1/setting/**` only (`api/setting-bodymap.ts`); 移除底图 with confirm + `setting:bodymap:delete` (rework 1); prototype `docs/prototypes/endo-body-map.html` user-confirmed |
| Click sets the tag coordinate | IMPLEMENTED | click→percentage mapping `:107-115` (clamped), re-pick + unset refusal `:119-122`; tests 50%/25% mapping + save |
| Palette offers no red | IMPLEMENTED | `PALETTE ['BLUE','GREEN','AMBER']` `:27-32`, three swatches `:349-371`, refusal→form-field routing `:139-150`; test asserts 红 absent |

## Cross-cutting

- No mock layer: new modules ride `apiRequest/apiMultipartRequest/apiUpload` over `/api/v1`; the `no-dev-mock` structural guard passes.
- Shared-component churn is extension-gated only (ImagePanel optional props; index.tsx +499 gated lines — refactor candidate noted, not a defect).
- Scope-device feed switched to the report-owned options endpoint (no `system:device:*` ride-along), matching the sev seam.
- US department suite green in every run (16 files) — parity gate satisfied.

## Debt / notes carried to archive

- Manual UI verification against the live backend not yet performed (automated evidence only) — the PM integration smoke (`pnpm dev` against the real API) is the user-facing follow-up.
- Pre-existing flake `us-registration-page.test.tsx` (full-suite parallel timing) — recorded; candidate for a timing hardening outside this change.
- `body-map/index.tsx:141-145` routes non-tagName ApiErrors to the tagColor field — accepted v1 fragility (backend refusal vocabulary is closed: uniqueness/palette).
