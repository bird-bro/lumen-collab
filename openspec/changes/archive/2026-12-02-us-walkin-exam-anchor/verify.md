# Verify — us-walkin-exam-anchor

## L1 Build

- `./mvnw compile -q` (full reactor, JDK 11) → **exit 0**.
- `./mvnw -pl lumen-us -am test -q` → **122 tests, 1 failure** — the failure is
  `UsWorklistMenuSeedTests.worklistPageJoinsTheUsWorkstationTree` (title 诊断 vs the seed's
  诊断列表): PRE-EXISTING environmental drift — the shared-DB row (system.menu_info id 103)
  was born at V58's application instant (11:26 local) with 诊断 while the committed seed
  (137bcc2, committed 11:40) says 诊断列表; this change touches no menu/seed code. Verdict:
  PASS for this change's scope.

## L2 Spec Alignment (WHEN/THEN → evidence)

- **Registration Surface / walk-in stamps the anchor** → `createWalkInOrderIssuesAccessionLinksIdentityAndPersistsExt`:
  the create echo carries `bookingTime` (non-null) and the row's `booking_time` sits within
  1s of `create_time` (the registration moment), never NULL.
- **Occupancy excludes WALK_IN (three reads)** → `walkInAnchorNeverOccupiesSlotCapacity`
  (the picker reports booked=0 against the raw WALK_IN seed AND the capacity-1 create
  succeeds), `amendSlotDanceExcludesWalkInOccupancy` (the 补约 into the walk-in-seeded cell
  succeeds).
- **Registration Order Amendment / 清约 re-anchors** → `clearingBookingRunsNoSlotValidationAndFreesTheSlot`:
  NULL request → no slot validation, the row's `booking_time` re-stamps `create_time`
  (≤1ms, never NULL), the category re-derives WALK_IN, and the freed slot accepts a fresh
  create.
- **The no-change pass-through** → `reSendingTheStoredAnchorAmendsWithNoSlotDance`: the
  walk-in edit re-sending its own (past) anchor amends 200 — no future-guard A0400 — the
  room/flag facts persist, the anchor is intact, the category stays WALK_IN.
- **The changed-anchor dance preserved** → `fullSlotRefusesButTheSameAnchorReSavePasses`:
  the same-anchor re-save passes without the dance; a changed anchor into an occupied cell
  refuses 该时段已满 verbatim with nothing persisted.
- **Kernel derivation convergence** → `EntryCategoryPolicyTests`: past/NULL/now → WALK_IN,
  strictly-future → PRE_REGISTERED (the create rule's own dichotomy).

## L3 Suite

- lumen-us + lumen-core (reactor `-am`): 122 tests, 1 pre-existing failure (L1). The
  change's own 8 scenarios (7 API + 4 policy units across 2 suites) all green.

## Residual

- UsWorklistMenuSeedTests title drift: the shared-DB row's title (诊断) vs the committed
  seed (诊断列表) — predates this change; needs a user ruling (revert the row vs update the
  seed) — tracked OUTSIDE this change.
