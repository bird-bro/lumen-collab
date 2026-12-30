# endo-report Specification

<!-- synced from: endo-report-station-sev 2026-12-29 -->

## Purpose
The ENDO department's report station surface: the `lumen-endo` host's report workbench API —
the `/api/v1/endo` report lifecycle, capture staging pool, and report-template endpoints
behind the `endo:report:*` permission family, the department-neutral report-table ledger
(canonical kernel DDL V7 + the us-side renames), the report menu seed (F buttons under the
诊断 worklist page, the US V63 shape), and the 1033 one-level report-status vocabulary.
Behavior parity with the US report station is the substitution contract.

## Requirements

### Requirement: ENDO Report Host Surface

The `lumen-endo` host SHALL expose the report workbench surface mirroring the US trio 1:1 —
report lifecycle/content/history/compare/critical-value/print under `/api/v1/endo/reports/**`,
the capture staging pool under `/api/v1/endo/captures`, and the report-template surface under
`/api/v1/endo/report-templates/**` — as thin controllers delegating to the `lumen-core` report
services (the sunk domain), gated behind the `endo:report:*` permission family (the
`us:report:*` family substituted 1:1: enter/draft/submit/abandon/paste/capture/history/order
and the remaining US family tokens). The host carries the config twins (PDF renderer sidecar
target, capture transport ceilings, the pdf-archive async executor wiring).

#### Scenario: Report lifecycle endpoints mirror the US contract

- **WHEN** a client with the matching `endo:report:*` permission calls the enter / draft /
  submit / abandon endpoints under `/api/v1/endo/reports/{orderId}/**`
- **THEN** the kernel report lifecycle behaves identically to the US station (lock ownership,
  token transitions, refusal contracts), with only the path and permission substitution

#### Scenario: Capture pool rides the neutral table

- **WHEN** a capture is uploaded, listed, or deleted under `/api/v1/endo/captures`
- **THEN** the staging rows live in the `endo` schema's `exam_capture_file` table and the
  idempotent `orderId + uploadId` retry contract holds

### Requirement: Report Menu and Perms Seed

The `endo` ledger SHALL carry `V9__endo_report_menu_seed.sql` (the
`V63__us_report_perms_seed` discipline): the F buttons for the `endo:report:*` action family
under the seeded 诊断 worklist C page — NO report C page exists (the US V63 shape: the report
opens ONLY via the worklist 诊断 action with an orderId), grant carry-over, admin auto-grant,
and setval tails — content-only anchors (type/component/perms, never ids, never the shared
list perm), explicit `system.` qualification, every statement re-runs as a row-count no-op.
The stage-D special-content buttons — 病理信息 (`endo:report:pathology`) and 病理回填
(`endo:report:backfill`) — SHALL join the same family as a NEW ledger migration (V9 is
applied and never renumbered), following the identical discipline; the sketch/scope/tag
writes ride the existing report family tokens (no separate buttons).

#### Scenario: Seed applies to a fresh database and re-runs as a no-op

- **WHEN** the `endo` ledger migrates a fresh database and then re-runs the same migration
- **THEN** the report page and action buttons exist exactly once under the ENDO menu chain
  with their perms, role 1 holds the whole chain, and the second run inserts nothing

#### Scenario: Special-content buttons seed in their own migration

- **WHEN** the stage-D button migration applies after V9 on a fresh or migrated database
- **THEN** 病理信息 and 病理回填 buttons exist exactly once under the report family with
  their perms, role 1 gains them via the carry-over discipline, and re-running inserts
  nothing

### Requirement: 1033 One-Level Vocabulary

The 内镜报告状态 dict (1033) SHALL carry the complete one-level chain 待诊断 → 诊断中 →
已审核 → 已打印 → 已取消 (the coordination Vocabulary ruling; the signed state keeps the
label 已审核), adjusted by a system-ledger migration that keeps the dormant two-level audit
rows (待初审/待终审/审核中/已拒绝) dormant — no deletion, no enablement. The frontend
`REPORT_STATUS_BRIDGES[1033]` update lands in the same release batch (`endo-report-station-web`).

#### Scenario: One-level chain resolves on the ENDO worklist and report

- **WHEN** the ENDO worklist chips or the report surface resolve report statuses through 1033
- **THEN** every one-level status token maps to a live 1033 row and no two-level audit row is
  enabled or repurposed

### Requirement: Neutral Report Ledger

The six report tables SHALL be department-neutral: the canonical kernel DDL gains V7 (the six
tables — `exam_report_document`, `exam_capture_file`, `exam_report_critical_value`,
`exam_report_image`, `exam_report_pdf_version`, `exam_report_print_log` — distilled to the
current us shapes), the endo ledger copies canonical V7's CONTENT at its next free version
(V8 — the canonical dir and each department ledger are independent version sequences; the
applied endo V7 menu seed is immutable), and the us ledger renames its
`us_`-prefixed tables via one data-preserving migration (`ALTER TABLE ... RENAME`, rows and
columns unchanged). The kernel report entities' `@TableName` annotations are the single SQL
source (the D9 pattern).

#### Scenario: Fresh endo schema carries the neutral report tables

- **WHEN** Flyway migrates an empty `endo` schema
- **THEN** V1–V9 apply and the six report tables exist under their neutral names with no
  `us_`-prefixed table anywhere in the ledger

#### Scenario: The us rename preserves rows

- **WHEN** the us ledger applies the neutral-name migration on a database holding report data
- **THEN** all six tables are renamed with their rows intact and the US report surface
  continues to pass its parity suites unchanged

### Requirement: Behavior Parity with the US Report Station

Every report-station behavior specified by `exam-report` (Instance Lifecycle, Content Model,
Capture Staging Pool, Image Paste and Ordering, Cross-Order History Read, Template
Aggregation, Print Action and Archive, Versioned PDF Archive, Record Doctor Selection,
Personal Template Tree, Personal Template Apply) SHALL hold for the ENDO host with only the
`/api/v1/us` → `/api/v1/endo` and `us:report:*` → `endo:report:*` substitutions. The parity
verification SHALL be the lumen-endo test classes mirroring the lumen-us report HTTP/permission
test suite.

#### Scenario: Mirrored parity suite passes

- **WHEN** the lumen-endo report test suite (the mirror of the lumen-us report suites,
  substituted to the ENDO paths, perms, and schema) runs
- **THEN** every mirrored scenario passes, proving the substitution leaves no behavioral drift

### Requirement: ENDO Special-Content Surface

The ENDO report host SHALL expose the stage-D special-content writes under
`/api/v1/endo/reports/{orderId}/**` as thin delegations to the `lumen-core` additive
seams, gated by `endo:report:*`:

- **Sketch snapshot save** — store the composited body-map snapshot URL on the report
  instance; allowed only while IN_DIAGNOSIS and by the lock owner (the draft-save
  envelope); each save overwrites the previous URL, and a save on a signed or unlocked
  report is refused. An absent snapshot rides null (无底图部位不渲染 — no fabrication).
- **Scope device (镜号) set/clear** — store the chosen endoscope as the device id plus a
  display-text snapshot in the unified 「设备名（型号）」 format; the device source is the
  device dict (org_device) restricted to ENDO-type devices, surfaced to report operators
  through `GET …/scope-device/options` (an endo-host read over the internal device seam —
  report operators need NO `system:device:*` grant), gated by the report read family;
  clearing nulls both columns. Same envelope: IN_DIAGNOSIS + lock owner. The stored choice
  affects only this report — the order's registered device ownership is never modified,
  and the order's registered device remains the frontend's default carry-over.
- **Lesion-tag snapshot writes** — the image paste/re-select/unpin endpoints accept and
  persist the tag snapshot per the kernel additive seams; the snapshot values pass
  through as the frontend composed them (the setting-side config is not read by the
  endo host — cross-schema ban).
- **Pathology surface** — the pathology read/save/backfill endpoints per the
  `endo-pathology` capability ride the same controller prefix.

The report detail read SHALL carry the additive special-content fields (sketch URL,
scope device id/text, per-image tag snapshots) so one read drives the whole workbench.

#### Scenario: Sketch snapshot save obeys the draft envelope

- **WHEN** the lock owner posts the composited snapshot URL while the report is
  IN_DIAGNOSIS
- **THEN** the instance stores it; posting again before submit overwrites it; the same
  call on a signed report or by a non-owner is refused with the draft-save error contract

#### Scenario: Scope device stores id plus formatted snapshot

- **WHEN** the lock owner selects an ENDO-type device for the report's 镜号
- **THEN** the instance stores the device id and the 「设备名（型号）」 display snapshot;
  clearing the selection nulls both; the order row is never touched

#### Scenario: Options feed serves ENDO devices without console grants

- **WHEN** an operator holding only the `endo:report:*` family calls
  `GET /api/v1/endo/reports/{orderId}/scope-device/options`
- **THEN** the response lists the live ENDO-type devices (id/name/model) read through the
  internal device seam — no `system:device:*` permission is required and no console
  endpoint is exposed to the report page

#### Scenario: Report detail read carries the special-content fields

- **WHEN** the report detail is read for a report with sketch, scope device, and tagged
  images
- **THEN** the response includes those fields in one read; for a report without them the
  fields ride null (没有数据不要显示)
