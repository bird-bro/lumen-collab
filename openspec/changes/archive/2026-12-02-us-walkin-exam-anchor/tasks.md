# Tasks — us-walkin-exam-anchor

## 1. Kernel (lumen-core)

- [x] 1.1 `EntryCategoryPolicy`: add `deriveCategory(Date anchor, Date now)` (strictly-future
      → PRE_REGISTERED, else WALK_IN); one-arg method javadoc-marked superseded. Unit tests:
      past → WALK_IN (new), NULL/future shapes unchanged. (`EntryCategoryPolicyTests`)
- [x] 1.2 `ExamOrderAmendmentServiceImpl.amend`: switch the re-derivation to the two-arg form.
- [x] 1.3 `ExamOrder.bookingTime` javadoc: the fixed-anchor contract (total anchor; WALK_IN =
      registration moment; occupancy excludes WALK_IN).

## 2. Host (lumen-us)

- [x] 2.1 Walk-in create branch stamps `order.setBookingTime(new Date())`.
- [x] 2.2 ALL THREE occupancy reads scope the category (`.ne(WALK_IN)` — the column is
      varchar NOT NULL with the V6 default backfill, so a plain not-equal is total): the
      create dance, the amend dance, AND the slot-options picker's per-cell bucketing.
- [x] 2.3 Amend branch rework: load the order in-transaction; NULL request → stamp
      `create_time` as the final anchor; anchor-unchanged (MINUTE-precision compare — the
      slot grid makes real anchors ≥30 min apart while the walk-in stamp coexists within its
      create minute) → amend directly; anchor-changed → dance then amend.
- [x] 2.4 Flyway V59 (us schema): backfill `booking_time = create_time` WHERE NULL.

## 3. Tests (TDD — red first, evidence in verify.md)

- [x] 3.1 Walk-in create echo: `bookingTime` non-null ≈ create_time (flipped the null
      assertion, UsRegistrationApiTests + the row-level ≤1s anchor check).
- [x] 3.2 Occupancy exclusion: `walkInAnchorNeverOccupiesSlotCapacity` (picker + create
      dance) + `amendSlotDanceExcludesWalkInOccupancy` (amend dance).
- [x] 3.3 清约 re-anchor: `clearingBookingRunsNoSlotValidationAndFreesTheSlot` re-anchored
      (anchor == create_time ± millis, never NULL, category WALK_IN).
- [x] 3.4 Walk-in no-change edit: `reSendingTheStoredAnchorAmendsWithNoSlotDance` (echo the
      stored anchor → 200, no A0400, category stays WALK_IN).
- [x] 3.5 Seed modernization: the suite's raw slot seeds stamp `'PRE_REGISTERED'` (the
      no-category INSERTs would fall to the WALK_IN default and stop occupying under the
      new scope); `fullSlotRefuses` reworked — the same-anchor re-save passes WITHOUT the
      dance, the genuinely-full refusal moves to a CHANGED anchor into an occupied cell.

## 4. Verification

- [x] 4.1 `./mvnw -pl lumen-us -am test -q` → 122 tests, 1 failure (the PRE-EXISTING
      UsWorklistMenuSeedTests title drift — 诊断 vs 诊断列表, environmental, predates this
      change; user ruling pending). `./mvnw compile -q` full reactor → exit 0.
- [x] 4.2 verify.md: L1 build / L2 spec WHEN-THEN alignment / L3 suite (below).
