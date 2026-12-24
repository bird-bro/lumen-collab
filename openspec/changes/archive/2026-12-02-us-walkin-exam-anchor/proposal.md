# Proposal: us-walkin-exam-anchor

## Why

The diagnosis workbench (next surface) queries its worklist by 检查时间 and needs ONE fixed
physical column — not the read-layer `COALESCE(booking_time, create_time)` expression (user
ruling 2026-12-01: "要用一个固定的字段"). Today walk-in orders carry `booking_time = NULL`
(the kernel contract: "walk-in orders carry NULL and occupy no slot"), so the anchor only
exists as a computed expression, is unindexable, and would silently drop every pre-ruling
walk-in from a column-based query. The user directed: walk-ins stamp the current time into
`booking_time` at create, making `booking_time` the total 检查时间 anchor everywhere.

## What Changes

- **Walk-in create stamps the anchor**: the walk-in branch (`RegistrationOrderServiceImpl`
  create) sets `booking_time = now` (the registration moment — the value `create_time` gets
  at the same insert). Pre-registration keeps the requested slot. The create result echo
  changes shape-lessly: `bookingTime` is now non-null for EVERY created order.
- **Slot occupancy excludes walk-ins**: BOTH occupancy counts (create `registerPreRegistration`
  + amend `runAmendSlotDance`) add a registration-type scope (`!= WALK_IN`, NULL-type legacy
  rows kept via an OR-isNull nest) — otherwise a stamped walk-in lands inside a today window
  and inflates a bookable slot's occupancy (wrongly refusing a later pre-registration with
  该时段已满).
- **清约 re-anchors instead of nulling**: the amend path's `bookingTime == null` request
  (清约) stamps the order's `create_time` instead of NULL — the anchor never goes null after
  create, and the COALESCE read is preserved value-for-value (a cleared pre-reg keeps
  reading its registration moment, exactly what it read before).
- **Amend no-change pass-through**: the amend slot dance (past-guard + occupancy) runs ONLY
  when the request's `bookingTime` differs from the order's current one — a walk-in edit
  re-sending its own (past) anchor must not hit `requireFutureBooking`'s A0400.
- **Legacy backfill (Flyway V59, us schema)**: `UPDATE exam_order SET booking_time =
  create_time WHERE booking_time IS NULL` — pre-ruling rows join the fixed column (no DDL
  shape change; data backfill only).
- **Kernel contract comment sync**: `ExamOrder.bookingTime` javadoc re-anchors to the
  2026-12-01 ruling (the anchor is total; occupancy counting excludes WALK_IN). Comment only.
- **Frontend (Scope mention, lumen-web)**: no display change — every read already collapses
  to the same values (`bookingTime || createTime` ≡ `bookingTime`). The edit dialog's
  清约 keeps working (the server re-anchors transparently). Zero frontend files expected.

## Impact

- **Affected specs**: `us-station` — Registration Surface (walk-in stamp + echo), Workbench
  Query Surface (anchor predicate may keep the COALESCE form — it stays correct and now
  redundant), Registration Order Amendment (清约 re-anchor + no-change pass-through).
- **Affected code**: `lumen-us` `RegistrationOrderServiceImpl` (create stamp, two occupancy
  scopes, amend branch), `lumen-core` `ExamOrder` javadoc, `lumen-us` Flyway V59, tests in
  `UsRegistrationApiTests` (+ possibly a slot test).
- **Deploy order**: backend only; no frontend release needed. The migration backfills before
  the first column-based consumer ships.
- **Deferred (NOT this change)**: rewriting the query predicate from COALESCE to bare
  `booking_time` — behavior-identical after this change; lands with the diagnosis workbench
  query when it needs the index.
