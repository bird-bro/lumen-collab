# Tasks

> Stacks AFTER us-order-edit-sev (the PUT contract must exist — the web builds
> against the REAL backend, no mock layer). The client function is additive; the
> backend refusal map is the sev change's D5.

## 1. Amendment client + page state (TDD)

- [x] 1.1 Client test FIRST: `amendOrder` posts `PUT /api/v1/us/orders/{id}` with
      the identity-less body and returns the refreshed view row (vi.mock at the
      client seam) — red
- [x] 1.2 Implement `amendOrder` in `src/api/us-orders.ts` (additive export) — green
- [x] 1.3 Edit-state tests FIRST: 修改 on a REGISTERED card/row enters the edit state
      (banner replaces the resolve bar, section 1 locked, sections 2/3 prefilled);
      non-REGISTERED rows render no 修改; lacking `us:order:update` renders no entry;
      the wide state's 修改 switches to compact first — red

## 2. Edit-state chrome (TDD)

- [x] 2.1 Banner tests FIRST: identity summary + status chip + category chip +
      急诊 switch right edge + 退出修改 render; clearing/restoring the booking flips
      the category chip 预约单↔现场单 live — red
- [x] 2.2 Implement the edit banner (the resolve bar's edit-mode twin) — green
- [x] 2.3 Locked-section tests FIRST: section 1 renders read-only value boxes over
      the real field set; the 修正档案 entry surfaces the pending-page message; no
      identity key binds into the form — red
- [x] 2.4 Implement the locked section 1 + hint band (edit-mode only) + foot swap
      (恢复原值/保存修改 + the audit stamp) — green

## 3. Submit path (TDD)

- [x] 3.1 Submit tests FIRST: a valid amendment PUTs and exits to create mode with a
      list refresh; each refusal family renders verbatim near its field (slot /
      room / items / stale-state); 恢复原值 resets to the loaded values; 退出修改
      closes without posting — red
- [x] 3.2 Implement the submit + refusal surfacing + exit/reset behaviors — green

## 4. Change-scoped regression

- [x] 4.1 Run the frontend suite once green — verify: `pnpm test` exit 0 (from
      `lumen-web/`; jsdom picker/overlay conventions per the house test notes)
