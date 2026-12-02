# Design — us-walkin-exam-anchor

## D1: Anchor totality via the three write paths, zero read changes

`booking_time` becomes the fixed 检查时间 anchor (user ruling 2026-12-01: the diagnosis
worklist queries the column directly). Totality is achieved by covering every write path —
no read path changes:

1. **Walk-in create** stamps `booking_time = new Date()` in the walk-in branch (the same
   JVM instant `create_time`'s meta-fill uses — the two columns read the same second).
   The pre-registration branch keeps the request slot.
2. **Amend 清约** (NULL request): the host stamps the order's `create_time` as the final
   anchor instead of passing NULL — the kernel never receives a NULL anchor from us, the
   anchor never regresses to NULL, and the COALESCE read is preserved value-for-value (a
   cleared pre-reg reads its registration moment, exactly what it read before).
3. **Migration V59** backfills `UPDATE exam_order SET booking_time = create_time WHERE
   booking_time IS NULL` (no deleted filter — the column is total over every row; no DDL
   shape change).

The page/query reads (COALESCE anchors, `bookingTime || createTime` fallbacks) keep
working unchanged and become redundant; the predicate rewrite to bare `booking_time`
DEFERS to the diagnosis-workbench query that needs the index.

## D2: Occupancy counts scope by category, not null-ness

All THREE occupancy reads (create `registerPreRegistration`, amend `runAmendSlotDance`,
and the slot-options picker's per-cell bucketing) add
`.ne(registrationType, WALK_IN)` — the category column is varchar NOT NULL with the V6
default backfill, so a plain not-equal is total. A stamped walk-in at 14:10 today would
otherwise land inside a bookable today-window and inflate it (wrongly refusing a later
pre-registration 该时段已满, and graying the picker cell).

## D3: The amend slot dance gates on anchor CHANGE, not non-null

Today the dance runs for ANY non-null request anchor — under the fixed anchor a walk-in
edit re-sends its own (past) anchor and would die at `requireFutureBooking`'s A0400. New
rule: the dance runs ONLY when the request anchor DIFFERS from the stored one (second-
precision compare — the wire carries second granularity; both sides truncated to
epoch-seconds). NULL request = 清约 branch (no dance, re-anchor per D1). Equal request =
pass-through (no dance, no A0400, the kernel re-derivation reads the same category).
Changed request = full dance (past-guard etc. — every existing refusal preserved, e.g. a
desk-picked past time on a pre-reg still refuses).

The host loads the order inside the transaction before the branch (the compare needs the
stored anchor + `create_time`; the kernel amendment re-reads and re-gates as before).

## D4: The category derivation converges to the create rule (future-ness)

`EntryCategoryPolicy.deriveCategory(Date)` is shape-based (NULL → WALK_IN, non-NULL →
PRE_REGISTERED) and its javadoc admits past anchors were "unreachable" — the fixed anchor
makes them the walk-in norm, so the policy gains a two-arg overload
`deriveCategory(Date anchor, Date now)`: strictly-future → PRE_REGISTERED, else (NULL,
now, past) → WALK_IN. This is CONVERGENCE with the kernel spec's own create rule ("a
NULL/now/past booking_time is a 现场单 and a future slot is a 预登记"), not a new rule.
The kernel amendment call site switches to the two-arg form (`new Date()` reference —
second-level skew is immaterial to a category). The one-arg method stays per the
never-modify rule, javadoc-marked superseded (it has no other caller).

## D5: Kernel contract comment sync

`ExamOrder.bookingTime` javadoc re-anchors: the anchor is the 检查时间 column (total —
walk-ins carry the registration moment, 清约 re-stamps `create_time`), the occupancy
count excludes WALK_IN by category. Comment only — no kernel behavior beyond D4.

## Test seams

- `UsRegistrationApiTests` re-anchors the walk-in echo assertion (non-null ≈ now).
- Occupancy exclusion: a live today-window config + a walk-in inside it + capacity-1
  pre-reg → the pre-reg SUCCEEDS (today it would refuse) — asserts the scope.
- 清约 re-anchor: pre-reg → amend NULL → `bookingTime == createTime` (non-null) +
  category WALK_IN.
- Walk-in no-change edit: amend echoing the stored anchor → 200, category stays WALK_IN
  (today: A0400 — red→green).
- `EntryCategoryPolicy` unit tests: past → WALK_IN (new), NULL/future unchanged.

## Risks

- **Wire echo change**: `bookingTime` non-null for walk-ins — every frontend read already
  collapses to the same instant (`bookingTime || createTime`), so no UI change; the wide
  table's 创建时间 column still reads `create_time` (unchanged audit).
- **Slot-options UI**: today-window slot grids show gray/white states from the same count
  — with walk-ins excluded the meter reads booked-demand only (the intended semantics).
- **Old rows between create and migrate**: none — V59 runs before the first build with the
  new code in every environment (single Flyway ledger per service).
