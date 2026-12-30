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

- **Change name**: report-partition-web
- **Problem to solve**:
The report partition backend (`report-partition-sev`, contract in
`openspec/coordination/report-partition.md`) changes the surfaces the console and the
report workbench consume: a new per-modality strategy config column, and an order's
K report instances instead of one. This change builds the frontend against the REAL
backend API once the sev change is user-verified (no mock layer — user ruling
2026-11-05).

- **Problem summary**: Render the configured per-modality partition strategy in the
  登记设置 page and the K report instances in the workbench, against the real
  report-partition-sev API.
- **In scope**: strategy switch column (perm-gated); K-tab workbench with
  repId-scoped writes; aggregated completion + abandon guard rendering; pre-writing
  split/merge controls; endo/radiology mirrors via shared components.
- **Out of scope**: backend edits (cross-domain ban); worklist wide-table changes;
  new pages / UI prototype step (existing-page edits); mock layers.

## Approved Behavior

<!-- AI: review and confirm these verification scenarios -->
- `specs/web-system-console/spec.md`
5:### Requirement: 预约设置 Page
28:#### Scenario: The page lists the live policies
36:#### Scenario: The partition switch flips to merge
42:#### Scenario: The partition switch flips back to split
49:#### Scenario: The partition switch hides without the perm
54:#### Scenario: Create saves a trimmed policy
61:#### Scenario: The modality token is immutable on edit
67:#### Scenario: Delete soft-deletes with confirmation
73:#### Scenario: Affordances hide without perms
- `specs/web-us-station/spec.md`
5:### Requirement: Multi-Report Instance Tabs
22:#### Scenario: Entering a split order renders one tab per item
29:#### Scenario: Writing is scoped to the active tab
35:#### Scenario: The order completes at the last tab
41:#### Scenario: Abandon follows the any-ISSUED guard
49:### Requirement: Pre-Writing Partition Controls
61:#### Scenario: Merge collapses the tabs
68:#### Scenario: Split expands the current tab per item
74:#### Scenario: Controls hide outside the pre-writing window


## Design Constraints

- **Architecture/Decisions**:
- **D1 Switch, not Select, for 报告划分** — two mutually exclusive states with
  EIS-familiar mental model (EIS uses the same switch pattern on the writing page);
  the off state renders for rowless modalities (structural default), matching the
  backend switch semantics 1:1.
- **D2 Tabs over a report list page** — EIS's shadow-row list disappears entirely
  under the partition model; the workbench is where the K instances live, so tabs on
  enter keep the single-order work session (order lock) coherent. Tab labels use the
  row's item names — the same items-vocabulary syntax the worklist body-part column
  already renders.
- **D3 Split/merge controls live on the writing surface header** (EIS MergeReport
  placement verified 2026-12-30: report page header, NOT registration), full-dialog
  merge selection with 全选; hide (not disable) outside the window per HERO — a
- **Technical constraints**:
<!-- AI: fill from proposal Constraints -->

## Task Batches

<!-- AI: review task batching; adjust goals/inputs/outputs per batch -->
8:- [ ] 1.1 api client: strategy list + upsert/delete endpoints (sev contract verbatim)
9:- [ ] 1.2 exam-slot page: 报告划分 column with the two-state switch (off = no row default; on = MERGE_ALL row), perm-gated, upsert-on / delete-off semantics (vitest: flip on, flip off, perm-hidden)
10:- [ ] 1.3 menu title 登记设置 renders from the sev menus migration — verify no local title override remains
14:- [ ] 2.1 api client: enter bundle shape + repId-pathed draft/submit/print + split/merge endpoints
15:- [ ] 2.2 workbench: K tabs from the enter bundle (labels = covered item names), active-tab writes (vitest: tab render, tab-scoped autosave)
16:- [ ] 2.3 submit/complete: per-tab submit, aggregated completion state, abandon guard (offered while no row 已出; disabled + verbatim refusal after) (vitest both branches)
17:- [ ] 2.4 pre-writing split/merge controls: header switch + merge selection dialog (全选), hide outside the window, refresh tab set on success (vitest merge/split/hide)
18:- [ ] 2.5 regression sweep of the touched workbench suites (autosave, sign strip, print tile, templates) with multi-item fixtures
22:- [ ] 3.1 endo/radiology workbench mirrors via the shared components (byte-fidelity extraction discipline; no overnight drift)
23:- [ ] 3.2 `pnpm build` + affected vitest suites; verify against WHEN/THEN with the real backend running

## Test Obligations

<!-- AI: identify behaviors requiring failing-test-first from scenarios above -->
- **Behaviors requiring failing-test-first**: switch flip on/off (upsert + delete);
  switch perm-hidden; K-tab render from bundle; tab-scoped autosave; abandon guard
  both branches; split/merge controls hide outside window; merge 全选 dialog posts
  kept + absorbed repIds.
- **Required edge cases**: single-row order (no tab chrome beyond one); stale-UI
  abandon refusal rendering; strategy endpoint error rendering.
- **Regression-sensitive areas**: autosave / sign strip / print tile / template
  suites with multi-item fixtures; mirror disciplines (same-session endo/radiology
  rides).

## Execution Mode

- **Mode**: `Batch Inline`
- **Selection rationale**: ~10 tasks, single module (lumen-web), no schema risk; mirror discipline requires same-session rides.

## Verification Dimensions

| Dimension | Status | Findings |
|:--|:--|:--|
| Completeness | Pending | - |
| Correctness | Pending | - |
| Coherence | Pending | - |

**Overall**: Pending

## Review Gates

- **Mandatory review points**: 
- **Blocking categories**: 

## Escalation Rules

- **When to rewind to proposing**: new scope appears; key design assumption wrong; interfaces change materially
- **When NOT to continue**: contract intent lock no longer matches proposal scope
