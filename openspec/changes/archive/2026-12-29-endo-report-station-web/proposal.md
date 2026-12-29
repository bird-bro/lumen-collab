# Proposal: endo-report-station-web

## Why

Stage C frontend of the `endo-workstation` coordination: the `/endoscopy/report/:orderId`
route must mount the US report workbench behavior, and the 1033 one-level chain must complete
on the frontend in the same batch as the backend dict rows (the coordination Vocabulary
clause). The workbench is ~5.2k lines embedded in `pages/us/report`; copying it would fork the
most behavior-dense surface in the app — it extracts into shared parameterized components the
same way stage A extracted registration/worklist.

## What Changes

- Extract the US report workbench into shared components under
  `src/components/station/report/` — the writing surface (three-段 report body), capture
  float window, staging pool + image paste/reorder panel, history side rail, compare drawer,
  critical-value dialog, template panel, print preview + direct print — parameterized by a
  typed report-workbench config (station code, permission tokens, report-status dict id +
  bridge, body headings 超声所见/超声诊断 vs 内镜所见/内镜诊断, labels, typed API adapter,
  optional US extension slot).
- Reduce `pages/us/report` to thin configured wrappers while preserving route imports, default
  exports, and the named exports tests rely on (the stage-A wrapper discipline).
- Add `src/api/endo-reports.ts` mirroring `src/api/us-reports.ts` against
  `/api/v1/endo/reports|captures|report-templates/**`.
- Add `src/pages/endo/report/` (route wrapper + config): stationCode `endo`, `endo:report:*`
  tokens, 1033 vocabulary, headings 内镜所见 / 内镜诊断, `reportAvailable` flipped to a real
  route (`/endoscopy/report/:orderId` — the stage-B suppression ends), no extension slot.
- ENDO worklist config update: `reportAvailable: true` (default) with the real report route —
  the 诊断 action appears on `/endoscopy/worklist` for the first time.
- 1033 frontend vocabulary: `REPORT_STATUS_BRIDGES[1033]` + the fallback labels update to the
  one-level chain in the same batch as the backend system V74 dict rows.
- Menu wiring: `CONSOLE_ROUTE_BY_COMPONENT` gains `'endo/report/index' → '/endoscopy/report'`;
  router gains the `/endoscopy/report/:orderId` lazy child.
- Tests: US report page suites stay the parity anchors; extraction boundary tests (no US
  literals in shared report components); ENDO wrapper/config/boundary tests mirroring the
  stage-B pattern; workstations route test update.

## Capabilities

### New Capabilities

- `web-report-shell`: the shared, parameterized report workbench components consumed by
  department report route modules.
- `web-endo-report`: the ENDO report route module — config, API client, menu wiring, 1033
  one-level bridge, and the suppression flip.

### Modified Capabilities

(none — the B-era `reportAvailable` seam already covers the flip; US behavior is preserved by
the extraction's wrapper discipline)

## Impact

- **Code**: new `src/components/station/report/**`, `src/api/endo-reports.ts`,
  `src/pages/endo/report/**`; thinning of `src/pages/us/report/*`; small additive edits to
  `src/router.tsx`, `src/routes/menu-paths.ts`, `src/utils/dict-items.ts` (1033 bridge);
  `src/pages/endo/worklist/station.tsx` (reportAvailable flip + route). No shell-seam change.
- **API**: consumes `/api/v1/endo/reports|captures|report-templates/**`; no other transport.
- **Data**: no shared localStorage key changes (ENDO keys carry the `endo-` prefix).
- **Tests**: US report suites relocated/anchored; new ENDO suites; full `pnpm test` + build.

## Affected Stacks

- single-stack: lumen-web

## Depends-On

- coordination `endo-workstation` (stage C); backend `endo-report-station-sev` — dispatches
  only after the backend API is verified (backend-first, PM dispatch mode)

## Scope

- In scope: the report workbench extraction, the ENDO report route + config, the 1033 bridge
  update, menu/router wiring, and tests.
- Out of scope: ENDO-specific report content (body map/tags, pathology/infection, 镜号, print
  layout — stage D), two-level review UI, any US behavior change, backend code.

## Success Criteria

- US report routes render identical behavior through the shared components (page tests pass at
  the wrapper level).
- `/endoscopy/report/:orderId` renders the shared workbench with ENDO config against the real
  backend; the ENDO worklist 诊断 action navigates to it.
- Shared report components contain no `us:report:*`, `/api/v1/us`, or US dict ids.
- `pnpm test` and `pnpm build` exit 0.

## Constraints

- Byte-faithful extraction (the stage-A discipline): no visual redesign, batched moves with
  page tests run after each batch, extension slot narrow.
- No mock layer; unit tests stub API client modules at the seam only.
- No UI prototype round — the workbench visuals are the user-confirmed US surface re-mounted
  with ENDO configuration; user confirms on the real mounted route before archive.
- The 1033 bridge and the backend dict rows land in the same release batch.
