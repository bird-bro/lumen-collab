# us-station Delta

## ADDED Requirements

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
amended row reads back through the existing view.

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

- **WHEN** the amendment's `bookingTime` is in the past (预登记时间不能早于当前时间),
  targets a modality with no live slot config (该检查类型未开通预登记), falls outside
  the open windows (预登记时间不在开台时间窗内), or lands on a slot at capacity
  (该时段已满 — counted EXCLUDING the amended order itself)
- **THEN** the kernel refusal surfaces verbatim with its Chinese message and nothing
  persists

#### Scenario: Clearing the booking converts the order in place

- **WHEN** the amendment carries a NULL `bookingTime` for a `PRE_REGISTERED` order
  (the patient arrived early — 清约转现场)
- **THEN** no slot validation runs, the order stops occupying its slot, and
  `registration_type` re-derives to `WALK_IN` — the response view row carries the
  flipped category and the anchor semantics follow the existing view rules
- **WHEN** the amendment supplies a strictly-future `bookingTime` for a `WALK_IN`
  order (补约转预约)
- **THEN** the full slot validation runs (self excluded) and `registration_type`
  re-derives to `PRE_REGISTERED`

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
