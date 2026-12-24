# us-report-edit-tile

## Why

User ask 2026-12-11: the report workbench's 信息修改 entry — the 24×24 icon-only
`.pedit` button floating on the patient strip's top-right — is the odd affordance out.
The bench-top action bar carries every other document-level action as a labeled
76×56 tile (icon + text); the tiny ✎ is easy to miss and breaks the tile grammar.
The entry becomes a bench-top tile.

## What Changes

- **Stack: lumen-web only** (2 files; no backend files, no API contract change — the
  other stack has no files in Scope):
  - `src/pages/us/report/index.tsx`
    1. The bench-top's third tilegrp gains the 信息修改 tile (EditOutlined + label,
       aria-label unchanged `信息修改`, title unchanged `信息修改（改后写回登记单）`),
       placed right after 申请单 — both are order-document actions (the tile edits the
       registration order's patient snapshot, 申请单 shows its HIS source).
    2. Gating follows the 2026-12-10 tile ruling (buttons never appear and vanish):
       `editable ? 'tile' : 'tile off'` + `disabled={!editable}` — replaces the
       pedit's `display: editable ? undefined : 'none'` hide. The dialog wiring is
       unchanged (the EIS ModifyInfoDialog-shaped modal opens with the same fields).
    3. The `.pedit` button, its three CSS rules, and the paper-status `right: 42px`
       offset retire — the chip anchors `right: 10px` (the 42px offset existed only
       to clear the pedit).
  - `src/test/us-report-page.test.tsx`
    - The amend test's pre-click assertion gains the location pin: the 信息修改
      button renders inside `.bench-top` (and, while unsigned, carries the `.off`
      dim instead of being absent — `getByRole` succeeds unsigned too).
    - The accessible name `信息修改` is kept, so the click path is untouched.
- **Spec sync**: `web-us-station` § Report Paper Three-Block Writing prose says the
  status chip floats "beside the ✎ edit affordance" — amended by hand at archive
  (the chip anchors the strip's top-right alone; the edit affordance lives in the
  bench-top tile row), the us-wide-table-fixed-widths-web precedent (no delta specs).

## Impact

- No API change, no schema change, no new page — an existing-page edit (prototype skip).
- The patient strip's top-right keeps only the status chip + watermark; the strip's
  field rows are untouched.
- Archive deferred to the user visual confirm; parallel dirty-workspace commit
  discipline applies (explicit path adds only).
