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

- **Change name**: us-registration-wide-web
- **Problem to solve**:
The `/us/registration` wide-list state landed from the v2 prototype with four messes the user
named (2026-11-27; prototype authority `docs/prototypes/us-registration-wide-list.html`, 拍板
01-07 all settled): query conditions (two raw datetime text inputs, buttons drifting with
flex-wrap, 我的查询 as a distant Modal, the save entry scattered as a 4th button), field display
(emergency double-channelled, a 88px pregnancy column 95% '—', a 类别 column the user says does
not exist as a field), iconography (literal ⚙ ★ ▾ ▴ glyphs inside controls), and layout (two
stacked tinted bands). The card-flow COMPACT state is frozen (us-rail-card-v2, 2026-11-26) and
untouched. The backend counterpart `us-order-query-extend` lands the anchor predicate + 检查室

<!-- AI summary: the wide state alone is reworked to the approved prototype — a
two-layer query zone (检查时间 RangePicker + presets / 姓名 / 检查号 + 查询/重置; 更多条件
five keys incl. the new roomId), the 9-column table (patient two-line cell, anchor+audit
time columns, hue stripe), the drag-sort column-settings popover ({order, hidden} in
localStorage), the my-queries popover, and full icon componentization. -->
- **In scope**: `src/pages/us/registration/index.tsx` wide-state branches only; the
  `us-orders` query type (+roomId); the columns localStorage record shape (`{order, hidden}`);
  the page test family extensions.

- **Out of scope**: the compact card flow + bench form + dialogs (frozen); no shared
  component extraction; no mock layer; no report-domain columns/conditions; no backend
  work (us-order-query-extend lands first).

## Approved Behavior

<!-- AI: review and confirm these verification scenarios -->
- `specs/web-us-station/spec.md`
5:### Requirement: Order List
64:#### Scenario: List renders with state and identity
84:#### Scenario: The card anatomy carries the v2 layout
102:#### Scenario: The card keeps one icon and one bold discipline
111:#### Scenario: The wide table carries the 9-column rework
131:#### Scenario: The wide query zone layers 常驻 and 更多条件
146:#### Scenario: Column settings drag-sort, hide, and reset
162:#### Scenario: Status chips carry the meter and multi-select
174:#### Scenario: The rail quick-search narrows the list and the meter
185:#### Scenario: Wide conditions compose through the query zone
192:#### Scenario: 我的查询 opens as a popover with the save entry absorbed
203:#### Scenario: The wide state keeps the icon discipline


## Design Constraints

- **Architecture/Decisions**:
- **D1 — RangePicker over two Inputs**: one `DatePicker.RangePicker` (date granularity,
  `presets` = 今天/昨天/近7天/近30天, `allowClear` off), value derived from a single
  `applyRange` state; on change the frontend completes `00:00:00 00:00:00`/`23:59:59`
  into the existing `applyTimeStart`/`applyTimeEnd` filter fields — zero contract change,
  the landed default (today) and the datenav date-sharing behavior carry over.
- **D2 — query zone as one band + two rows**: Band A (chips + autorefresh, tinted, landed)
  stays; Band B (query zone) is ONE white `qzone` with the 常驻 row and the conditional
  更多条件 row; 查询/重置 sit directly after the 常驻 fields; 我的查询 + 更多条件 ride
  `margin-left: auto`. The landed per-condition `clamp`/150px widths go — each control
  gets the prototype's fixed width (inputs 140–150, range 224, selects 140–150); the
  filter-row small-density ruling (form-control-height-parity) holds for all controls
  uniformly.
- **Technical constraints**:
- TypeScript strict, antd 5 components first, design tokens (no ad-hoc hex); builds run
  `pnpm test` / `pnpm build` from `lumen-web/`; tests stub API client modules at the seam
  (`vi.mock('@/api/...')`); the backend must be reachable for manual visual passes (no
  mock layer — ruling 2026-11-05); the jsdom rulings apply (picker
  open→change→Enter commit, overlay-close behavior assertions).

## Task Batches

<!-- AI: review task batching; adjust goals/inputs/outputs per batch -->
5:- [ ] 1.1 Red: `us-registration-page.test.tsx` — the wide state renders the 常驻 row (检查时间 RangePicker defaulting to today / 患者姓名 / 检查号 + 查询/重置) with 我的查询 + 更多条件 pinned right; expanding 更多条件 reveals 影像号/患者类型/检查室/检查项目/就诊卡号; the range picker completes full-day bounds into the query params (anchor semantics asserted via the param values, backend-side per us-order-query-extend)
6:- [ ] 1.2 Green: rebuild the `rail-xhead` branch as the single white qzone (design D2); add the `presets` RangePicker (design D1); wire `roomId` into the page/count query types (`src/api/us-orders`)
7:- [ ] 1.3 The preset click sets the range; 重置 clears to the default-today range (the datenav shared date state untouched)
11:- [ ] 2.1 Red: the wide table renders exactly the 9 columns; the patient cell reads two lines (line 1 = 姓名 性别 年龄, line 2 = 卡号 来源 + the red 急 AFTER the source; no patId in the cell); the 检查项目 cell carries the cyan pregnancy suffix; the two time columns read anchor vs audit; the row stripe rides the dict hue (CANCELLED hatch + dim); sticky header present; no 类别/孕检/急诊 columns
12:- [ ] 2.2 Green: rework the wide `<table>` branch per design D3/D7 (keyed columns, stripe helper lifted from the card derivation)
13:- [ ] 2.3 The 列设置 Dropdown items sync to the 8 hideable keys (类别/孕检 gone, 创建时间 in)
17:- [ ] 3.1 Red: the ops header renders `SettingOutlined`; the popover shows the 显示段 (HolderOutlined handles, 患者 LockOutlined fixed) + 隐藏段 + 重置; dragging reorders the table columns; toggling moves rows between sections and hides/shows columns; the state persists as `{order, hidden}` and rehydrates (absent order → default)
18:- [ ] 3.2 Green: build the popover per design D3/D4 (HTML5 DnD, page-local, no drag library); replace the landed show/hide-only Dropdown
19:- [ ] 3.3 Reset restores the default order/visibility and re-renders
23:- [ ] 4.1 Red: the trigger is `StarOutlined`-iconed; clicking opens a popover listing saved filters (default star, 设默认/删除, ＋保存当前条件 footer with `SaveOutlined`); applying a saved search composes the conditions; the landed Modal-list entry and the top-level 保存条件 button are gone; the save-name Modal survives behind the footer
24:- [ ] 4.2 Green: swap the Modal-list for the popover (design D5); persistence calls unchanged
28:- [ ] 5.1 Red: no wide-state control carries ⚙/★/▾/▴ literals; 查询/重置/更多条件/列设置/我的查询/保存当前条件 render the mapped icon components (design D6); the 更多条件 chevron rotates when open
29:- [ ] 5.2 Green: swap the glyphs; extend the DOM assertions
33:- [ ] 6.1 `pnpm test` green (page family + the full suite); `pnpm build` green
34:- [ ] 6.2 Visual pass against the prototype (1366×768 included); `openspec verify` L1/L2/L3 — verify.md overall PASS

## Test Obligations

<!-- AI: identify behaviors requiring failing-test-first from scenarios above -->
- **Behaviors requiring failing-test-first**: the two-layer query zone (常驻/更多条件
  layering + full-day bound completion + roomId param), the 9-column anatomy (two-line
  patient cell, two time columns, stripe), the column-settings drag/toggle/reset with
  `{order, hidden}` persistence, the my-queries popover entry, the icon discipline.
- **Required edge cases**: absent/legacy columns record (no `order` key) → default order;
  cancelled row stripe (hatch + dim, no cancel action); 占位 row's patient cell (dashed
  tag line 1, 急 on line 2); 更多条件 collapse leaves buttons unmoved; preset click sets
  the range; 重置 restores default-today.
- **Regression-sensitive areas**: the compact card scenarios carried verbatim (anatomy,
  icons/bold discipline, chips meter, rail quick-search) — the existing page tests must
  stay green untouched.

## Execution Mode

- **Mode**: `SDD`
- **Selection rationale**: 6 task groups / 15 tasks in ONE file but spanning five behavior
  families (query zone, columns, drag popover, my-queries, icons) with a shared state
  record migration ({order, hidden}) — the SDD ledger keeps the cross-family progress
  auditable and the user reviews per family against the prototype.

## Verification Dimensions

| Dimension | Status | Findings |
|:--|:--|:--|
| Completeness | Pending | - |
| Correctness | Pending | - |
| Coherence | Pending | - |

**Overall**: Pending

## Review Gates

- **Mandatory review points**: the compact-state branches stay behavior-identical (the
  frozen card flow is the regression wall); the columns localStorage reader is
  backward-compatible with the landed show/hide-only record; the wide query zone consumes
  the REAL backend (roomId arrives via us-order-query-extend — no stubs).
- **Blocking categories**: any compact/bench-form edit; any mock serving page data; a
  drag library dependency (HTML5 DnD per design D4); literal glyphs returning to
  controls.

## Escalation Rules

- **When to rewind to proposing**: new scope appears; key design assumption wrong; interfaces change materially
- **When NOT to continue**: contract intent lock no longer matches proposal scope
