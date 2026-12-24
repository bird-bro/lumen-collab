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

- **Change name**: us-template-body-expand-web
- **Problem to solve**:
The report workbench's template tree renders fully collapsed: rc-tree applies
`defaultExpandAll` only at mount and the tree mounts on empty async data — the
intended expand-all never fires and search matches hide inside closed folders.
With the backend now answering which folders match the current order's 检查部位
(`us-template-body-expand-sev`), the tree should open those folders directly —
EIS parity, ID-anchored.

Drive the report workbench's template tree expansion by controlled rules
(anchored folders from the sev expand-keys, one-level fallback, search
auto-expand) and let admins bind public folders to a 检查部位 in the console
directory drawer.
- **In scope**: typed clients (expand-keys reader; `bodyId`/`bodyName` payload
  fields); controlled `TemplatePanel` expansion + pure helper; report page
  wiring; console drawer select + tree echo; vitest coverage.
- **Out of scope**: backend contract (`us-template-body-expand-sev`);
  personal-scope anchoring; print templates; queue rail / report actions.

## Approved Behavior

<!-- AI: review and confirm these verification scenarios -->
- `specs/web-system-console/spec.md`
5:### Requirement: Template Folder Body Anchor Binding
17:#### Scenario: The directory drawer binds an optional body part
23:#### Scenario: Clearing the select unbinds the folder
28:#### Scenario: The body select offers the modality's enabled bodies
34:#### Scenario: The folder tree echoes the bound body name
- `specs/web-us-station/spec.md`
5:### Requirement: Template Tree and Apply
33:#### Scenario: Applying a template rebuilds the section area and backfills the pair directly
40:#### Scenario: The public tree expands the order's anchored folder chain
47:#### Scenario: Without an anchor the tree expands top-level folders one level
54:#### Scenario: Search auto-expands matching branches


## Design Constraints

- **Architecture/Decisions** (design.md D1–D4):
- D1 controlled `expandedKeys` via pure `deriveExpandedKeys(tree, anchorKeys,
  keyword)`: keyword → folders of the filtered tree; else anchorKeys ∩ tree;
  else top-level folders ONLY (one level, ruling 2026-12-21);
  manual toggles ride onExpand, re-derived on tree/anchorKeys/keyword/scope.
- D2 keys ride a sibling fetch `listTemplateExpandKeys(orderId, 'US')`, degrade
  → []; personal scope never fetches keys.
- D3 directory drawer 部位分组 → 检查部位 cascade (公共 scope only; the exam-item
  drawer's pattern); 个人 scope hides both fields.
- D4 folder tree echoes the server display-resolved `bodyName` (no client join).
- **Technical constraints**: builds against the REAL backend (no-mock ruling);
  apply verbs/row chrome untouched (2026-12-07 rulings); vitest stubs at the
  api-client seam only.

## Task Batches

<!-- AI: review task batching; adjust goals/inputs/outputs per batch -->
5:- [ ] 1.1 `listTemplateExpandKeys(orderId, modality)` in `api/us-report-template.ts`; `bodyId`/`bodyName` on the console template types and `bodyId?` on the create/update bodies — verify the client tests assert paths/query/fields (extend the existing client test files)
9:- [ ] 2.1 `deriveExpandedKeys(tree, anchorKeys, keyword)` helper (search → folders of the filtered tree; anchor keys ∩ tree; else top-level folders one level) — verify the unit tests cover hit, no-hit, search, empty tree
10:- [ ] 2.2 `TemplatePanel` switches to controlled `expandedKeys` (re-derived on tree/anchorKeys/keyword/scope; manual toggles preserved between re-derivations) — verify `us-report-template-panel.test.tsx` covers the anchored chain, the one-level fallback, and search auto-expand
14:- [ ] 3.1 Fetch the expand keys by orderId alongside the tree load (degrade → []) and pass `anchorKeys` to the public-scope panel — verify `us-report-page.test.tsx` asserts the call and the prop
18:- [ ] 4.1 Directory drawer gains the optional 检查部位 select (公共 scope only; modality-matched enabled bodies) saving/clearing `bodyId`; folder tree rows echo the bound body name — verify `rep-temp-page.test.tsx` covers save, clear, 个人-scope hiding, tree echo

## Test Obligations

<!-- AI: identify behaviors requiring failing-test-first from scenarios above -->
- **Behaviors requiring failing-test-first**: `deriveExpandedKeys` rules (hit,
  no-hit one-level, search auto-expand, empty tree); `TemplatePanel` controlled
  expansion; page wiring (keys fetched by orderId, passed as anchorKeys, degrade
  → []); drawer body binding (save/clear/个人 hiding) + tree echo.
- **Required edge cases**: anchor keys not present in the current tree; empty
  tree; personal scope; keyword typing overriding manual expansions.
- **Regression-sensitive areas**: apply verbs/direct-apply behavior unchanged;
  tree row chrome (one-line flex ruling); existing client contracts.

## Execution Mode

- **Mode**: `Batch Inline`
- **Selection rationale**: 4 tasks, single module (lumen-web), no cross-module
  deps or risk indicators.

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
