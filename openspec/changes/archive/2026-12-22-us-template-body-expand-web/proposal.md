# Proposal: us-template-body-expand-web

## Why

The report workbench's template tree renders fully collapsed: rc-tree applies
`defaultExpandAll` only at mount and the tree mounts on empty async data — the
intended expand-all never fires and search matches hide inside closed folders.
With the backend now answering which folders match the current order's 检查部位
(`us-template-body-expand-sev`), the tree should open those folders directly —
EIS parity, ID-anchored.

## What Changes

- The template panel switches to controlled `expandedKeys` with derived rules:
  the order's anchored folders (hit chain) → else top-level folders one level →
  searching auto-expands the matching branches.
- The report page fetches the expand keys for its orderId and passes them to the
  public-scope panel; the personal scope is never anchor-driven.
- The console 报告模板 directory drawer gains an optional 检查部位 select
  (公共 scope only — extends the 2026-11-18 hierarchy-only ruling) and folder
  rows echo the bound body name.
- Typed clients: expand-keys reader; `bodyId`/`bodyName` on the console
  template payloads; `bodyId` on the create/update bodies.

## Capabilities

### New Capabilities

(none — no new capability boundary; both deltas land in existing capabilities)

### Modified Capabilities

- `web-us-station`: the template tree's expansion behavior (controlled rules +
  search auto-expand; the apply verbs' behavior is unchanged).
- `web-system-console`: the 报告模板 page's directory drawer gains the body
  binding and the left tree echoes it.

## Impact

- lumen-web: `api/us-report-template.ts`, `api/types.ts`,
  `pages/us/report/TemplatePanel.tsx` + report page wiring,
  `pages/setting/rep-template/index.tsx`, their vitest files.
- Depends on `us-template-body-expand-sev` (builds against the REAL backend per
  the no-mock ruling); no backend changes in this change.
