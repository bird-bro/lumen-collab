# Design: us-order-edit-sev

> Shared decisions and the five user rulings (2026-11-27) live in
> `openspec/coordination/us-order-edit.md`. This file records the backend-side how.

## D1 — Kernel amendment service, additive, NO DDL

New lumen-core service pair `ExamOrderAmendmentService` /
`ExamOrderAmendmentServiceImpl` (the house service + impl layout) — nothing on the
existing create/transition/cancel services changes (never-modify rule). The
amendment:

1. loads the aggregate; the status gate refuses anything not `REGISTERED`
   (`仅已登记状态可修改`, the house client-error refusal) — 检查中/诊断中/terminal
   are locked, cancel remains the escape;
2. full-replaces `examItems` (each reference's modality token verbatim; empty list
   refuses `检查项目不能为空`);
3. stamps `bookingTime` (NULL allowed), `roomId`, `emgFlag` (`ExamOrder` field, the
   create path's `order.setEmgFlag` twin);
4. re-derives `registration_type` SERVER-SIDE from the FINAL `booking_time` (NULL →
   `WALK_IN`, strictly-future → `PRE_REGISTERED`) — the create-branch derivation
   logic, invoked not copied where possible;
5. persists in ONE transaction; `accession_no`, `patient_uid`, and the patient
   snapshot are never written; the audit columns ride the existing MyBatis-Plus
   auto-fill (`update_by`/`update_time` — ruling 5, no edit-log table).

Every column exists (`booking_time` V2-era / `registration_type` / `room_id` V57 /
`emg_flag`) — **no new ledger version, no seed-test column-ledger bump**.

## D2 — Capacity validation self-exclusion (caller-side count, validator untouched)

The kernel validator is UNTOUCHED: `ExamSlotCapacityService.validatePreregistration
(modality, bookingTime, occupancyCount)` takes the caller-precomputed count (its
javadoc already casts the count as caller-owned; the create path's count dance lives
in the US host — `RegistrationOrderServiceImpl` counts via `examOrderMapper.selectCount`
then calls the validator). The amendment mirrors create: the HOST's occupancy count
query adds `.ne(ExamOrder::getId, orderId)` — the amended order never counts itself.
Consequences:

- same-window re-save never refuses against its own occupancy;
- a genuinely full target slot refuses `该时段已满`;
- clearing `booking_time` to NULL runs NO count/validator call at all (the count
  reads the CURRENT `booking_time`, so the old slot frees itself);
- the occupancy scope follows the FIRST item's modality token, exactly as create.

## D3 — US surface: identity-less amend body

`PUT /api/v1/us/orders/{id}` on the existing registration controller, perm
`us:order:update`. New DTO `RegistrationAmendRequest`: `examItems` (refs + tokens),
`roomId` (required, `Integer` — the create body's type), `bookingTime` (nullable),
`emgFlag`, `ext` (the `UsRegistrationExt` block) — and NOTHING else: no resolve
block, no demographics. Identity-bearing keys are refused-or-ignored at the DTO
boundary (there is no field to bind them to — the missing fields ARE the contract);
the stored `patient_uid` / snapshot are unreachable from the amend path.

The room validation reuses the create path's exists/enabled/department check — both
methods live in `RegistrationOrderServiceImpl`, so the check stays a shared private
step (additive composition; the create path's behavior is untouched). The
validation read stays fail-CLOSED (the internal room detail read; system down →
refuse, never stamp unverifiable).

## D4 — Ext update + response

The ext block updates `us_registration_ext` 1:1 by order id inside the SAME service
transaction (the us-side mapper; the RegistrationHook seam is registration-time
only — amend does not re-fire hooks). The response is the refreshed
`RegistrationOrderView` built from the amended aggregate (the create response's
builder path) — no view/contract changes anywhere.

## D5 — Refusal map (verbatim)

| Refusal | Source |
|---|---|
| 仅已登记状态可修改 | kernel status gate |
| 检查项目不能为空 | kernel items guard |
| 预登记时间不能早于当前时间 | capacity validator |
| 该检查类型未开通预登记 | capacity validator |
| 预登记时间不在开台时间窗内 | capacity validator |
| 该时段已满 | capacity validator (self-excluded count) |
| 检查室不能为空 / 检查室不存在或未启用 | host room validation |

All ride the house `A0400` business-refusal pattern; nothing persists on any refusal.

## D6 — Concurrency posture

Last-write-wins (the audit stamps record the final writer) — no optimistic locking,
no concurrent-edit detection (YAGNI; the desk is the single editor persona). The
status gate re-checks inside the transaction, so a transition racing the PUT refuses
cleanly.

## D7 — Wire contract

| Field | Where | Shape |
|---|---|---|
| `PUT /api/v1/us/orders/{id}` | station surface | perm `us:order:update` |
| amend body | `RegistrationAmendRequest` | items(with tokens) + roomId(required) + bookingTime(nullable) + emgFlag + ext |
| response | `RegistrationOrderView` | the refreshed row (existing fields) |

## D8 — Explicitly out of scope

- Patient identity/snapshot writes (patient domain; the archive-correction page is a
  separate patient-domain proposal — coordination ruling 4).
- MWL update linkage; edit-log table / mandatory reason (ruling 5); radiology/endo
  adoption; concurrent-edit detection.
