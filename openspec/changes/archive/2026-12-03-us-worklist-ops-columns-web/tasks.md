# Tasks — us-worklist-ops-columns-web

> GATE: start ONLY after `us-order-type-body-projection` is user-verified (the columns
> build against the REAL projected rows). TDD: each behavior task pairs a failing test.
> Tests run from `lumen-web/` (`npx vitest run <files>`; output to file, report counts).

## 1. Column surgery (both pages — TDD order: test first per page)

- [x] 1.1 RED: worklist DEFAULT_ORDER/type-body/merge assertions — the new order
  `…examTime → examType(100 居中) → examBody(120 左) → items …` and the tail
  `…applyTime → applyDocDept(160)`; stored-seed relative-order assertions follow
- [x] 1.2 GREEN: `WORKLIST_COLUMNS` surgery + `wideCellStyle`/`wideCellContent` mappings
  (`examType` centered family; `examBody` left secondary ink; `applyDocDept` two-line
  cardNo grammar; null → blank) + prefs key bump `us-worklist.columns.v1` → `v2`
- [x] 1.3 RED→GREEN: the SAME surgery on `us/registration/index.tsx` (WIDE_COLUMNS +
  cell mappings + `us-registration.columns.v2` → `v3`) with its test suite updated;
  the registration table renders the projected fields identically
- [x] 1.4 `UsOrderView` types += `examType?: string | null` / `examBody?: string | null`
  (typed from the backend view — no invented fields)

## 2. Worklist ops column (RCP grammar)

- [x] 2.1 RED: the ops trio — 诊断 renders the report-doc glyph (aria 诊断), 影像
  (aria 影像), 更多 opens the click popover listing 申请单 + 下载影像 (icon+tooltip,
  RCP order); ops width 120
- [x] 2.2 GREEN: the ops cell markup — three glyphs, `EllipsisOutlined` popover
  (click), `FileTextOutlined`/`EyeOutlined`/`DownloadOutlined` per the design; the
  `enter` arrow departs this verb (the `ACTION_ICONS.enter` key stays untouched)
- [x] 2.3 RED→GREEN: click semantics — 影像/下载影像 `message.info` hints (no
  navigation/no mutation); 申请单 opens the read-only row-facts modal (absent values
  blank; close-only footer); 诊断 keeps the `/us/diagnosis?orderId=` navigation

## 3. Verify

- [x] 3.1 The two page suites green + `pnpm build` type-clean; log to file, report counts
- [x] 3.2 Real-backend pass: both pages render the type/body/merged columns from the
  live projected rows (no mock layer — the coordination gate)
- [x] 3.3 `/opsx:verify` → verify.md (both changes PASS before the batch archive)
