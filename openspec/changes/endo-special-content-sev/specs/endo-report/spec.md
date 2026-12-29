# endo-report — ENDO Special-Content Surface (delta)

## ADDED Requirements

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

## MODIFIED Requirements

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
