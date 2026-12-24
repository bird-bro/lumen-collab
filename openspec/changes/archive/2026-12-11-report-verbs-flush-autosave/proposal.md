# Proposal

## Why

The action-bar content verbs (预览 / 完成 / 打印) act on the SERVER's stored draft immediately,
while the editor's autosave debounces 5s. Clicking any of them inside the debounce window reads
or SIGNS stale content: 预览 shows the old report on first open (2026-12-11 user bug report —
second open shows the edits), and 完成 would sign the stale draft. The flush must precede the
verb, not the read.

## What Changes

- A `flushAutosave` face on the report workbench: a pending debounce fires the draft PUT NOW
  (latest editor content, serialized after any in-flight save — the version-carrying PUTs must
  never race); an in-flight save resolves; then the verb proceeds.
- The three content-acting tiles route through the flush before their action: 预览 (opens the
  dialog after the flush), 完成 (submits after the flush), 打印 (opens the dialog's
  auto-print carry after the flush — the compound sign reads the fresh draft).

## Capabilities

### New Capabilities

(none)

### Modified Capabilities

- `web-us-station`: the "Action Bar and Autosave" requirement gains the flush rule — the
  content-acting verbs wait out the autosave window before acting on stored state.

## Impact

- `lumen-web/src/pages/us/report/index.tsx` (flush face + three onClick wirings),
  `src/test/us-report-page.test.tsx` (flush scenarios). No API contract change — the draft PUT
  and print/submit endpoints are unchanged; only client-side ordering.
