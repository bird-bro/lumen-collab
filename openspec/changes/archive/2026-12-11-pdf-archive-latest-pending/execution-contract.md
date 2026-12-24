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

- **Change name**: pdf-archive-latest-pending
- **Problem to solve**: `pdf-archive/latest` filters to ARCHIVED rows, so during the async
  render window it answers the previous version's url and the web downloads a stale PDF.
- **In scope**: `UsReportPdfArchiveServiceImpl.latestVersion` (drop the ARCHIVED filter, newest
  row of any status); `ReportPdfVersionLatest` (pdfUrl nullable face + javadoc rule);
  `UsReportPrintArchiveTests` scenarios for the new read face.
- **Out of scope**: archive pipeline / after-commit trigger / prior-version immutability;
  print-log/latest dormant face; web poll behavior (counterpart change
  `pdf-archive-latest-pending-web`); schema/migrations.

## Approved Behavior

<!-- AI: review and confirm these verification scenarios -->
- `specs/exam-report/spec.md`
5:### Requirement: Versioned PDF Archive
25:#### Scenario: Re-completion appends a new version and keeps history
31:#### Scenario: Latest archive read answers an archived newest row
38:#### Scenario: A pending newest row answers a null url and never an older url
46:#### Scenario: A failed newest row answers a null url with no fallback
54:#### Scenario: No version rows answers null
60:#### Scenario: Version rows are per instance and ordered


## Design Constraints

- **Architecture/Decisions**:
- **One-row answer, no composite face.** The response stays a single row's projection (the
  newest by `version` desc). An older ARCHIVED row is never merged in: the coordination ruling
  (FAILED/PENDING newest → no download) makes the old url actively harmful, and a composite
  `{newest, newestArchived}` face would let the web re-introduce the stale-download bug.
- **`pdfUrl` nullable in the DTO.** `ReportPdfVersionLatest.pdfUrl` becomes `String` null-able by
  contract (PENDING/FAILED rows carry null in the table already — no mapping change beyond
  dropping the filter). The javadoc states the face rule so the next reader does not "fix" the
  null back to a fallback.
- **No status enum on the wire.** `archiveStatus` keeps its stored string values
  (PENDING/ARCHIVED/FAILED); the web matches on the same tokens — no translation layer.
- **Technical constraints**: no schema/Flyway change; no wire status enum (stored tokens);
  the web consumer ships the new contract in the same batch (coordination gate
  `openspec/coordination/pdf-archive-latest-pending.md`).

## Task Batches

<!-- AI: review task batching; adjust goals/inputs/outputs per batch -->
5:- [ ] 1.1 TDD red: `UsReportPrintArchiveTests` — latest-read scenarios for the new face:
8:- [ ] 1.2 `UsReportPdfArchiveServiceImpl.latestVersion`: drop the ARCHIVED status filter —
10:- [ ] 1.3 `ReportPdfVersionLatest`: `pdfUrl` nullable by contract; javadoc states the
12:- [ ] 1.4 Green: run the affected suite from IDEA/`mvnw -pl lumen-us -am test`; all scenarios

## Test Obligations

- **Behaviors requiring failing-test-first**: the latest-read face scenarios — PENDING newest
  answers null url (never the older archived url); FAILED newest answers null url (no fallback);
  ARCHIVED newest answers its url; no rows answers the null carrier.
- **Required edge cases**: PENDING/FAILED newest WITH an older ARCHIVED version present (the
  regression the defect rode on); re-completion keeps prior rows and urls unchanged.
- **Regression-sensitive areas**: existing archived-face read + honest-absence null scenarios;
  `latestVersion`'s read-only transaction shape.

## Execution Mode

- **Mode**: `Batch Inline`
- **Selection rationale**: 4 tasks, one module (lumen-us), no cross-module deps, no risk
  indicators — TDD red/green rides tasks 1.1→1.4 in order.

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
