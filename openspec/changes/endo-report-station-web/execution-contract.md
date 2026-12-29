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

- **Change name**: endo-report-station-web
- **Problem to solve**:
Stage C frontend of the `endo-workstation` coordination: the `/endoscopy/report/:orderId`
route must mount the US report workbench behavior, and the 1033 one-level chain must complete
on the frontend in the same batch as the backend dict rows (the coordination Vocabulary
clause). The workbench is ~5.2k lines embedded in `pages/us/report`; copying it would fork the
most behavior-dense surface in the app — it extracts into shared parameterized components the
same way stage A extracted registration/worklist.

<!-- AI: summarize the above into 1-2 sentences -->
- **In scope**:
- In scope: the report workbench extraction, the ENDO report route + config, the 1033 bridge
  update, menu/router wiring, and tests.
- Out of scope: ENDO-specific report content (body map/tags, pathology/infection, 镜号, print
  layout — stage D), two-level review UI, any US behavior change, backend code.
- **Out of scope**:
<!-- AI: extract 'Out of scope' items from the scope section above -->

## Approved Behavior

<!-- AI: review and confirm these verification scenarios -->
- `specs/web-endo-report/spec.md`
5:### Requirement: ENDO Report API Client
11:#### Scenario: Client targets the ENDO report surface
17:### Requirement: ENDO Report Route Module
25:#### Scenario: Report route renders the shared workbench with ENDO config
32:### Requirement: Worklist 诊断 Flip
38:#### Scenario: The worklist 诊断 action navigates to the report
44:### Requirement: 1033 One-Level Bridge
51:#### Scenario: One-level statuses resolve on ENDO surfaces
- `specs/web-report-shell/spec.md`
5:### Requirement: Shared Report Workbench Components
16:#### Scenario: US report behavior preserved through the shell
22:#### Scenario: Shared components stay department-neutral
28:### Requirement: US Route Wrapper Compatibility
34:#### Scenario: Existing report tests keep importing wrappers


## Design Constraints

- **Architecture/Decisions**:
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
- **Technical constraints**:
- Byte-faithful extraction (the stage-A discipline): no visual redesign, batched moves with
  page tests run after each batch, extension slot narrow.
- No mock layer; unit tests stub API client modules at the seam only.
- No UI prototype round — the workbench visuals are the user-confirmed US surface re-mounted
  with ENDO configuration; user confirms on the real mounted route before archive.
- The 1033 bridge and the backend dict rows land in the same release batch.

## Task Batches

<!-- AI: review task batching; adjust goals/inputs/outputs per batch -->
5:- [ ] 1.1 `ReportWorkbenchConfig` type + the shared component area `src/components/station/report/`: move the writing surface (index body), CaptureFloatWindow, ImagePanel (staging pool + paste/reorder), HistorySideRail, ReportCompareDrawer, CriticalValueDialog, TemplatePanel, print preview + direct-print — batched, US page tests green after each batch
6:- [ ] 1.2 `pages/us/report/*` thins to configured wrappers preserving default + named exports; relocated page tests stay the parity anchors
7:- [ ] 1.3 Boundary test extension: no `us:report:` / `/api/v1/us` / US dict id inside `components/station/report/**`
11:- [ ] 2.1 `src/api/endo-reports.ts` mirroring `us-reports.ts` against `/api/v1/endo/reports|captures|report-templates/**`
12:- [ ] 2.2 `src/pages/endo/report/{index,station}.tsx`: ENDO workbench config (stationCode `endo`, `endo:report:*` tokens, 1033, headings 内镜所见/内镜诊断, no extension); `router.tsx` lazy child `/endoscopy/report/:orderId`; `menu-paths.ts` `endo/report/index` entry
13:- [ ] 2.3 ENDO wrapper/route tests (vi.mock at the API seam) + config-boundary test (`pages/endo/report/**` + `api/endo-reports.ts` free of US tokens)
17:- [ ] 3.1 `pages/endo/worklist/station.tsx`: drop `reportAvailable: false` (default true applies); `reportRoute` → `/endoscopy/report/:orderId` + enter state — worklist tests updated for the 诊断 action
18:- [ ] 3.2 `utils/dict-items.ts`: `REPORT_STATUS_BRIDGES[1033]` + fallback labels → the complete one-level chain (same-batch with backend V74 dict rows); dormant audit tokens out of the live bridge; 1033 chip tests
22:- [ ] 4.1 `pnpm test` and `pnpm build` exit 0 (US report suites green at wrapper level; US suites untouched otherwise)

## Test Obligations

- **Behaviors requiring failing-test-first**: shell department-neutrality (1.3); ENDO route
  render + menu wiring (2.2/2.3); worklist flip (3.1); 1033 one-level bridge (3.2).
- **Required edge cases**: 1033 bridge complete incl. 已打印/已取消 with dormant audit tokens
  out; headings 内镜所见/内镜诊断; no US tokens in shared report components.
- **Regression-sensitive areas**: the US report page suites at wrapper level after EVERY batch
  (the stage-A rule); print/direct-print path byte-faithful.
- **Behaviors requiring failing-test-first**: 
- **Required edge cases**: 
- **Regression-sensitive areas**: 

## Execution Mode

- **Selection rationale**: 10 tasks across 4 groups, one stack, the largest extraction (~5.2k lines) with the proven stage-A batched discipline - batch inline by one dispatched worker.
- **Mode**: `Batch Inline`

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
