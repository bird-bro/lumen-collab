# Tasks

## 1. Typed clients (lumen-web)

- [x] 1.1 `listTemplateExpandKeys(orderId, modality)` in `api/us-report-template.ts`; `bodyId`/`bodyName` on the console template types and `bodyId?` on the create/update bodies — verify the client tests assert paths/query/fields (extend the existing client test files)

## 2. Template panel controlled expansion (lumen-web)

- [x] 2.1 `deriveExpandedKeys(tree, anchorKeys, keyword)` helper (search → folders of the filtered tree; anchor keys ∩ tree; else top-level folders one level) — verify the unit tests cover hit, no-hit, search, empty tree
- [x] 2.2 `TemplatePanel` switches to controlled `expandedKeys` (re-derived on tree/anchorKeys/keyword/scope; manual toggles preserved between re-derivations) — verify `us-report-template-panel.test.tsx` covers the anchored chain, the one-level fallback, and search auto-expand

## 3. Report page wiring (lumen-web)

- [x] 3.1 Fetch the expand keys by orderId alongside the tree load (degrade → []) and pass `anchorKeys` to the public-scope panel — verify `us-report-page.test.tsx` asserts the call and the prop

## 4. Console directory anchor (lumen-web)

- [x] 4.1 Directory drawer gains the optional 检查部位 select (公共 scope only; modality-matched enabled bodies) saving/clearing `bodyId`; folder tree rows echo the bound body name — verify `rep-temp-page.test.tsx` covers save, clear, 个人-scope hiding, tree echo

## Workflow follow-up

- Archive after both registered changes verify PASS — batch archive with `us-template-body-expand-sev` (coordination doc `openspec/coordination/us-template-body-expand.md`).
