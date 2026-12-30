# Proposal: report-save-template-to-panel

## Why
另存模板 semantically belongs to the template library ("current report → template tree"),
yet its entry sits in the bench tail tiles among document verbs (申请信息/危急上报/病理/
患者信息) — the only non-document action there, and an extra crowding item for the
narrow-viewport 更多 dropdown. Placing it beside the 公共/个人 scope switcher also makes
"save into the currently viewed library" legible from the button's position.

## What Changes
Move the save-as-template entry from the bench tail group into the template panel header
(`TemplatePanel`): a star icon button on the right end of the 公共/个人 Segmented row
(Tooltip 另存为模板, disabled via the panel's existing `readOnly`). The bench tail tile and
the narrow-viewport 更多 dropdown item are removed. The save modal, its form, and the
success close-loop (switch to 个人 + refresh the tree) are unchanged.

## Affected Stacks
- single-stack: lumen-web (shared `src/components/station/report/` — serves both the US and
  ENDO workbenches)

## Depends-On
- none - standalone

## Scope
- In scope: `src/components/station/report/TemplatePanel.tsx`,
  `src/components/station/report/index.tsx`, `src/test/us-report-page.test.tsx`
- Out of scope: the save modal's fields/styles (`us-save-template-modal`), the save API and
  payload, scope semantics, any other bench tail tile

## Success Criteria
- The bench tail renders 4 tiles (申请信息/危急上报/病理/患者信息); the 更多 dropdown carries
  the same 4 items — no 另存模板 anywhere in the bench.
- The template panel header star opens the 存为模板 modal; disabled when the panel is
  `readOnly`; existing save-flow tests pass from the new entry.

## Constraints
- Existing-page edit — no UI prototype round.
- No new API contract, no backend change; existing-page edit, 3 files → lightweight bypass.

## Risks
- Icon-only entry is less discoverable than the labeled tile → Tooltip 另存为模板 on a
  StarOutlined glyph (the icon the tile used) beside the scope switch it saves into.
