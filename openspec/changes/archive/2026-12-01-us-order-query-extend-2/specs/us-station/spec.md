# us-station Delta — us-order-query-extend-2

## MODIFIED Requirements

### Requirement: Workbench Query Surface

The page query SHALL serve the two-state workbench's wide-list state (拍板 03-B, the
RCP ∪ EIS condition union; extended by us-registration-wide-list 拍板 04/05 and widened by
us-order-query-extend-2, 2026-11-30) over `GET /api/v1/us/orders` behind `us:order:list`:
status multi-select (IN semantics; empty = all), the rail quick-search `keyword` (ONE text
box OR-matching the identity handles — patient name, accession (检查号; the v1 影像号 rides
the accession family), snapshot `patId`/`cardNo` — AND-composed with the other wide
conditions), accession number fuzzy, patient name fuzzy (jsonb snapshot), patient-id exact
(snapshot `patId`), patient-source MULTI-select (IN semantics over the snapshot key; empty =
all — widened from exact by us-order-query-extend-2), card-no exact (snapshot `cardNo`),
exam-item name fuzzy over the `exam_items` jsonb array, the 检查室 MULTI-select (`roomId`
as an IN-set against `exam_order.room_id`; absent/empty = no filter — widened from exact by
us-order-query-extend-2, 拍板 04-A superseded in place), the 检查时间 range bound on the
exam-time anchor `COALESCE(booking_time, create_time)` (拍板 05-A; params stay
`applyTimeStart`/`applyTimeEnd`), the NEW 登记时间 range bounding `create_time`
(`createTimeStart`/`createTimeEnd`), the NEW 报告医生/报告时间 contract placeholders
(`reportDoc` contains / `reportTimeStart`/`reportTimeEnd` — the params bind but NO order
carries a report source yet, so either filter truthfully matches ZERO rows; the real
predicate swaps in with the report-workflow proposal), the NEW 申请时间 date-level range
over the ext `apply_time` varchar free text (`hisApplyTimeStart`/`hisApplyTimeEnd` — the
`applyTime*` names are taken by the anchor; the filter casts the first 10 regex-guarded
characters to a date and bounds it by the full-day ends; malformed or blank rows silently
excluded), and the NEW 申请医生/申请科室 contains filters over the ext varchar columns
(`hisApplyDoctor`/`hisApplyDept` — HIS free text, 包含匹配). All conditions SHALL compose.
The status-count endpoint (`GET /api/v1/us/orders/status-counts`, same `us:order:list`
perm) SHALL return per-status counts under the SAME filter set minus the status condition;
every condition above — including the multi-select IN-sets and the six new ones — narrows
the meter with the list (ONE shared predicate builder).

#### Scenario: Status multi-select composes with the wide conditions

- **WHEN** the query carries multiple statuses together with any of the other conditions
- **THEN** the result rows match the status IN-set AND every other supplied condition

#### Scenario: Snapshot conditions hit the jsonb document

- **WHEN** the query carries patient-id, patient-source, or card-no
- **THEN** the match reads the corresponding `patient_snapshot` jsonb key (`patId` /
  `patientSource` / `cardNo`) — patient-id and card-no exact; patient-source IN over the
  snapshot value (widened from exact by us-order-query-extend-2: any listed source matches)

#### Scenario: Exam-item name matches fuzzily across the jsonb array

- **WHEN** the query carries an exam-item name fragment
- **THEN** orders whose `exam_items` jsonb array holds any item whose `itemName` contains the
  fragment match (per-element LIKE, no whole-document false positives)

#### Scenario: 检查室 condition filters by the order's room

<!-- us-registration-wide-list 拍板 04-A landed the exact room; us-order-query-extend-2
     (2026-11-30) widens it in place to the multi-select IN-set — the exact single value
     survives as the one-element case -->

- **WHEN** the query carries a `roomId` IN-set (one or more room ids, comma-joined binding)
- **THEN** the match bounds `exam_order.room_id` INTO that set (orders with a room outside
  the set or a null room do not match)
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

#### Scenario: 登记时间 range bounds the creation moment

- **WHEN** the query carries `createTimeStart`/`createTimeEnd` (full-day bounds)
- **THEN** the match bounds `exam_order.create_time` between the range ends — the audit
  registration moment, independent of the 检查时间 anchor
- **AND** an absent range applies no condition; the meter narrows identically

#### Scenario: 报告医生/报告时间 are truthful empty placeholders

<!-- us-order-query-extend-2 (2026-11-30 user ruling 占位定契约): the report source does
     not exist until the report-workflow proposal lands it. The params BIND and the
     predicate is the honest empty match — NOT a silent no-op returning every row. -->

- **WHEN** the query carries `reportDoc` or a `reportTimeStart`/`reportTimeEnd` range
- **THEN** the match returns ZERO rows — no order carries a report yet, so a report-doctor
  or report-time condition truthfully matches nothing
- **AND** the composition with the other conditions stays AND-shaped (a report condition
  over any row set yields the empty set)
- **AND** when the report-workflow proposal lands the report source, THIS predicate moves
  onto the real columns with the same param names (the contract is fixed now)

#### Scenario: 申请时间 range casts the free-text origin at date level

- **WHEN** the query carries `hisApplyTimeStart`/`hisApplyTimeEnd` (full-day bounds)
- **THEN** the match casts the ext `apply_time`'s first 10 regex-guarded characters to a
  date and bounds it between the range's dates — an order whose `apply_time` begins with a
  well-formed date inside the range matches
- **AND** rows whose `apply_time` is null, blank, or does NOT begin with a well-formed date
  silently do not match (the free-text column has no parse policy — V5 ruling; the cast
  never errors)
- **AND** the parameter names are `hisApplyTimeStart`/`hisApplyTimeEnd` — the `applyTime*`
  family stays owned by the 检查时间 anchor (拍板 05-A)

#### Scenario: 申请医生/申请科室 match fuzzily over the HIS origin

- **WHEN** the query carries `hisApplyDoctor` or `hisApplyDept`
- **THEN** the match bounds the corresponding ext varchar column (`apply_doctor` /
  `apply_dept`) to a contains (LIKE) comparison — HIS free text, 包含匹配 (user ruling
  2026-11-30, the patient-name/exam-item precedent)
- **AND** an absent parameter applies no condition; the meter narrows identically

#### Scenario: Status counts respect the filters

<!-- scenario superseded in place by the 2026-11-26 six-state ruling: the retired
key set (the former six-state enum incl. BOOKED/BOOKING_CANCELLED) survives only in
this comment for history; us-order-query-extend-2 widens the filter set the counts
respect with the multi-select IN-sets and the six new conditions -->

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
