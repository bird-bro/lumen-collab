# Execution Contract

> Auto-generated compact bridge from planning artifacts.
> Do not duplicate full proposal/spec/design/tasks content here; cite source paths and line refs.
> Review AI-marked sections before applying. guard.sh checks contract existence + freshness.

## Source Map

- Proposal: `proposal.md`
- Specs: `specs/*/spec.md`

## Intent Lock

- **Change name**: capture-oplog-trim
- **Problem to solve**:
User ruling 2026-12-29 (during the stage-C verification walkthrough): 采集影像不记录操作记录 —
the capture staging pool's CAPTURE / DELETE_CAPTURE verbs pollute the order's operation
timeline (the 操作记录 drawer reads it newest-first) with staging noise that carries no
clinical decision weight. The stamping lives in the shared kernel
(`CaptureServiceImpl.logOperation`), so both departments inherit the change.

<!-- AI: summarize the above into 1-2 sentences -->
- **In scope**:
- In scope: the two stamp removals, the spec delta, the no-stamp test pins.
- Out of scope: every other verb's stamping; the PASTE/UNPIN/REORDER semantics; any UI change.
- **Out of scope**:
<!-- AI: extract 'Out of scope' items from the scope section above -->

## Approved Behavior

<!-- AI: review and confirm these verification scenarios -->
- `specs/us-operation-log/spec.md`
5:### Requirement: Operation recording on lifecycle verbs
9:#### Scenario: (characterization) every verb leaves one row
14:#### Scenario: Staging captures leave no operation row


## Design Constraints

- **Architecture/Decisions**:
<!-- AI: no design.md found - create it first -->
- **Technical constraints**:
- The operation log stays append-only; existing rows are never rewritten or deleted.
- No other verb's stamping may change.

## Task Batches

<!-- AI: review task batching; adjust goals/inputs/outputs per batch -->
<!-- AI: no tasks.md found - create it first -->

## Test Obligations

<!-- AI: identify behaviors requiring failing-test-first from scenarios above -->
- **Behaviors requiring failing-test-first**: 
- **Required edge cases**: 
- **Regression-sensitive areas**: 

## Execution Mode

- **Mode**: `Inline` | `Batch Inline` | `SDD`
- **Selection rationale**: <!-- AI: choose based on task count and complexity -->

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
