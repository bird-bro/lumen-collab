# Spec Delta — web-system-console

## REMOVED Requirements

### Requirement: Body Map Configuration Page

The console SHALL NO LONGER render a standalone 部位示意图配置 page (menu component
`setting/body-map/index`, route `/setting/body-maps`) — the body-map editor merges
into the 检查部位 page.

**Reason**: merged per user ruling 2026-12-30 (行操作抽屉形态) — the standalone page
duplicated the body tree and the modality switcher of the 检查部位 page, and its
C-page menu row rendered as a stray label-less entry directly under the 设置 L1.

**Migration**: the body-map editor now opens from the 检查部位 page's 示意图 row
action — see the ADDED requirement「Body Map Editor on the Exam Body Page」. The
lesion-tag editor mechanics survive unchanged (the existing「Lesion Tag Editor with
Coordinate Picking」requirement keeps governing them, now inside the drawer).

#### Scenario: The standalone page retires

- **WHEN** the console renders after the menu-merge migration with a freshly
  dispatched menu tree (re-login)
- **THEN** no 部位示意图配置 entry exists under 设置 and `/setting/body-maps`
  resolves to no page
- **AND** the same editing surface is reachable from the 检查部位 page's 示意图
  row action

## ADDED Requirements

### Requirement: Body Map Editor on the Exam Body Page

The 检查部位 page's 编辑部位 drawer SHALL carry a 示意图配置 entry — visible ONLY when
editing an EXISTING body (a body being created has no id to hang a base map on) —
opening a 720-wide Modal (the pathology-dialog family) that edits that body's base map
and lesion tags against the real `/api/v1/setting/body-maps|lesion-tags` endpoints. The
Modal SHALL present a two-pane layout: the base-map pane with upload/replace and a
移除底图 action as OVERLAY controls on the image itself (no header band, no timestamp
echo; soft-delete — tags stay configured, the sketch stops rendering), and the
lesion-tag pane with the tag list (selected-row chrome) and an INLINE tag form (name,
BLUE/GREEN/AMBER palette, sort) — no second-level drawer. Coordinate placement follows
the EIS interaction: with the inline form open a base-map click stages the pending
coordinate; with a plain selected row a base-map click repositions that tag immediately
(the save body is the full tag row — coordX/coordY stay @NotNull). Empty faces render
as genuine empty states. The standalone 部位示意图配置 page, its route
`/setting/body-maps` and its menu-paths mapping SHALL retire.

#### Scenario: The edit drawer's 示意图配置 entry opens the per-body modal

- **WHEN** the operator picks 示意图配置 in the 编辑部位 drawer of an existing body
- **THEN** the modal opens for that body showing its base-map preview (upload/replace
  when permitted) and its live lesion tags — empty faces render as genuine empty states

#### Scenario: Selecting a tag row and clicking the base map repositions it

- **WHEN** a tag row is selected in the modal and the base map is clicked
- **THEN** the tag's coordinates update to the click point's percentages and save
  immediately (no form round-trip)

#### Scenario: Base map removal keeps tags

- **WHEN** 移除底图 is confirmed in the modal
- **THEN** the base-map row soft-deletes, the tags stay listed, and the report sketch
  stops rendering for that body (no-base-image-no-render ruling)
