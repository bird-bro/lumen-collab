# Spec Delta

## MODIFIED Requirements

### Requirement: Exam-Order Aggregate

The kernel SHALL model a registration order as an aggregate of four members persisted
together — the order document (`exam_order`), the exam execution (`exam_execution`),
the report placeholder (`exam_report`), and the patient reference (`patient_uid` NOT
NULL plus a jsonb 患者快照). No member SHALL carry a department-specific field; the
snapshot refresh SHALL be guarded by report state and the channel SHALL reserve the
remote value. The order document additionally carries the pre-registration slot anchor
`booking_time` (nullable timestamp — walk-in orders carry NULL), the entry-category
marker `registration_type` (varchar, `WALK_IN` 现场登记 / `PRE_REGISTERED` 预约预登记,
NOT NULL with the `WALK_IN` default) — the category is a business fact stamped
SERVER-SIDE from the create branch, never accepted from a client body, and it is the
discriminator the queue system (排队叫号) consumes instead of a `booking_time`
NULL/NOT NULL inference — and the exam-room anchor `room_id` (BIGINT NULL): WHERE the
exam happens, chosen at creation and stamped on both entry branches. `room_id` is
nullable at the DB level (no natural default, no legacy backfill — legacy rows read
NULL); the CREATE-TIME requirement (the room must be supplied and valid) is owned by
the registering service's surface, not by the column.

The report member SHALL be a PARTITION of the order's exam items (report-partition,
2026-12-30): registration creates K ≥ 1 `exam_report` rows whose `item_ids` jsonb
values together cover the order's items exactly once — one row per item under
`SPLIT_ALL`, one row covering all items under `MERGE_ALL` — per the strategy read
through the Report Partition Strategy Source requirement. Each report row also
declares its partition in its content document (`exam_report_document`, one per
report row; the former `order_id` UNIQUE constraint is retired). Existing orders
persist unchanged: a single row whose partition covers all items is a legal
partition.

#### Scenario: Aggregate persists as four linked members

- **WHEN** the kernel saves a new registration order carrying execution, report, and
  patient data
- **THEN** all four members persist linked to the order's identifier — the report
  member as K ≥ 1 report rows whose `item_ids` partition the order's items exactly
  once
- **AND** the patient reference is NOT NULL

#### Scenario: Registration partitions per strategy

- **WHEN** registration commits for an order whose modality maps to `SPLIT_ALL` (or
  has no strategy row) and the order carries N exam items
- **THEN** K = N report rows are created, each covering exactly one item
- **WHEN** registration commits for an order whose modality maps to `MERGE_ALL`
- **THEN** K = 1 report row covering all N items is created

#### Scenario: Snapshot refresh guarded by report state

- **WHEN** the snapshot refresh runs for an order none of whose report rows is 已出
- **THEN** the jsonb snapshot updates from the delivered patient data
- **WHEN** the same refresh runs for an order with at least one 已出 report row
- **THEN** the refresh is refused and the stored snapshot is unchanged

#### Scenario: Channel reserves the remote value

- **WHEN** an order is created without an explicit channel
- **THEN** `channel` records 本地申请
- **AND** the channel value set contains 远程申请 as a defined but unenabled value

#### Scenario: Booking time anchors the pre-registration slot

- **WHEN** an order is created with a future `booking_time`
- **THEN** the document persists with that timestamp as its pre-registration slot anchor
- **WHEN** an order is created without `booking_time`
- **THEN** the document persists with `booking_time` NULL and the order is not counted
  against any slot

#### Scenario: Registration type records the entry category

- **WHEN** an order is created through the walk-in branch (no future `booking_time`)
- **THEN** the document persists with `registration_type` `WALK_IN`
- **WHEN** an order is created through the pre-registration branch (a future
  `booking_time`)
- **THEN** the document persists with `registration_type` `PRE_REGISTERED`
- **AND** a client body posting a `registration_type` value has no effect — the stamp
  is server-owned

#### Scenario: Exam room anchors the exam destination

- **WHEN** an order is created through either entry branch (walk-in or
  pre-registration) with a validated room reference
- **THEN** the document persists with that `room_id` stamped — the room is chosen at
  creation (预约时选房 for pre-registered orders, 现场选房 for walk-ins), never
  derived
- **WHEN** a legacy order predates the column
- **THEN** `room_id` reads NULL and the order still loads (the column is nullable; the
  display layer renders the missing room as '—')

### Requirement: Document State Machine

The kernel SHALL drive every order through a single state machine —
已登记 →(检查开始)→ 检查中 →(诊断抢占)→ 诊断中 →(完成报告)→ 已完成 →(打印)→ 已打印 —
with the branch 已取消 (from 已登记, 检查中, or 诊断中, refused once any report row is
已出). 预登记 (booking), walk-in registration, and HIS two-phase confirm enter directly as
已登记 (预约=预登记, user ruling 2026-11-24 — the arrival-free model). The machine
defines NO 已预约 and NO 取消预约 state: the former arrival vocabulary and its edges are
removed (user ruling 2026-11-26, six-state model — the 登记 order-status machine).
Forward edges stay permissive (every later stage is reachable from each earlier live
state) so an order cannot strand while a stage caller is absent; backward moves and
terminal-state exits do not exist. The kernel SHALL reject any other transition with a
client-error signal and leave the stored status unchanged. Under the report partition
(report-partition, 2026-12-30) the 完成报告 edge is AGGREGATED: the order flips 已完成
only when its LAST unsigned report row signs — every report row 已出 — and the
已出 guards read ANY report row, not a single report.

#### Scenario: Booking enters at 已预约

<!-- scenario superseded in place: the retired shape (entering 已预约) survives only
in this comment for history; the 2026-11-24 ruling 预约=预登记 landed the 已登记 entry
and the 2026-11-26 six-state ruling removed the state itself -->

- **WHEN** a 预登记 (booking) creates an order
- **THEN** the order is stored in the 已登记 state
- **AND** the machine defines no 已预约 state — the former arrival step and its
  签到 edge are gone

#### Scenario: Walk-in and HIS confirm enter at 已登记

- **WHEN** a walk-in registration commits without a booking
- **THEN** the order is stored in the 已登记 state
- **AND** the same holds for an order confirmed from the HIS intake cache

#### Scenario: Happy path advances through each stage

- **WHEN** 检查开始, 诊断抢占, 完成报告, and 打印 fire in sequence on a live order
- **THEN** the status advances 已登记 → 检查中 → 诊断中 → 已完成 → 已打印, each step
  persisted
- **AND** the forward-permissive edges let every later stage fire from each earlier
  live state (e.g. 诊断抢占 from 检查中 or directly from 已登记)

#### Scenario: Order completes only when every report row is signed

- **WHEN** a report row of a multi-report order signs (完成报告) while at least one
  other row is unsigned
- **THEN** the order stays 诊断中 and the signed row alone becomes 已出
- **WHEN** the LAST unsigned report row signs
- **THEN** the order flips to 已完成 in the same transaction

#### Scenario: Cancellation branches split by stage

<!-- scenario superseded in place by the 2026-11-26 six-state ruling: the retired
shape (the 取消预约 branch from 已预约 and the two-way split) survives only in this
comment for history -->

- **WHEN** cancellation fires on a 已登记, 检查中, or 诊断中 order none of whose
  report rows is 已出
- **THEN** the order lands in 已取消
- **WHEN** cancellation fires on an order with at least one 已出 report row (or on an
  order already in 已完成 or 已打印)
- **THEN** it is refused and the status is unchanged

#### Scenario: Illegal transition rejected

- **WHEN** a transition not defined by the state machine fires (e.g. 诊断中 back to
  已登记, any move out of 已打印, or the removed 已预约 vocabulary)
- **THEN** the kernel rejects it with a client-error signal
- **AND** the stored status is unchanged

## ADDED Requirements

### Requirement: Report Partition Strategy Source

The kernel SHALL resolve the report partition strategy through a department-neutral
port whose only implementation reads the setting domain's per-modality strategy via
the internal endpoint (report-partition coordination doc, 2026-12-30). A modality
with NO configured row resolves to `SPLIT_ALL` — split is the no-configuration
default and MERGE_ALL exists only as an explicit row (2026-12-30 ruling). The
registration transaction SHALL apply the resolved strategy inside its existing
transactional boundary, and any partition write (registration, split, merge) SHALL
validate exactly-once coverage — the union of the order's report rows' `item_ids`
equals the order's item set with no overlap — refusing the write with a client error
when violated. The port failure SHALL fail the registration (no silent split/merge
fallback): an unreadable strategy is a 5xx, never a guessed partition.

#### Scenario: Missing configuration resolves to split

- **WHEN** registration commits for a modality with no strategy row
- **THEN** the port returns `SPLIT_ALL` and one report row per item is created

#### Scenario: Merge row collapses the order to one report

- **WHEN** registration commits for a modality whose strategy row reads `MERGE_ALL`
- **THEN** a single report row covering all of the order's items is created

#### Scenario: Strategy read failure fails registration

- **WHEN** the internal strategy endpoint is unreachable or errors during
  registration
- **THEN** the registration transaction fails with a server error
- **AND** no order row is persisted (no fallback partition is guessed)
