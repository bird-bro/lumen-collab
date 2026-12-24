# Brief — us-registration-wide-web Batch 8: 宽表内编辑抽屉 (tasks 8.1–8.3, the final batch)

Change: `openspec/changes/us-registration-wide-web` (SDD). Work from repo root; edits under
`lumen-web/`. Do NOT commit. Batches 1-7 are committed — build on HEAD. The user's 拍板
(2026-11-30): **RCP 同款抽屉** — the wide state's 修改 opens the 1200px edit drawer INSTEAD
of switching to the compact state; the workbench form's editable sections extract into a
SHARED edit-surface component serving BOTH hosts (the compact bench in-place + the wide
drawer); us-order-edit semantics byte-preserved.

## Task (tasks.md §8)
- 8.1 Red: the wide state's 修改 opens the 1200px EDIT DRAWER (title 修改登记单 + 检查号)
  instead of switching to the compact state — the mode NEVER flips (`openEdit` no longer
  calls `setMode('compact')` when already wide); the drawer closes per the house rulings
  (`closable={{ placement: 'end' }}` + `maskClosable={false}`) and CANCELS without side
  effects.
- 8.2 Green: the workbench form's EDITABLE sections (the edit banner + 2 请检信息 + 3
  检查信息 + the amendment submit) extract into a SHARED edit-surface component used by
  BOTH the compact bench (in-place, unchanged behavior) and the wide drawer; the parallel
  us-order-edit semantics byte-preserved (the identity block stays LOCKED — patient fields
  never ride the PUT; the amendment body unchanged).
- 8.3 The drawer submits via the landed amendment flow (success = toast + drawer close +
  list refresh) and the drawer's form state never leaks into the bench create form
  (independent form instance or a strict lifecycle reset).

## Design (design.md D9, binding)
- **The extraction**: the bench (the compact right card) currently hosts BOTH the create
  form and the edit form (the us-order-edit design: "the workbench form IS the editor").
  Extract the EDIT-mode surface into one component (e.g. `RegistrationEditForm`) — the edit
  banner, the locked patient block (section 1 render-only), the editable 请检/检查 sections
  with their exact landed controls (the room pick, the booking trigger + slot dialog, the
  common chips + picked table + seek typeahead + add dialog, the pregnancy conditional, the
  diagnosis band), and the amendment submit (the landed PUT body composition + the toast +
  refresh). The bench composes it when `editingOrder != null`; the drawer composes it in the
  wide state. The CREATE form stays in the bench untouched (create ≠ edit — do NOT extract
  the create path).
- **The drawer**: antd Drawer width 1200, `closable={{ placement: 'end' }}` +
  `maskClosable={false}` (the house drawer rulings; the close = cancel), the footer = the
  landed cancel/submit pair (the same handlers the bench edit foot uses). The drawer opens
  from the wide row's 修改 (`railRowActions` → openEdit keeps `mode==='wide'` when already
  wide; the compact path unchanged).
- **State isolation**: the edit form state (the Form instance, picked, roomId, booking, emg)
  is shared state today (the bench owns it) — the drawer MUST NOT leak into the bench create
  form: either a dedicated Form instance per host (preferred: the extracted component owns
  its Form.useForm internally, fed by props) or a strict reset lifecycle. The landed
  amendment submit reads the same form fields — keep the body composition byte-identical.
- **The openEdit prefill** (the landed identity-less prefill: row flags, room, booking
  anchor, picked join, ext fields) moves into the shared component's mount/prefill — ONE
  code path feeds both hosts.

## House rulings
- The parallel us-order-edit surfaces are COMMITTED history but its code lives in this file —
  the extraction REFACTORS it (user-sanctioned by the 拍板); keep every behavioral contract
  (the PUT body, the status gate REGISTERED-only, the perm gate us:order:update, the locked
  identity, the banner facts) byte-preserved. Any drift = a Critical finding.
- The house drawer rulings: closable end, maskClosable false, sections flat (no Tabs/Divider
  headers), hint chip钉 footer 上方 (only if the edit banner doesn't already serve it — the
  edit banner rides the drawer top per the landed design).
- The 拥挤加宽不缩字 ruling: 14px floor in the drawer body.
- Tests: the edit-flow landed tests (the us-order-edit describe family) must stay green —
  they test the compact bench edit; add the drawer tests (open-from-wide, mode-stays-wide,
  cancel-no-side-effects, submit-refresh). The form-state isolation test: a drawer edit's
  fields never appear in the bench create form.
- jsdom: drawer presence/behavior assertions (the overlay-close-behavior ruling — assert the
  cancel button absence/click, not animation).

## Verify
- `pnpm exec vitest run us-registration-page` → /tmp/us-web-b8-*.log; RED first, GREEN after;
  `pnpm exec tsc --noEmit` exit 0. NO full suite — the coordinator re-runs the configured
  suite as the batch-9 verify.

## Report
Write `openspec/sdd/reports/us-reg-wide-b8-report.md` (<80 lines): implemented, RED/GREEN
commands + exits + counts, files changed (file:line), self-review, concerns.
Reply status line: DONE | DONE_WITH_CONCERNS | BLOCKED | NEEDS_CONTEXT.
