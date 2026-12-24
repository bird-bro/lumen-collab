# Spec Delta — us-station

## MODIFIED Requirements

### Requirement: Registration Surface

The module SHALL expose the registration lifecycle over `/api/v1/us/orders/**`: create an
order from a patient-registry identity + 检查项目 (setting-catalog references snapshotted into
`exam_items`), page-query orders, and cancel with a reason. Creation SHALL
enter `REGISTERED` for every path in ONE transaction (拍板 02-B 提交即登记; 预约=预登记, user
ruling 2026-11-24): a null/absent `bookingTime` is a 现场单 stamped `registration_type`
`WALK_IN`; a strictly-future one is a 预登记 stamped `PRE_REGISTERED` that enters `REGISTERED`
as well, only after the kernel pre-registration validation passes — the composed flow runs the
capacity dance and the aggregate registration inside ONE transaction while the patient-registry
port resolve stays OUTSIDE it (kernel design D8). The `registration_type` stamp is SERVER-OWNED
(never read from the client body). The kernel A0400 refusals surface VERBATIM with nothing
persisted. Creation SHALL issue `accession_no` through the `NumberIssuerPort` (the kernel
resolves the accession rule token from the 编号类型 family — the adapter never picks a rule)
inside the creation transaction, and the HTTP surface SHALL gate every action behind the
`us:order:*` permission family. Each picked 项目 reference SHALL carry that item's modality
token from the setting catalog (the dict-1024 value), so the kernel issues the accession under
the modality-scoped rule when one exists and the family global rule otherwise. The create SHALL
store the body's `cardNo` into the patient snapshot (the additive jsonb key — the card-no
workbench query condition reads it). The former 登记 transition endpoint is REMOVED — the
machine no longer defines the `BOOKED` arrival edge (user ruling 2026-11-26, six-state model;
the page already dropped the 登记 action, us-prereg-as-registered-web). The page view rows
SHALL carry `createTime` / `createBy` (the 登记时间/登记人 stamps — the create stamps serve
BOTH kinds; the earlier `registered_time`/`registered_by` idea is retracted) and
`registrationType` alongside `bookingTime`. **`booking_time` is the FIXED 检查时间 anchor and
SHALL never persist NULL (us-walkin-exam-anchor, user ruling 2026-12-01 — the diagnosis
worklist queries the worklist by this column, not a COALESCE expression): the walk-in branch
stamps the registration moment (the `create_time` instant) as the anchor; the pre-registration
branch keeps the requested slot.** Creation SHALL additionally require the exam
room (user ruling 2026-11-26: 检查室必选, 默认上次房间 is a frontend affordance — the
server refuses a roomless body): the create body's `roomId` is validated to exist, be
enabled, and belong to the station's department, then stamped onto the order for BOTH
entry branches (预约时选房 for pre-registered, 现场选房 for walk-ins). The page view rows
SHALL carry `roomId` + `roomName` (the name joined at read time; a dangling id yields a
null name) and `registrarName` (us-order-registrar-column: the 检查医生 column reads the
EIS 登记医生 position — the order's `create_by` uid batched-resolved to the user's
display name through the system service's internal user directory; an unresolvable uid
yields a null name, rendered "—" frontend-side). The slot-occupancy counts (create + amend
dances) SHALL exclude `WALK_IN` orders (their anchor is the registration moment, never a
booked slot — a stamped walk-in inside a today window must not inflate a bookable slot's
occupancy; the category column is varchar NOT NULL with the V6 default backfill, so the
scope is a plain not-equal).

#### Scenario: Create a booked order

<!-- scenario superseded in place by the 2026-11-24 ruling 预约=预登记 and re-superseded
     by the 2026-12-01 fixed-anchor ruling: the retired shapes (future → BOOKED; walk-in
     NULL anchor) survive only in this comment for history -->

- **WHEN** an authorized client posts a create body with a resolved patient identity, 检查项目
  references each carrying the item's modality token, a validated `roomId`, and NO
  `bookingTime`
- **THEN** the order persists with status `REGISTERED` and `registration_type` `WALK_IN`
  (提交即登记 — the 拍板 02-B derived entry), an `accession_no` issued by the platform number
  rule resolved by that modality scope (or the family global rule when no scoped rule exists),
  the patient snapshot stored with the body's `cardNo`, the `room_id` stamped, the
  `booking_time` anchor stamped with the registration moment (never NULL), and the id
  returned
- **WHEN** the same create carries a strictly-future `bookingTime`
- **THEN** the order persists with status `REGISTERED` (预登记=已登记) and `registration_type`
  `PRE_REGISTERED` with the requested `booking_time` as its slot anchor and the same `room_id`
  stamp — the capacity validation having passed inside the same transaction

#### Scenario: Invalid pre-registration is refused verbatim

- **WHEN** a create carries a `bookingTime` that is in the past (预登记时间不能早于当前时间),
  targets a modality with no live slot config (该检查类型未开通预登记), falls outside the
  modality's open windows (预登记时间不在开台时间窗内), or lands on a slot at capacity
  (该时段已满)
- **THEN** the kernel A0400 refusal surfaces verbatim with its Chinese message and nothing
  persists

#### Scenario: Create refuses a missing or invalid room

<!-- added by us-order-exam-room: the exam-room ruling 2026-11-26 -->

- **WHEN** a create body carries no `roomId` (检查室不能为空)
- **THEN** the refusal surfaces as a validation error and nothing persists
- **WHEN** a create body carries a `roomId` that does not exist, is disabled, or belongs
  to another department (检查室不存在或未启用)
- **THEN** the refusal surfaces with that message and nothing persists — the room scope is
  the station's department, resolved server-side

#### Scenario: Below-capacity pre-registration occupies the slot

- **WHEN** a pre-registration create passes the capacity validation against the us schema's
  own live not-cancelled count in the resolved slot window
- **THEN** the order persists as `REGISTERED` with the requested `booking_time` and the
  window's live count increases by one

#### Scenario: The create result carries the derived state

<!-- scenario superseded in place: registrationType + the operator stamps join the
response/view under the same scenario name; the anchor echo is total under the
fixed-anchor ruling -->

- **WHEN** any create succeeds
- **THEN** the response carries the derived `status`, the echoed `bookingTime` (non-null for
  EVERY created order — the walk-in echo is the registration moment), and the
  `registrationType`, and the page view rows carry `bookingTime`,
  `registrationType`, the operator stamps `createTime`/`createBy` (登记时间/登记人 = the
  create stamps for both kinds), and the room pair `roomId`/`roomName`

#### Scenario: Illegal transition is refused verbatim

- **WHEN** a client attempts a state jump the kernel state machine forbids (e.g. a cancel
  whose report is 已出, or any backward move)
- **THEN** the kernel refusal surfaces verbatim and the order state is unchanged

#### Scenario: Cancel carries a reason

<!-- scenario superseded in place by the 2026-11-26 six-state ruling: the retired
shape (the machine's reserved BOOKING_CANCELLED branch) survives only in this
comment for history -->

- **WHEN** an authorized client cancels a live order with a reason
- **THEN** the order lands in `CANCELLED` with the reason stored — the six-state machine has
  ONE cancel landing (已取消 from 已登记/检查中/诊断中 per the kernel edges); the former
  `BOOKING_CANCELLED` branch is removed

#### Scenario: Modality reaches the issuer port

- **WHEN** the create body's first item reference carries modality `US`
- **THEN** the kernel port receives the 登记号 family together with that modality token and
  the order stores the item references with their modality intact

#### Scenario: The page rows carry the registrar's display name

<!-- us-order-registrar-column: the 检查医生 column's data source (EIS 登记医生
     position, us-registration-wide-list 2026-11-30 ruling) -->

- **WHEN** the page query returns rows
- **THEN** each row carries `registrarName` — the row's `create_by` uid resolved through the
  system service's internal user directory in ONE batched lookup per page (the room-name join
  precedent), never one call per row
- **AND** an unresolvable uid (deleted/foreign user) yields a null `registrarName` (the
  frontend renders the em dash), never a failed page

#### Scenario: A stamped walk-in never occupies slot capacity

<!-- us-walkin-exam-anchor: the occupancy scope excludes WALK_IN on both dances -->

- **WHEN** a walk-in order's anchor (its registration moment) falls inside a bookable slot
  window and a pre-registration create or amendment later targets that window
- **THEN** the occupancy count excludes the walk-in (category-scoped) — the slot's count
  reads only its genuinely booked (non-`WALK_IN`) orders
- **AND** a pre-registration refused 该时段已满 names a genuinely full slot of booked orders,
  never one inflated by walk-in traffic
- **AND** the slot-options picker's per-cell booked counts carry the SAME scope (the
  picker mirrors the create/amend predicate)

### Requirement: Registration Order Amendment

The module SHALL expose the registration-order amendment over
`PUT /api/v1/us/orders/{id}` behind `us:order:update` (the F-node retired with the
登记 action left this perm seeded — NO menu migration). The body SHALL carry the
desk-owned facts only — 检查项目 references (each with its modality token),
`roomId` (required), `bookingTime` (nullable), the emergency flag, and the US ext
block — and SHALL carry NO patient-identity fields: the endpoint SHALL refuse or
ignore any identity-bearing payload keys, and the patient reference / snapshot are
NEVER writable through this surface (coordination ruling 4 — archive corrections
ride the patient domain; the amendment UI links to the future archive-correction
page). The host SHALL validate the room with the SAME exists/enabled/department
check the create path runs (the internal room detail read, fail-CLOSED — 检查室不能
为空 / 检查室不存在或未启用), update `us_registration_ext` 1:1 in the same service
transaction, and return the refreshed order view row. Every kernel refusal (the
REGISTERED gate 仅已登记状态可修改, the slot family, 检查项目不能为空) SHALL surface
VERBATIM with nothing persisted. The status-count/page surfaces are untouched — the
amended row reads back through the existing view. **The amendment SHALL keep the
fixed anchor total (us-walkin-exam-anchor, 2026-12-01): a NULL-request 清约 stamps the
order's `create_time` as the final anchor (the anchor never goes back to NULL) before
the kernel amendment runs; a request whose anchor EQUALS the stored one (second
precision) passes through with NO slot dance — a walk-in edit re-sending its own
(past) anchor must not hit the future-guard A0400; the slot dance runs only when the
request anchor DIFFERS from the stored one.**

#### Scenario: The desk amends a REGISTERED order

- **WHEN** an authorized client PUTs the amendment body (items with modality tokens,
  a validated room, a nullable booking time, the emergency flag, the ext block) for
  a `REGISTERED` order
- **THEN** the order persists with the amended facts, the re-derived
  `registration_type`, and the ext row updated 1:1, and the response carries the
  refreshed view row (status / `registrationType` / `bookingTime` / `roomId` /
  `roomName` / item summary all current)
- **WHEN** the same PUT targets an order that is not `REGISTERED`
- **THEN** the kernel refusal 仅已登记状态可修改 surfaces verbatim and nothing
  persists

#### Scenario: Slot refusals surface verbatim near their cause

- **WHEN** the amendment's `bookingTime` differs from the stored anchor and is in the
  past (预登记时间不能早于当前时间), targets a modality with no live slot config (该检查
  类型未开通预登记), falls outside the open windows (预登记时间不在开台时间窗内), or lands on
  a slot at capacity (该时段已满 — counted EXCLUDING the amended order itself AND every
  `WALK_IN` order)
- **THEN** the kernel refusal surfaces verbatim with its Chinese message and nothing
  persists

#### Scenario: Clearing the booking converts the order in place

<!-- us-walkin-exam-anchor re-anchoring: the NULL request stamps create_time — the
     anchor is total after every write path -->

- **WHEN** the amendment carries a NULL `bookingTime` for a `PRE_REGISTERED` order
  (the patient arrived early — 清约转现场)
- **THEN** no slot validation runs, the order stops occupying its slot, the final
  anchor stamps the order's `create_time` (never NULL), and
  `registration_type` re-derives to `WALK_IN` — the response view row carries the
  flipped category and the re-anchored (non-null) `bookingTime`
- **WHEN** the amendment supplies a strictly-future `bookingTime` that differs from the
  stored anchor for a `WALK_IN` order (补约转预约)
- **THEN** the full slot validation runs (self AND walk-ins excluded) and
  `registration_type` re-derives to `PRE_REGISTERED`

#### Scenario: The room is validated like creation and the ext rides the transaction

- **WHEN** the amendment body carries a room that does not exist, is disabled, or
  belongs to another department (or no room at all)
- **THEN** the refusal surfaces (检查室不能为空 / 检查室不存在或未启用) and nothing
  persists — the validation read failing (system down) refuses fail-CLOSED
- **WHEN** a valid body amends successfully
- **THEN** the ext block (妊娠状态/孕周/备注/申请三元组) updates `us_registration_ext`
  1:1 inside the same transaction and the view row reflects the new ext values
- **AND** the web always sends the ext block IN FULL — a body that omits the ext block
  entirely leaves the stored ext row untouched (the server's null-block default is
  no-op, never a clear)

#### Scenario: Patient identity is not writable

- **WHEN** an amendment body carries patient-identity-bearing fields (the resolve
  block / demographics)
- **THEN** the endpoint ignores them for the aggregate (or refuses the request) —
  the stored `patient_uid` and patient snapshot are untouched by any amendment, and
  identity corrections propagate exclusively through the patient domain's
  `PATIENT_CHANGED` snapshot-refresh wiring

#### Scenario: Perms gate the amendment

- **WHEN** a client without `us:order:update` attempts the PUT
- **THEN** the authorization layer refuses the request before the service body runs

#### Scenario: Re-sending the current anchor amends without the slot dance

<!-- us-walkin-exam-anchor: the walk-in edit unblocked -->

- **WHEN** the amendment's `bookingTime` equals the stored anchor (second precision) —
  e.g. a walk-in edit whose dialog re-sends the registration moment, or a pre-reg
  edit whose slot is unchanged
- **THEN** no slot dance runs (no future-guard, no window, no occupancy read), the
  facts amend, and the category re-derivation reads the SAME category the anchor
  already implies
