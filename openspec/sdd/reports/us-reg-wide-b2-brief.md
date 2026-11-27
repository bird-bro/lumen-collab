# Brief — us-registration-wide-web Batch 2: 宽表 9 列重组 (tasks 2.1–2.3 + carry-over 1.4)

Change: `openspec/changes/us-registration-wide-web` (SDD, frontend only). Work from repo root;
all edits under `lumen-web/`. Do NOT commit (the coordinator commits after review).
Batch 1 (query zone) is committed — pull its shape from HEAD, do not redo it.

## Task A (carry-over, do FIRST): task 1.4 meter parity (TDD)
- Red: `loadCounts` (in `lumen-web/src/pages/us/registration/index.tsx`) currently sends only the
  date range + keyword to `statusCounts`. Write a failing test asserting the statusCounts call
  carries the COMPOSED conditions the page query sends: the five snapshot/jsonb keys
  (patientName/patientId/patientSource/cardNo/examItemName) + `roomId` + the SAME effective anchor
  range (the same empty-fields fallback the page query uses — `filters.applyTimeStart/End` when
  set, else the activeDate full-day bounds).
- Green: extend `loadCounts`'s statusCounts arg accordingly (keep the keyword behavior; the
  backend endpoint already accepts every key — us-order-query-extend landed the shared builder).

## Task B: tasks 2.1–2.3 — the wide table 9-column rework (TDD)
### Red (2.1) — assert via the mocked pageOrders rows in the wide state:
1. exactly NINE headers: 患者 / 检查项目 / 检查室 / 状态 / 检查号 / 检查时间 / 创建时间 /
   临床诊断 / 操作 — NO 孕检/急诊/类别 headers.
2. the patient cell renders TWO lines: line 1 = 姓名 + 性别·年龄 (NO visit source, NO patId/P…);
   line 2 = 就诊卡号 + 来源 + the red 急 AFTER the source for emergency rows (assert DOM order:
   the source text precedes the 急 glyph within line 2). A 占位 row (snapshot name null) renders
   line 1 as 无名氏 (dimmed) + a dashed 占位 tag, line 2 without cardNo.
3. the 检查项目 cell carries the cyan pregnancy suffix (e.g. `· 中晚孕28周`) when
   pregnancyStatus is set; no standalone 孕检 cell exists.
4. TWO time columns: 检查时间 = the anchor (bookingTime when set, else createTime; the card's
   `formatStamp(..., 'YYYY-MM-DD HH:mm')` read) and 创建时间 = createTime — a 现场单 row shows
   the same value in both (the honest data shape, 拍板 03-C); a 预登记单 row shows bookingTime in
   检查时间 and createTime in 创建时间.
5. each wide row carries the status-hue stripe: a `data-stripe` attribute riding the dict-1031
   hue (the card's derivation semantics: blue/green/amber/red per the hue map; CANCELLED rows
   `data-stripe="hatch"` + the row dimmed at reduced opacity); sticky header (thead th pinned) +
   hover fill.

### Green (2.2) — design D3/D7:
- **D7 time columns**: 检查时间 = `formatStamp(row.bookingTime || row.createTime, 'YYYY-MM-DD HH:mm')`;
  创建时间 = `formatStamp(row.createTime, 'YYYY-MM-DD HH:mm')`. (The real VO carries only the
  booking START — no slot range on the wire; the prototype's range display is demo-only.)
- **D3 keyed columns**: give every column a key (patient/items/examRoom/status/accessionNo/
  examTime/createTime/note + the pinned ops column); render from the key list so batch 3's drag
  reorder can slot in. Keep the hand-built `<table>` (the ConsoleTable swap is NOT this change).
- The row stripe helper (`rowStripe(row)`) mirrors the card's stripe derivation (hue map +
  CANCELLED hatch) — DUPLICATE the small pure logic into a wide-branch helper; do NOT edit the
  frozen compact branch to share it.
- Patient cell facts: reuse the card's genderAge derivation pattern (`resolveDictLabel` over
  genderItems + snapshot.age); source = snapshot.patientSource as plain tertiary text;
  emergency = the red 急 glyph (the landed `emgTag` style is fine — positioned in line 2).
- Sticky header: `thead th` position sticky + background so it pins inside the scroll container;
  hover fill on rows (follow the landed `us-ocard` hover mechanism — a class + the page's style
  injection, or an existing pattern; no new global file).
- 取消登记 action column stays the landed ConsoleAction `cancel` / em-dash per live state.

### (2.3) 列设置 items sync:
The landed columns Dropdown (⚙ + menu) syncs to the 9-column reality: REMOVE the 孕检/急诊
items, ADD 检查时间; keep the landed show/hide mechanics unchanged (batch 3 replaces the whole
Dropdown with the drag popover). The localStorage record keeps working (the removed keys'
stored entries are harmless orphans).

## House rulings
- Frozen: Band A chips, the qzone (batch 1), the compact branches, the bench form, the dialogs.
- antd icons only (this batch adds NO new glyphs — the ⚙ literal stays until batch 5 swaps it to
  SettingOutlined? NO — batch 5 owns ALL glyph swaps; leave ⚙ as landed).
- Tokens, no hex; tests stub at the seam (vi.mock), real-behavior assertions via mocked args.
- The delta anchors for this batch: spec scenario「The wide table carries the 9-column rework」
  (all four AND-clauses) — re-read it before coding.

## Verify
- `cd lumen-web && pnpm test -- --run us-registration-page` → log to /tmp/us-web-b2-*.log;
  RED evidence first, GREEN after; `pnpm exec tsc --noEmit` exit 0. No full suite (batch 6).

## Report
Write `openspec/sdd/reports/us-reg-wide-b2-report.md` (<80 lines): what/implemented, RED/GREEN
commands + exits + counts, files changed (file:line), self-review, concerns.
Reply status line: DONE | DONE_WITH_CONCERNS | BLOCKED | NEEDS_CONTEXT.
