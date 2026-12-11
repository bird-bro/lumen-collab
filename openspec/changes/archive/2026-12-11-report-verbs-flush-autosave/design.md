# Design

## Context

`scheduleAutosave` debounces content changes 5s into `saveDraft` PUTs (timer ref, no in-flight
tracking). The content verbs open dialogs / POST directly, reading the server's stored draft.

## Goals / Non-Goals

- Goals: the three content-acting verbs observe the editor's visible content; no double-PUT
  version races.
- Non-Goals: changing the autosave cadence, the draft PUT contract, or the server verbs; no
  local-content override face for the preview (the draft IS the current state — flush, don't
  fork).

## Decisions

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

## Risks / Trade-offs

- 完成 now double-fires a PUT (flush + submit) in the window — two requests, one extra roundtrip,
  no contract change; the sign reads the flushed draft.

## Migration / Compatibility

Pure client ordering; no API or schema change.
