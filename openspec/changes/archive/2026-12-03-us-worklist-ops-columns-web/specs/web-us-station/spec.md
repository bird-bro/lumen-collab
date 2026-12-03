# Spec Delta — web-us-station (us-worklist-ops-columns-web)

## ADDED Requirements

### Requirement: Worklist Ops Column Actions

The `/us/worklist` ops column SHALL render the RCP diagnose grammar (2026-12-02 user
ruling; refines the Worklist Page requirement's ops paragraph — for the named verbs the
render+hint ruling SUPERSEDES the dead-verb default): the visible pair 诊断 (the RCP
report-document glyph mirror) + 影像, plus the 更多 trigger opening a click Popover
hosting the collapsed 申请单 + 下载影像, each action icon-only (glyph + Tooltip) — the
ops column widens 76 → 120 for the three glyphs.

#### Scenario: The ops column renders the RCP trio

- **WHEN** a row renders
- **THEN** the ops cell carries 诊断 / 影像 / 更多 as icon-only tooltip'd glyphs, and
  the 更多 popover lists 申请单 and 下载影像 (icon+tooltip rows, RCP order — 申请单
  first)
- **AND** the 诊断 glyph is the report-document mirror (the enter-arrow supersession,
  user ruling 2026-12-02)

#### Scenario: Unbuilt image-domain actions hint instead of dead-ending

- **WHEN** the user clicks 影像 or 下载影像
- **THEN** the page shows an informational message that the image domain opens with its
  future proposal — no navigation, no list mutation, no fabricated success

#### Scenario: 申请单 opens the read-only row-facts modal

- **WHEN** the user clicks the popover's 申请单 action
- **THEN** a read-only modal renders the row's facts: 申请科室/申请医生/申请时间 + the
  patient identity + 检查项目 + 检查号 + 检查室/检查时间 + 临床诊断, absent values
  rendering blank (no filler), and closing returns to the list untouched

### Requirement: Wide Table Type and Body Columns

Both station wide tables (`us/registration` wide state, `us/worklist`) SHALL render
检查类型 (100, the centered family) → 检查部位 (120, left, secondary ink) after
检查时间 and BEFORE 检查项目 (the RCP column order, user ask 2026-12-02), reading the
backend-projected `examType`/`examBody` row fields verbatim — the frontend NEVER joins
the item catalog (no catalog read, no dict read; the token renders as-is).

#### Scenario: The columns ride the projection

- **WHEN** a row carries non-null projected values
- **THEN** 检查类型 renders the aggregate string centered and 检查部位 renders it
  left-aligned in secondary ink, multi-item 「、」 aggregates shown verbatim
- **AND** a null projection renders a blank cell (never a fabricated type or a dash
  filler), and the column-settings popovers offer the two new keys with the pinned
  order preserved

### Requirement: Apply Doctor and Dept Merged Column

Both station wide tables SHALL merge 申请医生 + 申请科室 into ONE column labeled
申请医生/科室 (160) — the 就诊卡号/住院号 merged-column grammar: line 1 the doctor
(default ink, ellipsis+title), line 2 the department (16px tertiary) — retiring the two
single-value columns; the row tail reads 申请时间(200) → 申请医生/科室(160).

#### Scenario: The merged column renders both facts on two lines

- **WHEN** a row carries apply doctor and/or department values
- **THEN** the cell renders the doctor on line 1 and the department on line 2 (each
  line absent when its value is absent), and the column-settings model carries the
  merged column under ONE key with the old pair's keys retired
- **AND** the column-preference storage keys BUMP (`us-registration.columns.v2` → `v3`,
  `us-worklist.columns.v1` → `v2`) — stored records degrade to the new defaults
  without a manual reset
