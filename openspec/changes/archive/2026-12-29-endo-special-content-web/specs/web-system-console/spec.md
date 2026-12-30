# web-system-console — 部位示意图配置 Page (delta)

## ADDED Requirements

### Requirement: Body Map Configuration Page

The console SHALL render the 部位示意图配置 page (menu component `setting/body-map/index`,
route `/setting/body-maps`, `setting:bodymap:*` gating per the button-level permission
rule) against the real `/api/v1/setting/body-maps|lesion-tags` endpoints. The page SHALL
present the exam body tree as the left selection context (the console tree grammar) and,
for the selected body: the base-map preview with upload/replace and a 移除底图 action
(soft-delete — tags stay configured, the sketch stops rendering) following the
org-logo upload control pattern, and the lesion-tag list editor. The implementation SHALL
be preceded by a `frontend-design` UI prototype confirmed by the user (new-page rule;
static demo data, never through `src/api/`) — the confirmed prototype is
`docs/prototypes/endo-body-map.html`.

#### Scenario: Tree selection drives the editor

- **WHEN** a body node is selected in the left tree
- **THEN** the right side shows that body's base-map preview (upload/replace when
  permitted) and its live lesion tags — empty faces render as genuine empty states

### Requirement: Lesion Tag Editor with Coordinate Picking

The tag editor SHALL create/edit tags with: name, color from the three-token palette
BLUE/GREEN/AMBER only (red is reserved for clinical warning — the palette offers no red),
and dot coordinates picked by clicking the base-map preview (the click point maps to the
stored percentage coordinates; clicking again re-picks). Editing an existing tag re-picks
by clicking; deletion is the console delete affordance gated by its own permission. Tag
name uniqueness per body and the palette restriction surface the backend refusals as form
errors.

#### Scenario: Click sets the tag coordinate

- **WHEN** the operator clicks a point on the base-map preview while editing a tag
- **THEN** the tag's coordinate fields update to that point's percentages of the image and
  the preview renders the tag's color dot there

#### Scenario: Palette offers no red

- **WHEN** the color picker opens for a tag
- **THEN** exactly the 蓝/绿/琥珀 three options render — no red option exists
