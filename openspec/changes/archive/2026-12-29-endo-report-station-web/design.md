# Design — endo-report-station-web

## Context

`pages/us/report` is ~5.2k lines (index 2054 + HistorySideRail 1362 + six components) — the
largest extraction since stage A. The stage-A extraction discipline (batched moves, wrapper
compatibility, boundary tests) is the proven pattern. The backend `endo-report-station-sev`
delivers the ENDO surface; the B-era `reportAvailable` seam already exists on the worklist
config, so the flip is config-only. The 1033 dict rows (backend) and the frontend bridge are
coupled by the coordination Vocabulary clause.

## Goals / Non-Goals

**Goals:**
- One shared report workbench; US routes byte-faithful through it; ENDO mounts by config.
- The 1033 one-level chain completes on the frontend in the same batch as the backend rows.

**Non-Goals:**
- ENDO-specific content (stage D), two-level review UI, US behavior changes, shell-seam changes
  (the B seam suffices).

## Decisions

- **D1 — Extraction shape**: `src/components/station/report/` hosts the workbench: a config
  type (`ReportWorkbenchConfig`) carrying station code, permission tokens, report-status dict
  id + bridge + label resolvers, body headings, labels, the typed API adapter, and an optional
  US extension slot (narrow, like the B extension slots). Components move file-by-file in
  batches with the US page tests run after each batch (the stage-A rule).
- **D2 — Wrapper compatibility**: `pages/us/report/index.tsx` stays the route import surface:
  default export + all named exports tests rely on re-exported from the shared modules. The
  relocated page tests keep the US behavior authority.
- **D3 — 1033 bridge**: `REPORT_STATUS_BRIDGES[1033]` gains the one-level token mapping
  (appending new dict codes per the backend V74 design; dormant audit tokens stay out); the
  fallback labels update in the same commit — the dict rows and bridge cannot deploy apart.
- **D4 — Worklist flip**: `pages/endo/worklist/station.tsx` drops `reportAvailable: false` and
  keeps `reportRoute` (now real) + `reportEnterState` — config-only, no seam change.
- **D5 — Tests**: boundary test extends to `components/station/report/**` + `api/endo-reports`
  (no `us:` tokens); ENDO wrapper/route tests mirror the stage-B pattern; `workstations.test`
  extends; US report suites green at every batch boundary.

## Risks / Trade-offs

- [Extraction drift on the biggest page surface] → batched moves + US page tests after each
  batch; the wrapper-level suites are the drift authority.
- [1033 deploy skew (dict rows vs bridge)] → both land in the same release batch; a missing
  backend row surfaces as a fallback-label chip, never a crash (the B honest-empty behavior).
- [Print/direct-print windowing differences] → the print path moves as-is (byte-faithful);
  ENDO print layout is stage D.

## Migration Plan

Pure frontend additive change + the worklist flip; rollback = revert. Deploy only after the
backend stage-C API is verified (PM dispatch mode).

## Open Questions

(none)
