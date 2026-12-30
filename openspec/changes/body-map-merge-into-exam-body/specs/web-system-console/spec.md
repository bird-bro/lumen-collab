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

The 检查部位 page SHALL carry a 示意图 row action on every body node, gated by
`setting:bodymap:list`, opening a drawer (540-width drawer-form family, mask=false,
close button top-right) that edits that body's base map and lesion tags against the
real `/api/v1/setting/body-maps|lesion-tags` endpoints. The drawer SHALL present, for
the selected body: the base-map preview with upload/replace and a 移除底图 action
(soft-delete — tags stay configured, the sketch stops rendering) following the
org-logo upload control pattern, and the lesion-tag list with create/edit/delete
gated by their `setting:bodymap:*` permissions. Empty faces (no base map yet) render
as genuine empty states. The standalone 部位示意图配置 page, its route
`/setting/body-maps` and its menu-paths mapping SHALL retire.

#### Scenario: 示意图 action opens the per-body drawer

- **WHEN** the operator picks 示意图 on a body row
- **THEN** the drawer opens for that body showing its base-map preview (upload/replace
  when permitted) and its live lesion tags — empty faces render as genuine empty states

#### Scenario: Base map removal keeps tags

- **WHEN** 移除底图 is confirmed in the drawer
- **THEN** the base-map row soft-deletes, the tags stay listed in the drawer, and the
  report sketch stops rendering for that body (no-base-image-no-render ruling)
