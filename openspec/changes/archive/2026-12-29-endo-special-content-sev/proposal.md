# Proposal: endo-special-content-sev

> Stage D (ENDO-specific content) backend half of the `endo-workstation` coordination
> (`openspec/coordination/endo-workstation.md`). Prototype authority: v2 review commit
> `a974eca` (`docs/prototypes/endo-report-workbench.html`), DECISION 02/04/05/07.
> Frontend half: `endo-special-content-web` (separate change, builds against this API).

## Why

Stage C landed the neutral report kernel and the ENDO report workbench, but the
first-release ENDO-specific faces are still absent: body-map sketch with lesion tags,
pathology/infection record with an independent backfill entry, and endoscope identity
(镜号). These are the settled 2026-12-25 rulings (DECISION 02/04/05/07); without them the
ENDO report is a bare US clone. The 1033 one-level bridge already landed in stage C and is
NOT touched here.

## What Changes

- **Body-map & lesion-tag configuration (settings side, `lumen-system`)**: two new
  `system`-schema tables — one base-map row per exam body part (`exam_body_map`, unique
  per body, image upload via the existing file-storage seam) and per-body lesion tags
  (`exam_body_lesion_tag`: name, color token, coordinate, sort). CRUD under
  `/api/v1/setting/**` with a new `setting:bodymap:*` perm family + menu seed, mirroring
  the exam-body pattern. Tag color palette is BLUE/GREEN/AMBER only (red reserved for
  clinical warning).
- **Report kernel additive columns (`lumen-core` canonical DDL + ledger copies)**:
  `exam_report_document` gains `sketch_url` (composited body-map snapshot archived at
  submit), `scope_device_id` + `scope_device_text` (镜号, display-text snapshot in the
  unified 「胃镜1号（EG-2990）」 format); `exam_report_image` gains lesion-tag snapshot
  columns (`lesion_tag_name`/`lesion_tag_color`/`lesion_coord_x`/`lesion_coord_y`,
  nullable — 「不标记」 pastes stay null). All additive; US rows ride null.
- **Paste/unpin carry tag snapshots (`exam-report` kernel)**: additive overloads of the
  image paste/unpin flows persist the lesion-tag snapshot at paste time (改选标签 = update,
  取消贴图 = existing delete). Existing US signatures and behavior unchanged.
- **Sketch snapshot save (`endo-report` host surface)**: endo endpoint to store the
  composited snapshot URL before submit; validated against IN_DIAGNOSIS + lock owner
  (same envelope as draft save). Overwritten on each submit; `ReportPrintReport.sketch`
  (stubbed null in stage C) is filled from the stored URL. The report-side body-map
  rendering itself is the frontend change's scope.
- **镜号 selection (`endo-report` host surface)**: endo endpoint to set/clear the report
  scope device from the device dict (`org_device`, type ENDO); default carries the order's
  registered device; the override affects only this report (registration ownership
  untouched).
- **Pathology & infection record (new `endo-pathology`, `lumen-endo` schema)**: 1:1
  extension row per report — 病理号, 活检部位, 病理所见, 病理诊断, HP (阴性/阳性/未做) and
  the four infection screens 乙肝表面抗原/丙肝抗体/艾滋抗体/梅毒抗体 (each 阴性/阳性/未查).
  Editable during IN_DIAGNOSIS via the 病理信息 drawer; after sign-off the same drawer's
  result section only is editable through the independent 病理回填 entry (COMPLETED/
  PRINTED) — no return-to-diagnosis, no status change.
- **Backfill semantics**: PATHOLOGY_BACKFILL structured operation-log entry (new verb in
  the oplog registry) on post-sign backfill; **backfill re-archives the PDF as a new
  `exam_report_pdf_version` row** (user ruling 2026-12-29) via the existing versioned
  pipeline; 诊断中 drawer saves ride the existing report-edit oplog envelope.
- **Menu/perms seeds**: endo report button seeds gain 病理信息 (`endo:report:pathology`)
  and 病理回填 (`endo:report:backfill`); settings menu gains the body-map config page
  (`setting:bodymap:*`).

## Capabilities

### New Capabilities
- `endo-pathology`: endo-specific pathology/infection record on the report — 1:1 record
  shape, edit-during-diagnosis envelope, post-sign backfill entry semantics
  (PATHOLOGY_BACKFILL oplog + automatic new PDF version), backfill attribution.

### Modified Capabilities
- `exam-setting`: new body base-map and lesion-tag config tables/endpoints/menu+perm seed
  (setting-side ownership, referenced-row delete guards extended to tags/base maps).
- `exam-report`: additive document/image columns (sketch URL, scope device, lesion-tag
  snapshot), tag-carrying paste/unpin additive seams, print view `sketch` fill.
- `endo-report`: endo host surface additions (sketch snapshot save, scope-device set),
  button/perms seed additions for 病理信息/病理回填.
- `us-operation-log`: PATHOLOGY_BACKFILL verb registered in the oplog token list with
  structured field-level detail.

## Impact

- **Modules**: `lumen-system` (2 tables + CRUD + menu seed), `lumen-core` (canonical DDL
  additive columns + entity fields + additive service seams + print-view fill), `lumen-endo`
  (pathology table/entity/service/controller, sketch/scope endpoints, button seed, oplog
  verb call).
- **Migrations**: canonical kernel next `V8`; department ledger copies with independent
  version numbers (us next after V80, endo next after V9); `lumen-system` ledger next
  after V74; per kernel-DDL ledger rules (independent numbering, content-identical copies,
  applied migrations never renumbered).
- **API surface**: new `setting:bodymap:*` endpoints; endo report endpoints extended
  (all under existing `/api/v1/endo/reports/**`); no nginx/topology change.
- **US regression risk**: shared kernel rows/columns are additive; paste/unpin US
  signatures untouched (overloads only); US suite must stay green.
- **Out of scope**: print paper layout (endo print 版式 belongs to the separate print
  proposal; this change only fills the print-view data seams), 1033 dict/bridge (done in
  stage C), frontend rendering (endo-special-content-web), two-level review, drink call,
  anesthesia/bowel-prep/consent.
