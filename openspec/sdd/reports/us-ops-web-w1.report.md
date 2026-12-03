# Batch W1 Report — wide-table column surgery (us-worklist-ops-columns-web tasks 1.1–1.4)

Status: DONE
Commit: `ec7f6d8` — `feat(web): the type/body columns + the apply doc/dept merge on both US wide tables` (one commit, 5 files)

## What was implemented

Both US wide tables (worklist + registration — the mirror convention, no shared import) received the identical surgery:

- **Column defs**: `examType` 检查类型 (100) + `examBody` 检查部位 (120) inserted between
  `examTime` and `items`; `applyDoctor`+`applyDept` retired into ONE `applyDocDept`
  申请医生/科室 (160) at the row tail. New order: patient(220) · status(110) · patId(160) ·
  createTime(175) · examRoom(130) · accessionNo(160) · examTime(175) · examType(100) ·
  examBody(120) · items(280) · cardNo(200) · registrar(120) · reportTime(175) ·
  reportDoc(120) · note(190) · applyTime(200) · applyDocDept(160) — every column keeps the
  width+minWidth double-pin floor. Labels/cell grammar per coordination AD-7/AD-8 + design D4–D6.
- **Cell mappings** (both pages' existing switch idiom): `examType` joined the centered family
  (`center + nowrap + colorTextSecondary`); `examBody` the left secondary-ink family;
  `applyDocDept` the cardNo merged-column grammar (nowrap secondary-ink td; L1 doctor div —
  default ink, overflow/ellipsis/nowrap + title guard; L2 dept div `fontSize 16 / colorTextTertiary
  / marginTop 2`; each line renders NOTHING when its value is absent). The old
  `applyDoctor`/`applyDept` cases retired from BOTH switches. Content = `row.examType ?? ''` /
  `row.examBody ?? ''` — null projections render blank, the raw token renders verbatim.
- **Key bumps** (D5, no migration code): `us-worklist.columns.v1` → `v2`;
  `us-registration.columns.v2` → `v3`. `COLUMN_LABELS`/`COLUMN_BY_KEY`/`DEFAULT_ORDER`/
  `HIDEABLE_KEYS` stay derived from the defs arrays — the settings popovers pick up the new keys
  automatically; `readColumnPrefs` untouched (it keys off the NEW key, so old-key records never
  match — the bump IS the migration).
- **API type** (task 1.4): `UsOrderView` += `examType?: string | null` / `examBody?: string | null`
  with the catalog-joined display projection javadoc (placed next to `registrarName`, the
  AD-2 projection-seam precedent).

## TDD evidence

| Step | Command (in `lumen-web`) | Exit | Result |
|:--|:--|:--|:--|
| Baseline | `npx vitest run src/test/us-worklist-page.test.tsx src/test/us-registration-page.test.tsx` | 0 | 142 passed (2 files) |
| RED worklist | `npx vitest run src/test/us-worklist-page.test.tsx > /tmp/w1-red-worklist.log` | 1 | 6 failed / 16 passed — all six failures are the new-order/new-cell/key-bump assertions |
| GREEN worklist | same suite → `/tmp/w1-green-worklist.log` | 0 | 22 passed |
| RED registration | `npx vitest run src/test/us-registration-page.test.tsx > /tmp/w1-red-reg.log` | 1 | 14 failed / 107 passed |
| GREEN registration | same suite → `/tmp/w1-green-reg.log` | 0 | 121 passed |
| Final combined | `npx vitest run src/test/us-worklist-page.test.tsx src/test/us-registration-page.test.tsx > /tmp/w1-tests.log` | 0 | 143 passed (2 files) |
| Typecheck | `npx tsc --noEmit` | 0 | clean |

The +1 test vs baseline = the worklist stale-old-key test (the registration page already had
one; updated to the new old key).

## Tests pinned (D7 contract)

- Defaults: `DEFAULT_ORDER`/`DEFAULT_HEAD` updated on both suites; registration headers test
  asserts the full 18-label sequence incl. 检查类型/检查部位/申请医生/科室 and the retired pair's
  absence.
- Stored-seed relative order: rehydrate tests reseeded under the NEW keys with the six missing
  keys repairing at the tail in default order.
- Key bump: NEW worklist test "a stale record under the OLD v1 key degrades to the defaults"
  (old record inert, first write lands v2); registration's stale-key test updated to seed the
  v2 key and assert the v3 write.
- Cell rendering: `examType` centered / `examBody` left; null-projection rows assert BLANK
  cells (worklist row2 + registration 王五); the merged apply cell asserted two-line (doctor
  L1 default-ink ellipsis+title, dept L2 16px tertiary) via `:scope > div` scoping; the absent-
  value case renders zero divs.
- Fixed-widths map (`EIS_WIDTHS`) extended: examType 100 / examBody 120 / applyDocDept 160.

## Files changed

- `lumen-web/src/pages/us/worklist/index.tsx`
- `lumen-web/src/pages/us/registration/index.tsx`
- `lumen-web/src/test/us-worklist-page.test.tsx`
- `lumen-web/src/test/us-registration-page.test.tsx`
- `lumen-web/src/api/us-orders.ts`

## Self-review findings

- Git status: exactly the five in-scope files committed; parallel sessions' dirty files
  (openspec reports, a lumen-sev fixture) left untouched.
- No new imports on either page (mirror convention holds); no shared module created.
- NO ops-column changes: the ops th/td markup, width 76, shadow grammar and the 诊断 action are
  byte-identical (Batch W2's scope).
- `git diff` grep for ops/76/120 shows only the change-name comment mentions and examBody's own
  width.
- One test-expectation correction during GREEN: in the NEW default order, dragging 状态 before
  检查项目 lands it AFTER the type/body pair (examType/examBody sit between examTime and
  items) — the worklist drag expectation was fixed to the actual permutation geometry; the
  registration drag test was written correctly from the start.

## Issues / concerns

- None blocking. Note for W2: the defs-array surgery here leaves the ops column untouched, so
  W2's RCP ops trio + 申请单 modal applies cleanly on top of this commit.
- The worklist page's prose comment "the FULL 18-column set" now matches the registration
  count (17 data columns + ops).
