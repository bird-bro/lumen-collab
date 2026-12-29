# Design: endo-special-content-web

## Context

The shared report workbench (`src/components/station/report/`) is the stage-C extraction
of the US implementation, parameterized by `ReportWorkbenchConfig`. Stage D adds
ENDO-specific faces as config-driven extensions so the US workbench renders unchanged.
The new settings page follows the console grammar (device/room page patterns).

## Goals / Non-Goals

- Goals: tag picker/chips, sketch panel + snapshot upload, pathology drawer/backfill,
  镜号 picker, patient-strip red mark, 部位示意图配置 settings page, API modules.
- Non-Goals: print 版式, backend changes, mock layer (real API only), two-level review UI.

## Decisions

- **D1 — Extension via `ReportWorkbenchConfig.extension`, never forks.** The tag picker,
  sketch panel, pathology drawer, 镜号 picker and red mark all ride the config extension
  slot landed in stage C (`extension: { amendExtension }` — extended additively, not
  modified). With no extension the shared components take their current code paths — the
  US suites stay untouched and green (frontend gate runs both department suites).
- **D2 — Sketch is frontend-composed, backend-archived.** The panel renders live from the
  setting-side base map + per-image tag snapshots; on 完成/打印 the canvas composition
  (base map + numbered dots) uploads to the sketch-snapshot endpoint before submit fires.
  No dot rendering on the backend; the archived snapshot is the print/archive source.
- **D3 — One config fetch for tag context.** The body-map config (base map + tags for the
  order's body part) is fetched once per report open via the setting endpoints
  (`setting:bodymap:list` readable by endo operators — grant ride-along per the seed) and
  cached per report session; the tag picker, chips and sketch panel consume that one fetch.
- **D4 — Pathology drawer is one component, two envelopes.** The same drawer form serves
  诊断中 (full edit) and 签发后 (result section only, 病理回填); the mode is derived from
  report status + perms, mirroring the prototype's drawer mock (抽屉表单定式).
- **D5 — Settings page = console grammar + click-picking.** Body tree left (shared tree
  component), base-map upload via the logo-upload control pattern, tag rows with the
  3-color palette and click-on-image coordinate picking. UI prototype (frontend-design,
  static data, DOM-only) precedes implementation and needs user confirmation.
- **D6 — API layer additive.** `src/api/endo-reports.ts` gains the special-content calls
  (sketch snapshot, scope device, pathology, tag-carrying paste); a new setting-bodymap
  api module follows the existing setting api pattern. No `src/api/` type duplication with
  the US client beyond the established mirror discipline.

## Risks / Trade-offs

- Shared-component edits risk US drift — mitigated by config-gated branches + both-suite
  regression (the coordination gate).
- Canvas composition depends on base-map image loading; a failed load must fail the
  composition visibly rather than submit a stale/partial snapshot.
- Coordinate picking precision on the settings page uses percentage storage — the workbench
  scales dots proportionally, so config-time and render-time sizes may differ.

## Open Questions

None.
