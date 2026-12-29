# web-endo-report Specification

<!-- synced from: endo-report-station-web 2026-12-29 -->

## Purpose
The ENDO report route module: a thin configured wrapper of the shared report workbench against
the real `/api/v1/endo` backend — the ENDO report API client, `endo:report:*` permissions, the
内镜所见/内镜诊断 headings, the 1033 one-level status bridge, the worklist 诊断 entry (the
stage-B suppression flipped), and the menu-less report route (entry rides the worklist action).

## Requirements

### Requirement: ENDO Report API Client

`src/api/endo-reports.ts` SHALL mirror `src/api/us-reports.ts` against
`/api/v1/endo/reports/**`, `/api/v1/endo/captures`, and `/api/v1/endo/report-templates/**`
with the same envelope handling and types — no `/api/v1/us` path, no mock fallback.

#### Scenario: Client targets the ENDO report surface

- **WHEN** the ENDO report route calls any report/capture/template operation
- **THEN** the request goes to the corresponding `/api/v1/endo/**` path with the US client's
  shapes, and no mock layer intercepts it

### Requirement: ENDO Report Route Module

The router SHALL mount `/endoscopy/report/:orderId` as a lazy child; the route module
(`src/pages/endo/report/`) SHALL be a thin wrapper carrying the ENDO workbench config:
stationCode `endo`, `endo:report:*` tokens, the 1033 vocabulary, body headings
内镜所见 / 内镜诊断, the worklist exit route (`worklistRoute`), and the stage-D
special-content extension (the tag picker/chips, sketch panel, pathology drawer, 镜号
picker wiring — all config-driven through the `ReportWorkbenchConfig` extension slot).
The station URL registry SHALL carry NO endo report mapping (the V9 seed ships no report C
page — the US V63 shape): the report is reached only via the worklist 诊断 action's
`reportRoute`, and the wrapper's `reportRoute(orderId)` builds the open target for the
history side rail.

#### Scenario: Report route renders the shared workbench with ENDO config

- **WHEN** a user with the ENDO report grant opens `/endoscopy/report/:orderId`
- **THEN** the shared report workbench renders with the ENDO config — actions gated by
  `endo:report:*`, body headings 内镜所见 / 内镜诊断, statuses resolved through 1033 — and
  every operation hits the real `/api/v1/endo/**` surface

#### Scenario: No report menu entry exists

- **WHEN** the station URL registry resolves the seeded ENDO component keys
- **THEN** `endo/report/index` maps to nothing (no report C page is seeded) and the route is
  reachable only through the worklist navigation

### Requirement: Worklist 诊断 Flip

The ENDO worklist config SHALL drop the stage-B `reportAvailable: false` (the default true
applies) and point `reportRoute` at `/endoscopy/report/:orderId` with the enter state payload —
the ops 诊断 action appears and navigates to the real route.

#### Scenario: The worklist 诊断 action navigates to the report

- **WHEN** a user clicks 诊断 on an `/endoscopy/worklist` row
- **THEN** the app navigates to `/endoscopy/report/{orderId}` with the enter state, and the
  report page enters the lifecycle under its `endo:report:*` checks

### Requirement: 1033 One-Level Bridge

`REPORT_STATUS_BRIDGES[1033]` and the 1033 fallback labels SHALL map the complete one-level
chain (待诊断 → 诊断中 → 已审核 → 已打印 → 已取消) to the kernel status tokens, in the same
release batch as the backend system V74 dict rows. The dormant two-level audit vocabulary
stays out of the live bridge.

#### Scenario: One-level statuses resolve on ENDO surfaces

- **WHEN** the ENDO worklist chips or report surface resolve report statuses through 1033
- **THEN** every one-level token maps to its dict row / bridge entry, and no two-level audit
  token appears in the live chain

### Requirement: Lesion Tag Picker and Chips

Pasting a pool image (double-click / the paste affordance) SHALL offer the per-body 病灶
标签 picker — the body's configured tags with their color dots plus a 「不标记」 gray
option; choosing a tag pastes the image with that snapshot, re-opening the picker on a
pinned image re-selects (改选), and the strip/thumbnail chips render the tag name on its
color. The picker list and palette come from the setting-side config fetch — never
hard-coded. With the extension absent (US config), the paste flow renders exactly as
today (no picker, no chips).

#### Scenario: Paste with tag shows the chip

- **WHEN** the operator pastes a pool image choosing 胃窦 (green)
- **THEN** the image is pasted carrying that tag snapshot and the pinned thumbnail and the
  报告贴图 strip render the 胃窦 chip in green

#### Scenario: US workbench renders unchanged

- **WHEN** the US report workbench (no tag extension configured) opens
- **THEN** the paste flow, thumbnails and strip render as before this change — no tag
  picker, no chips, no sketch panel

### Requirement: Body-Map Sketch Panel and Snapshot

For a report whose order's body part has a configured base map, the writing surface SHALL
render the 部位示意图 panel on the diagnosis row's right side: base image, one numbered
dot per distinct tag at its configured coordinate, dot numbering equal to the pasted
images' numbers (the same tag pasted on several images shows the joined numbers 「2·5」),
color/label legend beneath. A body part without a base map renders NO sketch panel (没有
数据不要显示 — the diagnosis box takes the full row). On 完成/打印 the page composes the
canvas snapshot (base map + dots) and uploads it via the sketch-snapshot endpoint BEFORE
the submit call (autosave flush ordering respected); the composed snapshot is what print
and archive consume.

#### Scenario: Sketch renders numbered dots with joined numbering

- **WHEN** the report has a base map and images pasted with tags 食管下段(no.1), 胃窦
  (no.2 and no.5)
- **THEN** the sketch shows the 食管下段 dot numbered 1 and the 胃窦 dot numbered 「2·5」,
  with the legend listing both tags in their colors

#### Scenario: No base map renders no sketch

- **WHEN** the order's body part has no configured base map
- **THEN** the sketch panel does not render and the diagnosis box occupies the full row

#### Scenario: Submit uploads the composed snapshot first

- **WHEN** the operator completes (or compound-prints) the report
- **THEN** the composed canvas snapshot uploads to the sketch-snapshot endpoint before the
  submit request fires, and a failed composition blocks the submit with a visible error

### Requirement: Pathology Drawer and Backfill Entry

The action bar SHALL expose 病理信息 during 诊断中 (`endo:report:pathology`) and the same
position SHALL become 病理回填 once signed (`endo:report:backfill`). The drawer follows
the drawer-form conventions (540 side drawer, close top-right, maskClosable=false,
label-up flat single column, footer 取消/保存, hint pinned above the footer): infection
four screens + HP as three-state Segmented (阴性/阳性/未查, HP 未做), 活检部位 select,
result section (病理号/病理所见/病理诊断). During 诊断中 every field edits; after sign-off
only the result section is editable. The 病理 line renders under the diagnosis only when
data exists, with the 结果待回填 chip (biopsy site present, results empty) or 已回填 chip;
a signed report's signing area shows the latest backfill attribution.

#### Scenario: Diagnosis-window drawer saves the full record

- **WHEN** the lock owner saves 感染四项 + 活检部位 from the 病理信息 drawer during 诊断中
- **THEN** the record persists via the pathology save endpoint and the report state is
  unchanged

#### Scenario: Backfill edits only the result section

- **WHEN** 病理回填 saves 病理号/病理所见/病理诊断 on a signed report
- **THEN** the result fields persist (the PATHOLOGY_BACKFILL log entry appears in the
  timeline), the infection/HP/活检部位 controls render read-only, and the 病理 line flips
  to 已回填

### Requirement: Scope Device Picker

The signature strip's 镜号 slot SHALL be a device select over ENDO-type devices rendered
「设备名（型号）」, defaulting to the order's registered device, settable/clearable per
report via the scope-device endpoint (IN_DIAGNOSIS + lock owner); clearing renders blank
(没有数据不要显示). The order's registered device record is never modified by the report.

#### Scenario: Picker defaults to the registered device

- **WHEN** the report page opens for an order whose registration chose 胃镜1号（EG-2990）
- **THEN** the 镜号 select shows 胃镜1号（EG-2990） as the default, and saving a different
  choice affects only this report

### Requirement: Infection Positive Red Mark

When the report's pathology face carries any POSITIVE infection screen, the patient strip
SHALL show the red clinical-warning mark (「检查名 阳性」 tag, e.g. 乙肝表面抗原 阳性) —
red is reserved for clinical warning semantics. No mark renders when the screens are all
阴性/未查 or absent.

#### Scenario: Positive screen marks the patient strip

- **WHEN** the pathology record has 乙肝表面抗原 POSITIVE
- **THEN** the patient strip renders the red 乙肝表面抗原 阳性 tag; a record with no
  positives renders no mark
