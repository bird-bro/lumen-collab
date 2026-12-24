# Spec Delta — exam-workflow-kernel

## MODIFIED Requirements

### Requirement: Order Amendment

The kernel SHALL provide an amendment operation on a live registration order
aggregate — a full-replace edit of the order document's desk-owned facts: the
`exam_items` jsonb array (each reference carries its modality token verbatim), the
slot anchor `booking_time` (NULL allowed), the exam-room anchor `room_id`, and the
emergency flag. The amendment SHALL be refused for any order whose status is not
`REGISTERED` (client-error refusal, the stored status unchanged) — 检查中/诊断中 and
every terminal state are locked; cancellation remains the desk's escape. The whole
amendment SHALL persist in ONE transaction. The amendment SHALL NOT re-issue the
`accession_no` (numbers are issued once at creation — the issuer-port posture) and
SHALL NOT touch the patient reference or the patient snapshot (identity corrections
ride the patient domain's archive + the outbox-driven snapshot refresh). The entry
category `registration_type` SHALL re-derive SERVER-SIDE from the FINAL
`booking_time` after the amendment **against the CREATE rule's own dichotomy
(us-walkin-exam-anchor convergence, user ruling 2026-12-01: the fixed-anchor world makes
past anchors the WALK-IN NORM, so the amend derivation aligns with the create
derivation — "a NULL/now/past booking_time is a 现场单 and a future slot is a 预登记",
Pre-Registration Support): a non-future anchor (NULL, now, or past) → `WALK_IN`,
strictly-future → `PRE_REGISTERED`**, mirroring the create-branch stamp; a
client-supplied category value has no effect.

#### Scenario: A REGISTERED order amends in one transaction

- **WHEN** an amendment runs on a `REGISTERED` order carrying new items (each with
  its modality token), a new `booking_time` (or NULL), a new room reference, and the
  emergency flag
- **THEN** the order document persists with all four facts replaced, the status
  stays `REGISTERED`, the `accession_no` is unchanged, and the patient reference and
  snapshot are untouched
- **AND** the final `booking_time` determines the re-derived `registration_type`
  (non-future — NULL, now, or past — → `WALK_IN`; strictly-future → `PRE_REGISTERED`)

#### Scenario: Non-REGISTERED orders refuse the amendment

- **WHEN** an amendment targets an order in 检查中, 诊断中, 已完成, 已打印, or 已取消
- **THEN** the operation is refused with a client-error signal (仅已登记状态可修改)
  and nothing persists

#### Scenario: Re-booking re-validates the target slot excluding itself

- **WHEN** an amendment sets a strictly-future `booking_time`
- **THEN** the pre-registration validation runs in full (strictly-future only — a
  past time refuses 预登记时间不能早于当前时间; the modality's slot config must be
  live — 该检查类型未开通预登记; the time must fall in an open window — 预登记时间不在
  开台时间窗内) with the capacity check counting live NOT-CANCELLED orders in the
  target window EXCLUDING the amended order's own id (该时段已满 names a genuinely
  full slot; a same-window re-save never refuses against its own occupancy)
- **WHEN** an amendment clears `booking_time` to NULL
- **THEN** no slot validation runs and the order stops occupying any slot (the
  window count reads the CURRENT `booking_time`)

#### Scenario: A past anchor re-derives the walk-in category

<!-- us-walkin-exam-anchor: the shape rule could not answer past anchors because they
     were unreachable; the fixed-anchor world makes them the walk-in norm -->

- **WHEN** the amendment's final `booking_time` is a now/past instant (e.g. the host's
  清约 re-anchor to `create_time`, or a walk-in edit re-sending its registration-moment
  anchor)
- **THEN** the category re-derives `WALK_IN` — the same outcome the create rule
  produces for the same shape

#### Scenario: Item replacement keeps the accession and the modality tokens

- **WHEN** an amendment replaces `exam_items` (items added, removed, or both)
- **THEN** the stored array is the full replacement with each item's modality token
  intact, the `accession_no` is unchanged, and an empty replacement is refused
  (检查项目不能为空)
- **AND** the first item's modality token scopes the slot-occupancy count, exactly
  as the create path scopes it

### Requirement: Pre-Registration Support

The create entry status is `REGISTERED` for every path (预登记=已登记, user ruling
2026-11-24): a NULL/now/past `booking_time` is a 现场单 and a future slot is a 预登记 —
both enter `REGISTERED` in the same transaction as the aggregate save. The kernel SHALL
validate every future-slot create against the modality's slot capacity configuration.
Refusals SHALL ride the house `A0400` business-refusal pattern with a descriptive
Chinese message. The state-machine edges are the six-state machine's (the former
`BOOKED → REGISTERED` arrival edge is removed, user ruling 2026-11-26).

#### Scenario: Entry status derives from booking time in one transaction

<!-- scenario superseded in place: the retired shape (future slot → BOOKED) survives
only in this comment for history -->

- **WHEN** the create flow runs with `booking_time` NULL or now/past
- **THEN** the order enters `REGISTERED` (现场单 submit registers directly)
- **WHEN** the create flow runs with a future `booking_time`
- **THEN** the order enters `REGISTERED` as well (预登记=已登记 — the slot anchor records
  the appointment, not a pending state)
- **AND** both derivations persist in the same transaction as the aggregate save

#### Scenario: Pre-registration refused when the slot is at capacity

- **WHEN** a pre-registration create targets a slot whose live not-cancelled order count
  already equals the modality's configured capacity
- **THEN** the create is refused with an `A0400` business refusal naming the full slot
  (e.g. 该时段已满)
- **AND** nothing persists

#### Scenario: Pre-registration below capacity occupies the slot

- **WHEN** a pre-registration create targets an open slot whose live not-cancelled count
  is below capacity
- **THEN** the order persists as `REGISTERED` with the requested `booking_time`
- **AND** the slot count for that window increases by one

#### Scenario: Slot counting uses live pre-registered orders only

<!-- scenario superseded in place by us-walkin-exam-anchor: the count scopes by
     registration category, not anchor null-ness — the fixed-anchor world makes a
     walk-in's anchor a non-NULL instant that must never count -->

- **WHEN** the capacity check counts a slot window
- **THEN** it counts only non-deleted, non-cancelled orders whose `booking_time` falls
  in that window EXCLUDING every `registration_type` `WALK_IN` order (未取消即占位 — the
  reservation survives every live stage; the category column is varchar NOT NULL, so the
  scope is a plain not-equal)
- **AND** walk-in orders (whose anchor is the registration moment under the fixed-anchor
  ruling) do not occupy slot capacity

#### Scenario: Pre-registration refused outside open windows or in the past

- **WHEN** a pre-registration create carries a `booking_time` outside the modality's
  configured open time windows
- **THEN** the create is refused with an `A0400` business refusal naming the window rule
- **WHEN** a pre-registration create carries a `booking_time` in the past
- **THEN** the create is refused with an `A0400` business refusal

#### Scenario: Unconfigured modality refuses pre-registration

- **WHEN** a pre-registration create targets a modality with no slot capacity
  configuration
- **THEN** the create is refused with an `A0400` business refusal (pre-registration is
  opt-in per modality — the safe default)
- **AND** creates without `booking_time` are unaffected by the missing configuration

#### Scenario: Vendored DDL keeps the department-owned config storage

- **WHEN** a department service adopts pre-registration
- **THEN** it vendors the kernel slot-config DDL into its own Flyway ledger (the
  exam_order/execution/report vendoring precedent)
- **AND** the kernel owns only the entity shape, the validation service, and the
  copy-from DDL source — config rows belong to the department schema
