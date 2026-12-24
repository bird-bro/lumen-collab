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

- **Change name**: pdf-archive-latest-pending-web
- **Problem to solve**: the dialog's two one-shot `pdf-archive/latest` reads land in the PENDING
  render window and pin the previous version's url — downloads serve stale PDFs after a re-sign.
- **In scope**: `print-preview-dialog.tsx` (fetch+poll helper replacing both one-shot reads, 1s ×
  15 cap); `src/api/us-report.ts` type face (pdfUrl nullable); `print-preview-dialog.test.tsx`
  poll scenarios.
- **Out of scope**: backend read semantics (`pdf-archive-latest-pending`); workbench tiles;
  print-log reads; the renderer/print chain; polling outside the dialog.

## Approved Behavior

<!-- AI: review and confirm these verification scenarios -->
- `specs/web-us-station/spec.md`
5:### Requirement: Report Print Tile and Print View
31:#### Scenario: Preview tile opens the print view without side effects
37:#### Scenario: 打印 in 诊断中 compounds sign and print in one click
45:#### Scenario: Print tile records the print
52:#### Scenario: Tiles stay disabled before signing
59:#### Scenario: 下载 PDF rides the newest ARCHIVED version and waits out the pending render
67:#### Scenario: A failed newest archive keeps the download hidden


## Design Constraints

- **Architecture/Decisions**:
- **One helper, both moments.** `fetchArchive(openId)` fetches once; `PENDING` arms the poll
  (1s × 15), `ARCHIVED` sets the url, `FAILED`/cap leaves it null. The open effect and `runPrint`
  both call it — the compound-print path needs zero special-casing because the POST's immediate
  re-read lands PENDING by construction.
- **Poll lifecycle rides the open effect's cleanup.** The open effect already resets
  `archiveUrl(null)` on reopen; the poll timer clears in the same cleanup, so closing the dialog
  or flipping orderId stops the loop. No state survives the dialog.
- **No extra UI state.** The button stays `archiveUrl && (COMPLETED || PRINTED)` — PENDING/FAILED/
  timeout all keep `archiveUrl` null. No spinner, no in-flight label: the render settles in
  seconds; the button simply appears (没有数据不要显示).
- **Type face mirrors the wire.** `ReportPdfVersionLatest.pdfUrl: string | null`; the dialog
  guards on the settled face, not on truthy-url alone (a PENDING row's null url must be
  distinguishable from "not fetched yet" in tests).
- **Technical constraints**: vitest suites stub API client modules at the seam (`vi.mock`);
  poll timer must clear on dialog close / orderId flip (open-effect cleanup); no localStorage
  or cross-dialog state.

## Task Batches

<!-- AI: review task batching; adjust goals/inputs/outputs per batch -->
5:- [ ] 1.1 TDD red: `print-preview-dialog.test.tsx` — PENDING newest hides 下载 PDF and polls;
9:- [ ] 1.2 `src/api/us-report.ts`: `ReportPdfVersionLatest.pdfUrl: string | null`; doc comment
11:- [ ] 1.3 `print-preview-dialog.tsx`: replace the two one-shot `pdfArchiveLatest` reads with the
14:- [ ] 1.4 Green: `pnpm test` (affected suites) + `pnpm build`; existing print-preview-dialog and

## Test Obligations

- **Behaviors requiring failing-test-first**: PENDING newest hides 下载 PDF and polls; ARCHIVED
  settle shows the button with the fresh url; FAILED newest keeps it hidden despite an older
  ARCHIVED version; poll cap keeps it hidden; the print-flow re-read waits out the PENDING
  window (no stale url ever rendered).
- **Required edge cases**: open-path poll vs print-path poll share one helper; timer cleared on
  close (no post-close setState); PENDING-null url distinguishable from not-fetched.
- **Regression-sensitive areas**: existing print-preview-dialog suites (auto-print carry,
  onPrinted chip patch) and us-report-page suite stay green.

## Execution Mode

- **Mode**: `Batch Inline`
- **Selection rationale**: 4 tasks, one stack (lumen-web), no cross-module deps — TDD red/green
  rides tasks 1.1→1.4 in order.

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
