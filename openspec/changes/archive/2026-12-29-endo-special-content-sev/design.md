# Design: endo-special-content-sev

## Context

Stage C landed the neutral report kernel (`exam_report_*` tables, canonical kernel DDL V1–V7)
and the ENDO host surface. Stage D adds the settled ENDO-specific content (prototype v2
`a974eca`, DECISION 02/04/05/07): body-map sketch + lesion tags, pathology/infection record
with independent backfill, endoscope identity (镜号). The setting-side tag/base-map config is
new greenfield in `lumen-system`; the report-side anchors are additive columns on kernel
tables; the pathology record is a new endo-schema table.

## Goals / Non-Goals

- Goals: config CRUD (settings), additive kernel anchors (tag snapshot, sketch URL, scope
  device), sketch snapshot save, scope-device set, pathology record + backfill semantics
  (oplog verb + PDF re-version), menu/perms seeds.
- Non-Goals: print paper layout (separate print proposal — this change only fills the
  print-view sketch seam), frontend rendering, 1033 dict/bridge (landed in stage C),
  two-level review, drink call.

## Decisions

- **D1 — Additive only, overloads for seams.** Kernel tables gain nullable columns
  (`exam_report_document`: `sketch_url`, `scope_device_id`, `scope_device_text`;
  `exam_report_image`: `lesion_tag_name/lesion_tag_color/lesion_coord_x/lesion_coord_y`).
  Paste/unpin gains additive overloads carrying the tag snapshot; the existing US-facing
  signatures and behavior are untouched (house rule: never modify existing public methods).
  US rows ride null; US suite must stay green.
- **D2 — Config lives in the `system` schema; the endo host never reads it.** The frontend
  fetches base-map/tag config from `/api/v1/setting/**` and composes the sketch; tag
  snapshots pass through the paste/save payloads. No cross-schema reads (guardrail 2).
- **D3 — Tag snapshot at paste time, never a live join.** The image row stores
  name/color/coordinates as given at paste/re-select; later setting-side config edits or
  deletes cannot mutate pasted reports (archival stability; EIS live-join is the anti-model
  here).
- **D4 — Sketch snapshot is a document column, not an image row.** One composited snapshot
  per report, archived at submit; `exam_report_document.sketch_url` keeps the print-view
  `ReportPrintReport.sketch` seam (stubbed null since stage C) a one-field fill. Frontend
  synthesizes (canvas) and uploads the URL before submit; the save rides the draft-save
  envelope (IN_DIAGNOSIS + lock owner) and is overwritten on each submit.
- **D5 — 镜号 stores id + display-text snapshot.** `scope_device_id` (org_device, ENDO-type
  filter) + `scope_device_text` (「设备名（型号）」 formatted by the frontend at save) keeps
  signed reports stable against device renames; the order row is never modified (D07 ruling).
- **D6 — Pathology record is endo-schema-only.** `exam_report_pathology` in the `endo`
  ledger is department-specific content, NOT kernel-canonical (US carries no pathology); the
  entity/service live in `lumen-endo` under the `org.birdbro.lumen.endo.report` package.
  Zero physical FKs; 1:1 by unique `report_id`; lazy creation on first save.
- **D7 — Backfill semantics (user ruling 2026-12-29).** Post-sign (COMPLETED/PRINTED) saves
  are restricted to the result section (病理号/病理所见/病理诊断 — other fields refused, not
  silently ignored: a wrong-section write is a validation error); each success stamps one
  PATHOLOGY_BACKFILL oplog row (structured before/after) and appends one PDF version row
  (trigger PATHOLOGY_BACKFILL) through the existing after-commit pipeline (degrade never
  fails the transaction); attribution (operator/time) rides the record for the signing-area
  render.
- **D8 — Closed token vocabularies.** Infection screens + HP store tokens
  (NEGATIVE/POSITIVE/NOT_CHECKED; HP NOT_TESTED for 未做); tag colors store tokens
  BLUE/GREEN/AMBER enforced at the setting CRUD. No dict tables for these closed sets.
- **D9 — Seeds in new migrations.** The 病理信息/病理回填 buttons land as a new endo-ledger
  migration; the setting page seeds as a new system-ledger migration; both follow the V63/V9
  discipline (content-only anchors, re-run as row-count no-ops). Applied migrations are never
  renumbered.

## Risks / Trade-offs

- Kernel canonical DDL changes ripple to both department ledgers (independent version
  numbers, content-identical copies per the kernel-DDL ledger rules) — mechanical but easy
  to get wrong; the copy must land in the same change.
- Backfill re-archive renders the CURRENT print view; until the print proposal adds the
  pathology/sketch paper sections, the new version's PDF content may equal the prior one.
  Accepted: the versioned-chain behavior is established now per the ruling; the renderer
  work lands with the print proposal.
- `ReportPdfArchiveService` gains a post-sign entry point — additive method, sign-time
  pipeline untouched.

## Migration Plan

1. `lumen-core` kernel: next canonical migration (after V7) — additive ALTERs.
2. `lumen-us` ledger: copy of the canonical migration at its next number (after V80).
3. `lumen-endo` ledger: canonical copy + `exam_report_pathology` + button seed at the next
   numbers (after V9). Confirm each ledger's max version at implementation time (撞号 hazard)
   before writing files.
4. `lumen-system` ledger: config tables + setting menu seed at the next numbers (after V74).
Deploy order: `lumen-core` + department hosts together (no mixed core/host).

## Open Questions

None — the one deferred ruling (PDF versioning on backfill) was settled by the user on
2026-12-29: backfill auto-generates a new version.
