# Spec Delta — us-station

## MODIFIED Requirements

### Requirement: Workbench Query Surface

The page query SHALL serve the two-state workbench's wide-list state (拍板 03-B, the
RCP ∪ EIS condition union; extended by us-registration-wide-list 拍板 04/05) over
`GET /api/v1/us/orders` behind `us:order:list`: status multi-select (IN semantics; empty =
all), the rail quick-search `keyword` (ONE text box OR-matching the identity handles —
patient name, accession (检查号; the v1 影像号 rides the accession family), snapshot
`patId`/`cardNo` — AND-composed with the other wide conditions; user ruling 2026-11-26),
accession number fuzzy, patient name fuzzy (jsonb snapshot), patient-id exact (snapshot
`patId`), patient-source exact (snapshot), card-no exact (snapshot `cardNo`), exam-item
name fuzzy over the `exam_items` jsonb array, the 检查室 exact condition (`roomId` against
`exam_order.room_id`; absent/empty = no filter — 拍板 04-A), and the 检查时间 range bound
on the order's exam-time anchor `COALESCE(booking_time, create_time)` (拍板 05-A — 现场单
ride the registration moment, 预登记单 ride their booked slot; the API params stay
`applyTimeStart`/`applyTimeEnd`, the predicate is the only change). All conditions SHALL
compose. A status-count endpoint (`GET /api/v1/us/orders/status-counts`, same
`us:order:list` perm) SHALL return per-status counts under the SAME filter set minus the
status condition (EIS ReportStatusCheckbox semantics — the chips are the desk workload
meter), zero-filled for every document state machine status; the keyword, the room
condition, and the anchor range all narrow the meter with the list (ONE shared predicate
builder).

#### Scenario: Status multi-select composes with the wide conditions

- **WHEN** the query carries multiple statuses together with any of the other conditions
- **THEN** the result rows match the status IN-set AND every other supplied condition

#### Scenario: Snapshot conditions hit the jsonb document

- **WHEN** the query carries patient-id, patient-source, or card-no
- **THEN** the match reads the corresponding `patient_snapshot` jsonb key (`patId` /
  `patientSource` / `cardNo`) — patient-id and card-no exact, patient-source exact

#### Scenario: Exam-item name matches fuzzily across the jsonb array

- **WHEN** the query carries an exam-item name fragment
- **THEN** orders whose `exam_items` jsonb array holds any item whose `itemName` contains the
  fragment match (per-element LIKE, no whole-document false positives)

#### Scenario: 检查室 condition filters by the order's room

<!-- us-registration-wide-list 拍板 04-A: the room model landed with us-order-exam-room -->

- **WHEN** the query carries a `roomId`
- **THEN** the match bounds `exam_order.room_id` to that exact room (orders with a
  different room or a null room do not match)
- **AND** an absent/empty `roomId` applies no room condition (all rooms)
- **AND** the status-count meter applies the same room condition (the chips narrow with
  the room filter)

#### Scenario: Apply-time range bounds the registration moment

<!-- scenario superseded in place by us-registration-wide-list 拍板 05-A: the former
     shape (the range bounding `create_time` — 预登记单 invisible on their booked day)
     survives only in this comment for history; the NAME stays for delta-superset
     integrity, the bounds move to the exam-time anchor -->

- **WHEN** the query carries the time range (`applyTimeStart`/`applyTimeEnd`)
- **THEN** the match bounds the order's exam-time anchor `COALESCE(booking_time,
  create_time)` between the range ends — a 现场单 anchors its registration moment
  (`create_time`), a 预登记单 anchors its booked slot (`booking_time`)
- **AND** the API parameter names stay `applyTimeStart`/`applyTimeEnd` (zero contract
  change; only the predicate moves)

#### Scenario: A pre-registered order appears on its booked day

<!-- us-registration-wide-list 拍板 05-A: the v2 拍板⑩ 到日出现在当日列表 promise -->

- **WHEN** a 预登记单 is created on day D1 with `booking_time` on day D2 (D2 > D1), and the
  page query (or the status-count meter) carries a 检查时间 range covering D2 only
- **THEN** the order matches — it anchors its `booking_time`, so the desk's D2 「今天」
  list shows the booked arrival
- **AND** under a range covering D1 only the order does NOT match (its anchor is D2's
  slot; the desk reaches a booked order by ranging its exam day, and the creation moment
  stays auditable through the 创建时间 column, not the list filter)

#### Scenario: Status counts respect the filters

<!-- scenario superseded in place by the 2026-11-26 six-state ruling: the retired
key set (the former six-state enum incl. BOOKED/BOOKING_CANCELLED) survives only in
this comment for history -->

- **WHEN** the status-count endpoint receives the wide filter set WITHOUT the status
  condition
- **THEN** it returns one count per document state machine status (`REGISTERED`, `IN_EXAM`,
  `IN_DIAGNOSIS`, `COMPLETED`, `PRINTED`, `CANCELLED`), zero-filled, each counted
  under the same remaining filters

#### Scenario: The rail quick-search OR-matches the identity handles

- **WHEN** the query carries a non-blank `keyword`
- **THEN** an order matches when its snapshot name, its `accession_no`, its snapshot
  `patId`, or its snapshot `cardNo` contains the keyword (OR-composed; the 检查号 and
  the 影像号 ride the accession family in v1)
- **AND** the keyword AND-composes with the other wide conditions as usual
- **AND** the status-count meter applies the same keyword (the chips narrow with the
  search)
