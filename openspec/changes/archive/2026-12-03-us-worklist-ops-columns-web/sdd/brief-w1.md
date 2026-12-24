# Brief — Batch W1: wide-table column surgery (tasks 1.1–1.4)

Change: `us-worklist-ops-columns-web` (design D4–D6; coordination
`openspec/coordination/us-worklist-ops-columns.md` AD-7/AD-8). The backend projection
(`us-order-type-body-projection`, user-verified 2026-12-03) already ships
`examType`/`examBody` on every order row — the UI consumes row facts VERBATIM, never a
frontend catalog read, never a dict read. The two pages MIRROR each other by convention
(same surgery twice, never a shared import). TDD per task; the frontend test command is
plain vitest (no backend).

## Tasks

- 1.1 RED: worklist `src/test/us-worklist-page.test.tsx` — DEFAULT_ORDER-derived
  assertions follow the new order; the stored-seed relative-order tests write the NEW
  prefs key (old keys must now be IGNORED — bump means fresh defaults win, no migration
  code).
- 1.2 GREEN: `src/pages/us/worklist/index.tsx` — WORKLIST_COLUMNS surgery (below) +
  `wideCellStyle`/`wideCellContent` mappings + `COLUMNS_KEY` bump
  `us-worklist.columns.v1` → `v2`.
- 1.3 RED→GREEN: the SAME surgery on `src/pages/us/registration/index.tsx`
  (`WIDE_COLUMNS` + cell mappings + `us-registration.columns.v2` → `v3`) with
  `src/test/us-registration-page.test.tsx` updated.
- 1.4 `src/api/us-orders.ts` `UsOrderView` += `examType?: string | null` /
  `examBody?: string | null` (typed from the backend view; javadoc: the catalog-joined
  display projection).

## The new column order (BOTH pages — single source: the page's own defs array)

Current: `patient, status, patId, createTime, examRoom, accessionNo, examTime, items,
cardNo, registrar, reportTime, reportDoc, note, applyTime, applyDoctor, applyDept`
(+ pinned-last `ops` in the table markup, never in the defs).

New: insert `examType` + `examBody` between `examTime` and `items`; merge
`applyDoctor`+`applyDept` into ONE `applyDocDept`:

```
patient(220) · status(110) · patId(160) · createTime(175) · examRoom(130) ·
accessionNo(160) · examTime(175) · examType(100) · examBody(120) · items(280) ·
cardNo(200) · registrar(120) · reportTime(175) · reportDoc(120) · note(190) ·
applyTime(200) · applyDocDept(160)
```

Every column keeps the `width + minWidth` double-pin floor idiom.

## Cell grammar (the pages' existing switch idiom — mirror, don't invent)

- `examType` → the CENTERED family exactly like `examRoom`/`examTime`:
  `{ ...tdStyle, textAlign: 'center', whiteSpace: 'nowrap', color: token.colorTextSecondary }`;
  content = `row.examType ?? ''` — blank when null (NO em-dash filler), the raw token
  renders as-is (dict-1024 values ARE the tokens; US station reads a constant US — accepted).
- `examBody` → the left secondary-ink family (like the old apply pair):
  `{ ...tdStyle, color: token.colorTextSecondary }`; content = `row.examBody ?? ''`.
- `applyDocDept` → the `cardNo` merged-column grammar: base
  `{ ...tdStyle, whiteSpace: 'nowrap', color: token.colorTextSecondary }`; L1 = the
  doctor `<div>` default ink with `overflow/ellipsis/whiteSpace` + `title` guard, L2 =
  the department `<div style={{ fontSize: 16, color: token.colorTextTertiary, marginTop: 2 }}>`;
  either line absent when its value is absent (render NOTHING for an absent line).
- Retire the old `applyDoctor`/`applyDept` cases from BOTH switches.

## Column-prefs mechanics (the batch-3 model — already in both pages)

- `COLUMNS_KEY` bumps; `COLUMN_LABELS`/`COLUMN_BY_KEY`/`DEFAULT_ORDER`/`HIDEABLE_KEYS`
  are DERIVED from the defs array — the new keys flow into the settings popovers
  automatically. `normalizeOrder` keeps pinning `patient` at slot 0. The
  `readColumnPrefs` legacy flat-map migration stays as-is (it keys off the NEW key now,
  so old-key records simply never match — the bump IS the migration).
- The worklist settings popover, drag DnD, toggle/reset — NO model changes needed.

## Test notes

- `us-worklist-page.test.tsx` anchors: `DEFAULT_HEAD = [...DEFAULT_ORDER, 'ops']`
  (~line 640), the `headerKeys()` default assertion (~line 683 — currently
  `['patient','patId','createTime','examRoom','accessionNo','examTime','status','items','cardNo','registrar','reportTime','reportDoc','note','applyTime','applyDoctor','applyDept','ops']`
  after a hidden-status scenario), stored-seed tests seeding `us-worklist.columns.v1`
  → reseed under `v2`. Same shapes in `us-registration-page.test.tsx` under
  `us-registration.columns.v2` → `v3`.
- Row fixtures: the mock `pageOrders` rows need `examType`/`examBody` values on at
  least one row (e.g. `'US'` / `'肝胆'`); assert the cells render them centered/left;
  a null-projection row asserts BLANK cells.
- Registration tests may seed multi-item rows asserting the old apply columns — update
  to the merged cell (doctor line 1 + dept line 2, `querySelector`-scoped).
- Run: `cd /Users/birdbro/work/02-birdBro/00-github/lumenCollab/lumen-web && npx vitest
  run src/test/us-worklist-page.test.tsx src/test/us-registration-page.test.tsx >
  /tmp/w1-tests.log 2>&1` — report exit + counts, logs to /tmp (never paste logs).

## House rules

- English comments/javadoc; user-ruling annotations cite the 2026-12-02 asks verbatim
  in Chinese where the established style does (the pages' comments mix — follow the
  local file's idiom).
- NO changes outside: the two page files, the two test files, `us-orders.ts`.
- The ops column (width 76, the 诊断 ConsoleAction) is Batch W2's — do NOT touch it in
  this batch except the defs-array `ops`-adjacent mechanics (the ops th width stays 76
  here).
- Commit ONE commit: `feat(web): the type/body columns + the apply doc/dept merge on both US wide tables`
  (English; no attribution line).

## Report

Write ≤80 lines to `openspec/sdd/reports/us-ops-web-w1.report.md` (what / TDD evidence
RED+GREEN commands+counts / files changed / self-review / issues), then reply Status
(DONE | DONE_WITH_CONCERNS | BLOCKED | NEEDS_CONTEXT) + one-line summary + report path.
