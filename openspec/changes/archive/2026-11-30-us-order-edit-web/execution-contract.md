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

- **Change name**: us-order-edit-web
- **Problem to solve**:
The registration workbench has no way to correct a live order — desk exceptions
(booked patient arrives early, reschedule requests, item add/remove, mistyped ext
fields) force cancel + recreate. The backend amendment (`PUT /api/v1/us/orders/{id}`,
`us:order:update` — the F-node retired with the 登记 action left this perm seeded)
needs its edit surface.

<!-- AI: summarize the above into 1-2 sentences -->
- **In scope**: The workbench gains an EDIT state (no dialog) — 修改 entries on
  REGISTERED rows (card tail + wide ops, `us:order:update` gated), the edit banner
  (identity summary + status/type chips + the 急诊 switch kept right-edge) replacing
  the resolve bar, locked grey section 1 with the inert 修正档案 entry, sections 2/3
  prefilled with unchanged chrome, `amendOrder` PUT submit with verbatim refusals
  near their fields, the live category-chip flip, the edit-only hint band + foot
  swap.
- **Out of scope**:
  Patient identity editing (ruling 4 — locked section + inert archive link only);
  the archive-correction page (separate patient-domain proposal); MWL linkage;
  edit-log UI; radiology/endo adoption.

## Approved Behavior

<!-- AI: review and confirm these verification scenarios -->
- `specs/web-us-station/spec.md`
5:### Requirement: Registration Order Edit Mode
36:#### Scenario: The 修改 entries open the edit state
47:#### Scenario: The edit banner flips the category chip live
55:#### Scenario: The patient section is locked with the archive entry
63:#### Scenario: Submit posts the amendment and refusals land near their fields
77:#### Scenario: 恢复原值 and 退出修改
86:#### Scenario: Perms gate the affordances


## Design Constraints

- **Architecture/Decisions**: `design.md` D1–D8 — a FORM-level edit mode riding the
  compact state (`editingOrder` slot; wide-state entry switches to compact first);
  the banner carries NO lookup affordances; the 急诊 switch keeps its create-mode
  state home; section 1 mirrors the create layout as read-only values (no identity
  field binds into the amend form); sections 2/3 reuse the create components, the
  slot dialog/options read, and the rooms read untouched; the × clear/restore drives
  the banner chip preview; refusals render verbatim near their create-mode homes
  (slot near the trigger, room near the select, 仅已登记状态可修改 as stale-state);
  success exits to create mode + list refresh; hint band = EDIT-MODE ONLY addition.
- **Technical constraints**: React 18 + TS strict + AntD 5 (tokens, no ad-hoc hex);
  `amendOrder` is an additive export in `src/api/us-orders.ts` (typed client, no
  mock layer — real backend); never modify existing components — compose/extend;
  tests stub the API client at the seam (`vi.mock('@/api/us-orders')`); jsdom
  picker/overlay conventions per the house test notes (open→change→Enter; behavior
  assertions over animation).

## Task Batches

<!-- AI: review task batching; adjust goals/inputs/outputs per batch -->
9:- [ ] 1.1 Client test FIRST: `amendOrder` posts `PUT /api/v1/us/orders/{id}` with
12:- [ ] 1.2 Implement `amendOrder` in `src/api/us-orders.ts` (additive export) — green
13:- [ ] 1.3 Edit-state tests FIRST: 修改 on a REGISTERED card/row enters the edit state
20:- [ ] 2.1 Banner tests FIRST: identity summary + status chip + category chip +
23:- [ ] 2.2 Implement the edit banner (the resolve bar's edit-mode twin) — green
24:- [ ] 2.3 Locked-section tests FIRST: section 1 renders read-only value boxes over
27:- [ ] 2.4 Implement the locked section 1 + hint band (edit-mode only) + foot swap
32:- [ ] 3.1 Submit tests FIRST: a valid amendment PUTs and exits to create mode with a
36:- [ ] 3.2 Implement the submit + refusal surfacing + exit/reset behaviors — green
40:- [ ] 4.1 Run the frontend suite once green — verify: `pnpm test` exit 0 (from

## Test Obligations

<!-- AI: identify behaviors requiring failing-test-first from scenarios above -->
- **Behaviors requiring failing-test-first**: `amendOrder` PUT contract; edit-state
  entry per status+perm (incl. the wide→compact switch); banner composition + live
  category flip on × clear/restore; locked section 1 (read-only values + inert
  archive entry); submit success (exit + refresh) and each refusal family verbatim
  near its field; 恢复原值 / 退出修改.
- **Required edge cases**: no 修改 on non-REGISTERED rows / without the perm; the
  female-only 妊娠 cell prefill from the snapshot gender; NULL bookingTime renders
  the cleared trigger (walk-in conversion preview); stale-state 仅已登记状态可修改
  leaves the row unchanged.
- **Regression-sensitive areas**: the CREATE flow (the edit mode rides the same
  form — create behavior must stay byte-equal when `editingOrder == null`); the
  cancel flow; the status chips meter; the rail card v2 anatomy.

## Execution Mode

- **Mode**: `Batch Inline`
- **Selection rationale**: 10 tasks, single module (`lumen-web`), no cross-module
  dependency beyond the sev PUT contract existing — the batches ride one page module
  + one client file, TDD inside each batch.

## Verification Dimensions

| Dimension | Status | Findings |
|:--|:--|:--|
| Completeness | Pending | - |
| Correctness | Pending | - |
| Coherence | Pending | - |

**Overall**: Pending

## Review Gates

- **Mandatory review points**: 
- **Blocking categories**: 

## Escalation Rules

- **When to rewind to proposing**: new scope appears; key design assumption wrong; interfaces change materially
- **When NOT to continue**: contract intent lock no longer matches proposal scope
