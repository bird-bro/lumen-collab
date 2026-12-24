# Brief — us-registration-wide-web Batch 4: 我的查询 Popover 化 (tasks 4.1–4.2)

Change: `openspec/changes/us-registration-wide-web` (SDD, frontend only). Work from repo root;
all edits under `lumen-web/`. Do NOT commit. Batches 1-3 are committed — build on HEAD (a621a7f).
NOTE: a PARALLEL feature (us-order-edit, commit 1efb6a4) coexists in the same index.tsx — its
edits are COMMITTED history; do not revert or "clean up" anything of theirs; your diff vs HEAD
must touch ONLY the my-queries/save surfaces + tests.

## Task (tasks.md §4)
- 4.1 Red: the trigger is `StarOutlined`-iconed; clicking opens a popover listing saved filters
  (default marked, per-row 设默认/删除, footer ＋保存当前条件 with `SaveOutlined`); applying a
  saved search composes the conditions; the landed Modal-list entry AND the top-level 保存条件
  button are GONE; the save-name Modal survives behind the footer.
- 4.2 Green: swap the Modal-list for the popover (design D5); persistence calls unchanged.

## Design (design.md D5, binding)
- **D5**: the 我的查询 trigger (currently the plain `★ 我的查询 ▾` Button in the qzone meta
  cluster, index.tsx:1829-1839) becomes `StarOutlined` + text 我的查询 opening a **Popover**
  (trigger click, placement bottomLeft) listing `savedFilters`:
  - per-row: the name (click = apply — `applySavedSearch(filter)` + close), the 默认 marker
    (the landed orange Tag or a star marker), per-row 设默认 / 删除 text actions (the landed
    handlers `markDefaultSearch`/`removeSavedSearch` unchanged);
  - the empty state (暂无保存的查询) renders inside the popover;
  - the footer row ＋保存当前条件 (`SaveOutlined`) opens the EXISTING save-name Modal
    (`saveDialogOpen` state + its Modal at :3030-3044 SURVIVES verbatim — only its ENTRY moves
    from the standalone button into this footer).
- **The 保存条件 button (index.tsx:1825-1827) is DELETED** — batch 1 kept it only for this
  batch; its removal is a Red assertion (the button is absent).
- **The my-queries Modal (`searchListOpen`, :3046+ with its list body) is DELETED** — replaced
  by the popover; `searchListOpen` state dies (the popover open state replaces it). The landed
  pre-fetch on open (`listFilters(PAGE_KEY)` before showing) moves into the popover's
  onOpenChange.
- **Persistence unchanged**: `listFilters/createFilter/setDefaultFilter/deleteFilter` calls and
  the default auto-apply-on-load effect stay byte-identical (v2 拍板 07-A, landed).
- The popover closes on apply (click-outside closes per antd default); the ★/▾ literal glyphs
  die with the old trigger (the ▾ caret may ride `DownOutlined` on the new trigger — an icon
  component, never a literal).

## Prototype authority
`docs/prototypes/us-registration-wide-list.html` §贰① — the 我的查询 popover mock (rows with
default/设默认/删除 + the ＋保存当前条件 footer) and the landed 拍板 06-A rationale.

## House rulings
- Frozen: everything else — the qzone layout (batch 1), the table/popover of batch 2/3, the
  compact branches, the bench form, the parallel feature's edit surfaces.
- Batch 5 owns the REMAINING glyph sweep (更多条件 ▾/▴ + preset label unification 近 7 天/近7天)
  — do NOT touch those here.
- Tokens only; antd icons only; tests stub the search-filters api at the seam (the landed test
  mocks stay); the delta anchor = scenario「我的查询 persists and auto-applies the default」
  (popover clauses) + the icon-discipline scenario's StarOutlined/SaveOutlined clauses.
- The landed my-queries Modal tests (if any assert the Modal list) get rewritten to the popover
  — honest rewrites, coverage preserved or stronger.

## Verify
- `cd lumen-web && pnpm test -- --run us-registration-page` → /tmp/us-web-b4-*.log; RED first,
  GREEN after; `pnpm exec tsc --noEmit` exit 0. No full suite (batch 6).

## Report
Write `openspec/sdd/reports/us-reg-wide-b4-report.md` (<80 lines): implemented, RED/GREEN
commands + exits + counts, files changed (file:line), self-review, concerns.
Reply status line: DONE | DONE_WITH_CONCERNS | BLOCKED | NEEDS_CONTEXT.
