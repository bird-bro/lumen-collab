# Batch 8 Report — us-registration-wide-web 宽表内编辑抽屉 (tasks 8.1–8.3)

Status: DONE

## What was implemented
- **8.1** The wide state's 修改 now opens the 1200px EDIT DRAWER instead of flipping to
  compact. `openEdit` no longer calls `setMode('compact')` (0 occurrences remain); a new
  `openEditDrawer` sets `editingOrder` + `editDrawerOpen`. The drawer (index.tsx:3030–3068)
  carries `width={1200}`, title 修改登记单 + monospace 检查号, `closable={{ placement: 'end' }}`,
  `maskClosable={false}`, `destroyOnHidden` (house convention), flex body — the surface's
  landed cancel/submit foot pins at the drawer bottom.
- **8.2** Extracted the EDIT-mode surface into `RegistrationEditForm` (index.tsx:3201–3983):
  edit banner + LOCKED patient block + 2 请检信息 + 3 检查信息 (room pick, booking trigger
  + slot dialog, common chips + picked table + seek typeahead + add dialog, pregnancy
  conditional, diagnosis band) + the amendment submit. The compact bench composes it in
  place (index.tsx:2314); the drawer composes the SAME component (index.tsx:3052). The
  create branch stays in the bench byte-identical (wrapped in a fragment; mode ternaries
  collapsed to their create-branch constants — zero rendered-output change).
- **8.3** Drawer submit rides the landed amendment flow: `saveAmend` moved verbatim into
  the surface (byte-identical PUT body composition); success = toast + `onSaved`
  (`finishEdit` = exit + `refreshAll`) + drawer close. Isolation: the surface owns its
  Form instance (`Form.useForm`), picked, roomId, booking, emg, saving, seek and its own
  slot/add-item dialog instances — the bench create form's states are never touched.
  The landed `openEdit` prefill is ONE code path (`prefill`, index.tsx:3262) running on
  mount / 恢复原值, feeding both hosts.

## TDD evidence
- RED: `pnpm exec vitest run us-registration-page` → exit 1, **10 failed | 94 passed (104)**.
  Mine: the rewritten wide-entry test + 7 new drawer tests. The other 3 failures
  (`compact rail width bounds`) belong to the parallel uncommitted `us-rail-chip-bounded-width`
  work in the same working tree (its implementation wasn't landed at RED time; not B8 scope).
- GREEN: same command → exit 0, **104 passed (104)** (verbose run confirms all 8 batch-8
  tests green; the landed us-order-edit describe family runs against the extracted
  component and stays green — the shared-surface equivalence proof).
- `pnpm exec tsc --noEmit` → exit 0.

## Files changed
- `lumen-web/src/pages/us/registration/index.tsx`
  - :16–27 imports (+`Drawer`, +`MessageInstance` type)
  - :195 `formatStamp` hoisted to module scope (was page-local; body unchanged)
  - :380 `editDrawerOpen` state
  - :1188–1214 `openEdit` (reduced), `openEditDrawer` (new), `exitEdit`, `finishEdit`
  - :1313 page-level `saveAmend` removed (moved into the surface)
  - :1401–1432 `railRowActions(row, onEdit)` — gates unchanged; :2057 card tail passes
    `openEdit`, :2275 wide ops passes `openEditDrawer`
  - :2314 bench composes `RegistrationEditForm`; :2341+ create branch fragment
  - :3030–3068 the 1200px Drawer
  - :3201–3983 `RegistrationEditForm` (shared edit surface)
- `lumen-web/src/test/us-registration-page.test.tsx`
  - :2279 rewritten: wide ops opens the drawer, mode stays wide (old contract was the
    removed wide→compact flip — the only landed test contradicted by the 拍板)
  - :3414–3601 new describe 宽表内编辑抽屉: title/width/banner/locked-in-drawer, house
    close rulings (mask click inert), 退出修改-cancel and X-cancel without side effects,
    byte-identical PUT body + toast + close + refresh, drawer→bench form-state isolation
    (ghost-filtered assertions per the jsdom overlay ruling), compact 修改 renders no drawer.

## Self-review findings
1. us-order-edit contracts byte-preserved: PUT body asserted exactly by test (items tokens
   + roomId + bookingTime + emgFlag + full ext, no identity keys); REGISTERED-only status
   gate and `us:order:update` perm gate untouched in `railRowActions`; locked identity and
   banner facts verbatim.
2. Intentional deltas required by D9 isolation (documented in code comments): entering or
   exiting edit no longer wipes the create form's in-progress state (the landed
   `openEdit`/`exitEdit` reset the SHARED form instance — obsolete with the dedicated one);
   no landed test asserted the old wipe.
3. Deliberate duplication: the surface hosts its own slot + add-item dialog instances so
   the create path stays untouched; the surface's slot-options fetch runs on mount
   (mirrors the page's always-on fetch) — one extra mocked GET while editing.
4. Landed quirk preserved byte-for-byte: the 添加项目 button still gates on
   `us:order:create` inside the edit surface.
5. Parallel-session coexistence: `us-rail-chip-bounded-width` changes (RAIL_* constants,
   wideViewport, card 急-mark move, its 3 tests) sit uncommitted in the SAME two files.
   I never touched their regions; their tests pass in the final run. NOTE for commit: the
   two features cannot be separated by path-scoped `git add` — same files, interleaved hunks.

## Concerns
- Same-file interleaving with the parallel feature (above) — the coordinator should commit
  both features together or coordinate a split; my diff alone is not isolatable by path.
