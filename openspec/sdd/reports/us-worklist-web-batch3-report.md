# Batch 3 Report — us-worklist-web（诊断列表页 + console-shell 动词增量）

Status: DONE (after the coordinator's 对齐修正 — the band now mirrors the CURRENT
registration grid grammar; original flex-band pass recorded below, superseded)

## 对齐修正 (2026-12-01, coordinator ruling + revised spec)

- The brief's "single wrapping flex band" was written against the pre-collapse
  registration band; the working tree's band (us-wide-band-collapse-web) is the live
  authority. Reworked BOTH files (page + tests) to the revised `web-us-station` spec:
- **Band**: ONE `repeat(auto-fill, minmax(380px, 1fr))` grid; the fields AND the
  action cell (查询/重置/我的查询/更多条件 toggle) share the grid — the action cell
  occupies the next free slot (the RCP plus-search pattern); controls flex:1 inside
  their cells; 4em label pin + token.fontSize labels (the band chrome unchanged).
- **Fields**: default six = 登记时间 · 检查室 · 检查号 · 患者姓名 · 就诊卡号 · 患者来源
  (the relabeled IN-set multi-select, NOT 来源); extras behind 更多条件 (collapsed
  default) = 检查时间 anchor (empty default, allowClear=false + presets) · 检查项目 ·
  申请时间 · 申请医生 · 申请科室 · 报告医生 · 报告时间 — every field a LIVE wire param,
  the report pair truthful-empty per the registration band; 影像号/patientId is OFF
  the band and off the wire (the 2026-12-01 row ruling).
- **Default scope**: createTime pair = TODAY bounds (the day query IS create_time;
  the 登记时间 pair owns the shared-date default — the default lives in the filters
  state since this page has no external datenav, so a user-clear is an honest
  不过滤 and 重置 restores today); the anchor pair rides empty.
- **我的查询**: SAVED_FILTER_KEYS keeps ALL FOUR range pairs (the registration's
  exclusion reason — the external datenav day — does not apply here; the saved
  payload must reproduce the band window). `status` stays outside (chips own it).
- **Tests**: 8 cases now — default mount (createTime today + anchor empty + the
  six-field vocabulary + extras collapsed) / chips six + 诊断中 IN-set refetch /
  检查室+患者来源 commit ARRAYS on the wire / 更多条件 expand-collapse round-trip
  (extras live inputs, values survive the fold) / 诊断 navigation (no mutation) /
  重置 restores defaults (arrays cleared, today restored, chips untouched) / dead
  verbs + removed 影像号 absent (wire patientId undefined) / 我的查询 popover.
  jsdom notes: RangePicker aria-label lands on BOTH inputs (getAllByLabelText),
  multi-select options ride the house mouseDown + `.ant-select-item-option[title]`
  recipe.

## RED / GREEN (tasks 3.1 → 3.2)

- RED evidence (original pass, module missing):
  `Error: Failed to resolve import "@/pages/us/worklist"` — exit 1. /tmp/worklist-red.log
- GREEN final: `npx vitest run src/test/us-worklist-page.test.tsx` — **8 passed / 8**,
  exit 0. /tmp/worklist-align3.log
- L1: `pnpm build` — **exit 0** (tsc --noEmit over src type-checks the unreferenced
  page; route registration belongs to batch 2). /tmp/worklist-build4.log
- Consumer re-runs after the console-shell edit: worklist + console-shell.test +
  ops-icons.test — 22/22, exit 0.

## Files

- NEW `lumen-web/src/test/us-worklist-page.test.tsx` (8 tests)
- NEW `lumen-web/src/pages/us/worklist/index.tsx` (the page)
- EDIT `lumen-web/src/pages/system/console-shell.tsx` — ACTION_ICONS `enter:
  ArrowRightOutlined` + comment; the change's single allowed existing-file change
- NOT touched: router.tsx / menu-paths.ts (batch 2), registration page (frozen), any
  lumen-sev file, openspec specs. loop-state/tasks.md M entries pre-date this batch.

## Contract conformance

- Nine columns in order; 诊断医生 constant '—' with the report-domain comment; ops
  right-pinned icon-only with exactly one 诊断 action (ConsoleAction icon="enter").
- dict-1031 via imported `usOrderStatusLabels/usOrderStatusFallbackLabels` (never a
  private label map); hueChipColors + savedFilterValue/applySavedQuery duplicated
  per design D5 (repeat, don't lift from the frozen registration page).
- 患者信息 two-line cell = the registration wide anatomy (name bold + 性别·年龄 L1;
  mono cardNo·来源 + 急红块 L2); 来源 ALSO rides its own column (twice by contract).
- Viewport: the table card is flex:1/minHeight:0 and scrolls inside itself; sticky
  head, pinned ops + left shadow, injected hover fill — the us-otable grammar.
- Empty state 当日暂无诊断单; ConsolePagination (共 N 条, nothing at 0 单).

## Residual deviations (deliberate, commented in-code)

1. **Patient cell sizes**: the original hard-contract parenthetical「姓名20px/性别·
   年龄16px」repeats the prototype's CSS, which the 2026-11-30 ruling demoted («原型
   里的 CSS 值以登记页实现为准») — mirrored the registration wide patient cell. One-line
   tweak if the 20/16px reading is wanted.
2. **createTime default in state**: the registration band falls back to the datenav
   day per-render/load; the worklist has no datenav, so today lives IN the filters
   state (identical observable default/reset behavior; a cleared 登记时间 pair is an
   honest 不过滤 instead of a hidden today re-query).
3. Test fixtures carry the real dict-code gender tokens (100401/100402) and stub
   `listFilters → []` in beforeEach (the registration test family's seam stub).

## Notes

- One pre-existing unrelated failure in the full suite (menus-page 「用户权限」filter
  test) present before any of my edits — not this batch's footprint; untouched.
- Batch 2 must register the lazy route `us/worklist/index` → `/us/worklist` (plus the
  `/us/diagnosis` inline stub); the page needs the Router context only under the real
  router (the test mocks useNavigate).
