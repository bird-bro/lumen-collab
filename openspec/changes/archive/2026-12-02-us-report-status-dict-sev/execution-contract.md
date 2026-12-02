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

- **Change name**: us-report-status-dict-sev
- **Problem to solve**:
The diagnostic surfaces' status vocabularies (报告状态) must become per-modality dict catalogs
maintained by operators (user ruling 2026-12-02, ids 1032 超声 / 1033 内镜 / 1034 放射 assigned).
Today only 1031 「登记单状态」 exists — the ORDER lifecycle's labels — and the diagnostic
vocabulary has no dict home. The backend's only job is the seed: the dict tables live in the
system schema, the lookup API is generic, and the stored status token stays the kernel enum name
(no wire or machine change).

<!-- AI: summarize the above into 1-2 sentences -->
- **In scope**: one system-ledger seed (V59: catalogs 1032/1033/1034 + 21 details + tags) and one additive seed test class proving them through the items-by-id lookup; ledger safety (ON CONFLICT + setval tails).
- **Out of scope**: any Java production/API change; any kernel state-machine change; audit-chain activation (the report-audit proposal owns it); the frontend bridge/pages (`us-report-status-dict-web`).

## Approved Behavior

<!-- AI: review and confirm these verification scenarios -->
- `specs/system-data/spec.md`
5:### Requirement: Per-modality report-status vocabulary catalogs
21:#### Scenario: The US catalog seeds five live rows
29:#### Scenario: The endo and radiology catalogs seed the audit chain
38:#### Scenario: The lookup serves the seeded catalogs by id
44:#### Scenario: Re-run and operator edits survive


## Design Constraints

- **Architecture/Decisions**:
- **D1 — one migration, three catalogs** (`V59__report_status_dict.sql`, system ledger): the
  seeds are one atomic ruling; splitting per modality buys nothing and triples the ledger churn.
- **D2 — id/code/tag families per V44+V55**: detail id = catalId*1000 + seq; code =
  catalId*100 + seq (the 103101 anchor family); tag carries the color token (the DictItemDto
  tag carrier from the 1031 change serves the lookup as-is); catalog sort 99, enable 1.
- **D3 — dormant rows seeded upfront** (user ruling Q2/Q4 2026-12-02): 1033/1034 carry the full
  chain so the future endo/radiology worklists read the vocabulary authority directly; no live
  page consumes them, so nothing renders dormant rows. 1032 stays five rows (the live page's
  chip set is the machine-backed token set; the US audit chain question stays with the
  report-audit proposal).
- **D4 — seed test via the HTTP lookup** (the 1031 precedent): one new test class asserting
  all three catalogs through `ITEMS_BY_ID_URL` (code/value/tag/sort order) — this is the L2/L3
- **Technical constraints**:
  - JDK 11 explicit for every mvnw run (the lumen-sev build rule); reactor builds from `lumen-sev/`.
  - System ledger next number V58→V59; the branch's uncommitted lumen-us V59/V60 are the other ledger (never confused).
  - Detail id = catalId*1000 + seq; code = catalId*100 + seq; tags ride the tag column; catalog sort 99 / enable 1.
  - The stored exam-order status token and dict DTO shape are untouched (label authority only).

## Task Batches

<!-- AI: review task batching; adjust goals/inputs/outputs per batch -->
5:- [ ] 1.1 Write `lumen-system/src/main/resources/db/migration/V59__report_status_dict.sql`:
13:- [ ] 2.1 Add a new additive test class (the `AuthDictItemsLookupTests` 1031 shape — never
17:- [ ] 2.2 Run the lumen-system suite (explicit JDK 11 per the lumen-sev build rules) — exit 0
21:- [ ] 3.1 Verify the shared test DB ledger: V59 applied exactly once, no dirty state, and the

## Test Obligations

<!-- AI: identify behaviors requiring failing-test-first from scenarios above -->
- **Behaviors requiring failing-test-first**: the lookup scenario (items-by-id for 1032/1033/1034: detail counts, code sequences 103201…/103301…/103401…, values, tags, sort order) — the test class is written red before the migration lands green.
- **Required edge cases**: re-run idempotence (ON CONFLICT skip + operator edits surviving — verified by ledger state, not the SQL text); sequence tails clear of seeded ids.
- **Regression-sensitive areas**: the 1031 rows must remain byte-identical (the registration labels never move); the shared test DB ledger stays clean (no dirty state).

## Execution Mode

- **Mode**: `Inline`
- **Selection rationale**: 3 tasks, one module (lumen-system), no cross-module deps, no risk indicators.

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
