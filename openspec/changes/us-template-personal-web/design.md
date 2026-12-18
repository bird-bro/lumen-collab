# Design

## Context

`TemplatePanel` fetches one public tree and exposes 替换/追加 actions. The report page has the
save button but no handler. The backend personal contract is added by
`us-template-personal-sev`.

## Goals / Non-Goals

**Goals:**

- Keep the public tab's behavior stable.
- Make personal templates visible, applyable, and savable.
- Keep the save modal compact and consistent with the existing AntD workbench forms.

**Non-Goals:**

- No directory editor in the report page.
- No template management (edit/delete) on the workbench.
- No mock data layer.

## Decisions

1. **Scope is panel-local, refresh is parent-driven.** `TemplatePanel` owns the selected tab;
   the page supplies a refresh token so a successful save can switch to 个人 and reload.
2. **Save always writes a template leaf.** The request sends `flag=1` semantics through the
   report save endpoint; section data is converted from the current report by stripping
   values.
3. **Parent defaults to the personal root.** The modal lists only the same personal tree
   folders. `upId` remains null when no folder is chosen.
4. **Errors surface verbatim.** ApiError messages are shown in the save modal rather than
   silently swallowed.

## Risks / Trade-offs

- [Large section trees] → the modal's folder selector filters folders only; the tree selector
  uses the existing AntD tree-select rendering.
- [Concurrent edits] → the modal captures the content at open time; the report's normal
  autosave behavior is unchanged.

## Migration Plan

Frontend deploys after the backend contract.

## Open Questions

None.
