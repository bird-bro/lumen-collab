# Proposal: us-order-query-extend

## Why

The US registration workbench's wide-list query has two backend gaps (coordination doc
`us-registration-wide-list`, 拍板 04/05, prototype `docs/prototypes/us-registration-wide-list.html`):

1. **The time filter binds `create_time`, so a pre-registered order disappears on its exam day.**
   A 预登记单 created Monday for a Wednesday slot (`booking_time` = Wednesday, `registration_type`
   = PRE_REGISTERED, status already REGISTERED) is invisible under the Wednesday "today" filter —
   the v2 拍板⑩ promise 「到日出现在当日列表」 never lands. Meanwhile the card display already rides
   the 检查时间 anchor (2026-11-26 ruling): display and query sit on DIFFERENT time keys.
2. **The 检查室 condition is missing.** The room model landed (us-order-exam-room: `exam_order.room_id`
   + the station directory read) and both RCP and EIS filter by room; the desk needs it (拍板 04-A).

The 申请/报告/审核 doctor-time pairs stay out (no report workflow in v1 — EIS's US list carries only
the 诊断 pair and its audit pair lives in the radiology double-sign flow; the apply trio is free text).

## What Changes

- **检查时间锚点谓词 (拍板 05-A)**: the page query's time range stops bounding `create_time` and bounds
  `COALESCE(booking_time, create_time)` instead — 现场单 ride the registration moment, 预登记单 ride
  their booked slot. Params stay `applyTimeStart`/`applyTimeEnd` (zero contract change); the label
  becomes 检查时间. The status-count meter shares the same predicate builder, so the chips always match
  the list (design D5 preserved).
- **检查室键 (拍板 04-A)**: the page query gains a `roomId` exact condition on `exam_order.room_id`
  (null/absent = no filter). Rides the same shared builder → the meter narrows too.

Nothing else changes: status IN, keyword OR, snapshot conditions, exam-item fuzzy all keep their
landed semantics; the six-state meter stays zero-filled.

## Capabilities

### New Capabilities

(none)

### Modified Capabilities

- `us-station`: 「Workbench Query Surface」 — the apply-time range scenario re-scoped to the
  检查时间 anchor (`COALESCE(booking_time, create_time)`), and a new 检查室 (roomId) condition
  scenario; the requirement prose and every carried scenario updated as a superset.

## Impact

- **Code**: `lumen-us` only — `RegistrationOrderPageQuery` (+`roomId`), `RegistrationOrderServiceImpl`
  (`appendWideConditions`: swap the two time bounds for the anchor `apply` predicates; add the
  `room_id` eq). No new endpoint, no schema change (`booking_time` and `room_id` already exist via
  us-prereg-as-registered / us-order-exam-room), no kernel touch.
- **API**: `GET /api/v1/us/orders` + `GET /api/v1/us/orders/status-counts` gain the optional `roomId`
  param; the time params keep their names and semantics change to the anchor (documented in the
  delta). Frontend consumption lands in `us-registration-wide-web` (builds against this real API).
- **Tests**: the existing `UsRegistrationApiTests` query-scenario family extends with the anchor
  semantics (pre-registered order appears on its booked day, not its create day) and the room filter;
  the meter parity assertions carry over.
