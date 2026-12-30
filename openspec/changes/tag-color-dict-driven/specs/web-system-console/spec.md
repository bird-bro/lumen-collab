# Spec Delta — web-system-console

## MODIFIED Requirements

### Requirement: Lesion Tag Editor with Coordinate Picking

The tag editor SHALL create/edit tags with: name, color rendered from the 标记颜色
dictionary (`useDictItems(TAG_COLOR_DICT_ID)`) as EIS-style swatches — the color IS the
control (a 20px round swatch in the value's token hue) and selection shows as an offset
ring in the swatch's own hue, never a filled button that masks the color; red is absent
from the seeded dictionary and stays reserved for clinical warning. The swatch strip
degrades to a neutral face when the dictionary fails to load rather than inventing
colors. Dot coordinates are picked by clicking the base-map preview (the click point
maps to the stored percentage coordinates; clicking again re-picks). Editing an
existing tag re-picks by clicking; deletion is the console delete affordance (icon
verb) gated by its own permission. Tag name uniqueness per body and the palette
restriction surface the backend refusals as form errors.

#### Scenario: The swatch strip renders the dictionary palette

- **WHEN** the tag editor opens with the `tagColor` dictionary loaded
- **THEN** one swatch renders per live dictionary value in the dictionary's order,
  each a round swatch in its value's hue — the legacy BLUE/GREEN/AMBER keep their
  theme tokens

#### Scenario: Palette offers no red

- **WHEN** the color picker renders for a tag
- **THEN** no red swatch exists (the seeded 标记颜色 dictionary carries no red entry)

#### Scenario: Click sets the tag coordinate

- **WHEN** the operator clicks a point on the base-map preview while editing a tag
- **THEN** the tag's coordinate fields update to that point's percentages of the image
  and the preview renders the tag's color dot there
