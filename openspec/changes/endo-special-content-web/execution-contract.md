# Execution Contract

> Auto-generated compact bridge from planning artifacts.
> Do not duplicate full proposal/spec/design/tasks content here; cite source paths and line refs.
> Review AI-marked sections before applying. guard.sh checks contract existence + freshness.

## Source Map

- Proposal: `proposal.md`
- Specs: `specs/*/spec.md`
- Design: `design.md`
- Tasks: `tasks.md`

## Intent Lock

- **Change name**: endo-special-content-web
- **Problem to solve**:
Stage C mounted the shared ENDO report workbench, but the ENDO-specific faces have no
frontend yet: the body-map sketch with lesion tags, the pathology/infection drawer with
its post-sign backfill entry, the 镜号 picker, and the settings-side base-map/tag config
page. The backend seams land in `endo-special-content-sev`; without this change the
rulings stay invisible.

<!-- AI: summarize the above into 1-2 sentences -->
- **In scope**: 部位示意图配置 settings page (prototype-confirmed first) with tag coordinate picking; config-gated workbench extensions — tag picker/chips, sketch panel + submit-time snapshot upload, pathology drawer/backfill entry, 镜号 picker, infection red mark; additive API modules; route/menu registration.
- **Out of scope**: print 版式 (print proposal), backend (sev change), mock layer (real API only), 1033 bridge (landed stage C), two-level review UI, drink call.

## Approved Behavior

<!-- AI: review and confirm these verification scenarios -->
- `specs/web-endo-report/spec.md`
5:### Requirement: ENDO Report Route Module
18:#### Scenario: Report route renders the shared workbench with ENDO config
25:#### Scenario: No report menu entry exists
33:### Requirement: Lesion Tag Picker and Chips
43:#### Scenario: Paste with tag shows the chip
49:#### Scenario: US workbench renders unchanged
55:### Requirement: Body-Map Sketch Panel and Snapshot
67:#### Scenario: Sketch renders numbered dots with joined numbering
74:#### Scenario: No base map renders no sketch
79:#### Scenario: Submit uploads the composed snapshot first
85:### Requirement: Pathology Drawer and Backfill Entry
97:#### Scenario: Diagnosis-window drawer saves the full record
103:#### Scenario: Backfill edits only the result section
110:### Requirement: Scope Device Picker
117:#### Scenario: Picker defaults to the registered device
123:### Requirement: Infection Positive Red Mark
130:#### Scenario: Positive screen marks the patient strip
- `specs/web-system-console/spec.md`
5:### Requirement: Body Map Configuration Page
16:#### Scenario: Tree selection drives the editor
22:### Requirement: Lesion Tag Editor with Coordinate Picking
32:#### Scenario: Click sets the tag coordinate
38:#### Scenario: Palette offers no red


## Design Constraints

- **Architecture/Decisions**:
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
- **Technical constraints**:
<!-- AI: fill from proposal Constraints -->

## Task Batches

<!-- AI: review task batching; adjust goals/inputs/outputs per batch -->
5:- [ ] 1.1 `frontend-design` UI prototype for the 部位示意图配置 settings page (static demo
11:- [ ] 2.1 `src/api/endo-reports.ts` additive extensions: sketch-snapshot save, scope-device
13:- [ ] 2.2 New setting-bodymap api module (list body-maps by modality with body context,
19:- [ ] 3.1 Route + menu registration (`/setting/body-maps`, `setting/body-map/index` in
22:- [ ] 3.2 Lesion-tag editor: name/color (蓝/绿/琥珀 only)/sort rows, click-on-image
28:- [ ] 4.1 ImagePanel extension (config-gated): paste-time tag picker (per-body tags +
31:- [ ] 4.2 部位示意图 sketch panel on the diagnosis row's right: base map + numbered dots
33:- [ ] 4.3 Snapshot composition util: canvas compose (base map + dots) → blob → upload via
36:- [ ] 4.4 病理信息 drawer + 病理回填 entry (one component, two envelopes per design D4):
40:- [ ] 4.5 镜号 picker in the signature strip (ENDO-type devices, 「设备名（型号）」,
42:- [ ] 4.6 Endo route config carries the extension wiring (route-module delta)
46:- [ ] 5.1 `cd lumen-web && pnpm build` exits 0; vitest suites for BOTH departments green
48:- [ ] 5.2 New/updated vitest coverage: tag picker/chips render + US-untouched branch,
52:- [ ] 5.3 `openspec validate endo-special-content-web` passes; spec WHEN/THEN covered

## Test Obligations

<!-- AI: identify behaviors requiring failing-test-first from scenarios above -->
- **Behaviors requiring failing-test-first**: tag picker/chips render + US-untouched branch (no extension config); sketch panel numbering (joined 「2·5」) + no-base-map absence; snapshot-before-submit ordering + failed-composition block; drawer two envelopes (诊断中 full edit / signed result-only); scope-device default carry + clear; infection red-mark presence/absence; settings tag editor click-coordinate percentage mapping + 3-color palette.
- **Required edge cases**: same-tag multi-paste dot grouping; empty pathology face renders nothing (没有数据不要显示); re-select updates chip; backfill attribution renders in signing area; palette picker has no red.
- **Regression-sensitive areas**: shared station components (ImagePanel/writing surface) with no extension config — US vitest suite must stay green; 报告贴图 strip drag-reorder unaffected; dayjs/zh-cn and dict-cache utilities untouched.

## Execution Mode

- **Mode**: `SDD`
- **Selection rationale**: 5 task batches spanning shared station components + a new settings page + API layer, gated by a UI-prototype confirmation step and a both-department regression gate — cross-cutting risks beyond Batch Inline; dispatched to a Codex worker after the backend API verifies.

## Verification Dimensions

| Dimension | Status | Findings |
|:--|:--|:--|
| Completeness | Pending | - |
| Correctness | Pending | - |
| Coherence | Pending | - |

**Overall**: Pending

## Review Gates

- **Mandatory review points**: UI prototype user confirmation before settings-page implementation; shared-component diff review (extension-gated branches only); both department vitest suites green.
- **Blocking categories**: US suite red; any hard-coded demo data via `src/api/`; red used outside clinical-warning semantics.

## Escalation Rules

- **When to rewind to proposing**: new scope appears; key design assumption wrong; interfaces change materially
- **When NOT to continue**: contract intent lock no longer matches proposal scope
