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

- **Change name**: report-verbs-flush-autosave
- **Problem to solve**: the content verbs read/sign the stored draft inside the 5s autosave
  window — first 预览 shows stale content; 完成 would sign stale content.
- **In scope**: `index.tsx` flush face (pending timer → immediate PUT chained after any
  in-flight save) + 预览/完成/打印 onClick wirings; `us-report-page.test.tsx` flush scenarios.
- **Out of scope**: autosave cadence / draft PUT contract changes; server verbs; a local-content
  preview override face; 修改/保存 tiles.

## Approved Behavior

<!-- AI: review and confirm these verification scenarios -->
- `specs/web-us-station/spec.md`
5:### Requirement: Action Bar and Autosave
21:#### Scenario: Autosave fires on findings edits in 诊断中
27:#### Scenario: Submit signs and the exit tile stays leftmost
33:#### Scenario: 预览 inside the autosave window shows the unsaved edits
40:#### Scenario: 完成 inside the autosave window signs the edits


## Design Constraints

- **Architecture/Decisions**:
- **Flush, not fork.** The draft PUT the autosave would fire anyway is triggered NOW with the
  latest `content` state; the preview/submit reads the same server draft the editor shows. A
  local-override preview face would fork the renderer's data source from every other outlet.
- **Serialization.** The flush chains after `pendingSave.current` (an in-flight save resolves
  first), then PUTs the latest content — the version-carrying PUTs never collide; the
  version-conflict loser would otherwise silently drop the newest content.
- **Honest degrade.** A failed flush still proceeds with the verb (preview/submit on the last
  saved state) — the flush never blocks the operator on a storage error.
- **Three wirings only.** 预览 / 完成 / 打印 (the dialog carry). 修改 is content-agnostic;
  保存 is its own save.
- **Technical constraints**:
<!-- AI: fill from proposal Constraints -->

## Task Batches

<!-- AI: review task batching; adjust goals/inputs/outputs per batch -->
5:- [ ] 1.1 TDD red: `us-report-page.test.tsx` — 预览 inside the 5s window fires the pending
9:- [ ] 1.2 `index.tsx`: track the in-flight save promise; `flushAutosave` (clear pending timer →
12:- [ ] 1.3 Green: affected suites (`us-report-page`, `print-preview-dialog`) + `pnpm build`.

## Test Obligations

<!-- AI: identify behaviors requiring failing-test-first from scenarios above -->
- **Behaviors requiring failing-test-first**: 预览 inside the window fires the pending PUT
  (latest content) then opens the dialog; 完成 inside the window serializes after an in-flight
  save then submits; flush failure degrades (verb still proceeds).
- **Required edge cases**: in-flight save + newer keystrokes pending (chained PUTs, no version
  race); signed report (no pending save — flush resolves immediately).
- **Regression-sensitive areas**: existing autosave-debounce and submit suites stay green.

## Execution Mode

- **Mode**: `Batch Inline`
- **Selection rationale**: 3 tasks, one stack, no cross-module deps — TDD red/green in order.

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
