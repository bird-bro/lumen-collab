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

- **Change name**: us-report-status-dict-web
- **Problem to solve**:
`/us/worklist` renders the registration six-state vocabulary (dict 1031 登记单状态), but a
diagnostic surface's vocabulary is the REPORT lifecycle and must be per-modality dict-maintained
(user ruling 2026-12-02): the worklist switches to the new catalog 1032 「超声报告状态」
(EIS 四态 + 已取消), while the registration page keeps 1031 untouched.

<!-- AI: summarize the above into 1-2 sentences -->
- **In scope**: the dict-items report-status bridges (1032/1033/1034, merged-chip shape) + resolvers; the `/us/worklist` rewire (five 1032 chips, merged-chip filter expansion, per-chip meter aggregation, 1032 tag hues, 待诊断 default); TDD tests.
- **Out of scope**: the registration page (1031 byte-untouched); any wire/backend change; 1033/1034 page consumers; query-band/table anatomy redesign; the backend seed (`us-report-status-dict-sev`).

## Approved Behavior

<!-- AI: review and confirm these verification scenarios -->
- `specs/web-us-station/spec.md`
5:### Requirement: Worklist Page
81:#### Scenario: Worklist opens on today's pending queue
92:#### Scenario: Diagnosis action navigates to the workbench placeholder
98:#### Scenario: Status chips filter the list
108:#### Scenario: The per-chip meter aggregates member tokens
116:#### Scenario: Menu wiring


## Design Constraints

- **Architecture/Decisions**:
- **D1 — the bridge generalizes to chips, not tokens** (`dict-items.ts`): the 1031
  `Record<token, {code, fallback}>` stays for the registration desk; the report catalogs get a
  chip-oriented shape — `REPORT_STATUS_BRIDGES: Record<catalogId, { chips: Array<{code,
  fallback, tokens: UsOrderStatus[]}> }>` where 103201 lists `tokens: ['REGISTERED',
  'IN_EXAM']` and every other chip is single-token. One shape serves all three catalogs
  (1033/1034 list their machine-backed tokens only — x01 REGISTERED, x02 IN_DIAGNOSIS,
  x07 PRINTED — dormant rows carry `tokens: []` until their workflow lands).
- **D2 — resolvers mirror the 1031 degradation**: `reportStatusLabels(catalogId)` fetches
  through `dictItemsById` (id-anchored), maps chips by code, falls back to the seed values on
  wire failure (one error message, never blocks); plus a `token → chip` index builder so row
  rendering and the stripe resolve token→chip→tag in one lookup.
- **D3 — the page's status STATE stays tokens** (the zero-migration choice): `filters.status`
- **Technical constraints**:
  - `dict-items.ts` edits are ADDITIVE only — the 1031 exports stay byte-compatible (both station pages import from this file).
  - The page's `filters.status` keeps the token-array wire shape (saved-query payloads never migrate); chips map bidirectionally to token sets.
  - Real-backend only (no mock layer — user ruling 2026-11-05); fallback labels = the seed values.
  - `pnpm build` + affected suites must exit 0; the registration suite runs untouched as the regression gate.

## Task Batches

<!-- AI: review task batching; adjust goals/inputs/outputs per batch -->
5:- [ ] 1.1 TDD red: `src/test/dict-items.test.ts` additions for the three report-status
9:- [ ] 1.2 The bridges + resolvers: `REPORT_STATUS_BRIDGES` (chip-oriented per design D1),
15:- [ ] 2.1 TDD red: `src/test/us-worklist-page.test.ts` — the chips row renders the FIVE
18:- [ ] 2.2 Chip toggling + wire: toggle adds/removes the chip's whole token set; active iff
20:- [ ] 2.3 Row rendering through the 1032 index: status chip label/hue per row, the CANCELLED
25:- [ ] 3.1 `src/test/us-registration-page.test.ts` + the layout/console-shell suites run
27:- [ ] 3.2 `pnpm build` + the affected test files all green (exit 0)

## Test Obligations

<!-- AI: identify behaviors requiring failing-test-first from scenarios above -->
- **Behaviors requiring failing-test-first**: ① the chips row renders the FIVE report chips with per-chip meter sums and the default view queries `status: ['REGISTERED', 'IN_EXAM']` (us-worklist-page.test.ts red); ② the bridge shapes/resolvers for the three catalogs (dict-items.test.ts red).
- **Required edge cases**: merged-chip toggle (adds/removes the whole token set; active iff full set present); old saved payload with a lone `REGISTERED` loads with 待诊断 inactive; wire failure → fallback labels, one message, never blocks; dormant-row chips carry `tokens: []` and render nowhere.
- **Regression-sensitive areas**: the registration suite (`us-registration-page.test.ts`) runs UNTOUCHED and green — the 1031 bridge byte-compatibility proof; CANCELLED hatch + row dim unchanged; layout/console-shell suites stay green.

## Execution Mode

- **Mode**: `Batch Inline`
- **Selection rationale**: 7 tasks, one module (lumen-web), no cross-module deps; >3 tasks without risk indicators → batched inline execution (the bridge batch first, then the page rewire batch, then regression).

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
