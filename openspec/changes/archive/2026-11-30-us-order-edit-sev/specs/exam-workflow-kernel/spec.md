# exam-workflow-kernel Delta

## ADDED Requirements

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
`booking_time` after the amendment (NULL → `WALK_IN`, strictly-future →
`PRE_REGISTERED`), mirroring the create-branch stamp; a client-supplied category
value has no effect.

#### Scenario: A REGISTERED order amends in one transaction

- **WHEN** an amendment runs on a `REGISTERED` order carrying new items (each with
  its modality token), a new `booking_time` (or NULL), a new room reference, and the
  emergency flag
- **THEN** the order document persists with all four facts replaced, the status
  stays `REGISTERED`, the `accession_no` is unchanged, and the patient reference and
  snapshot are untouched
- **AND** the final `booking_time` determines the re-derived `registration_type`
  (NULL → `WALK_IN`; strictly-future → `PRE_REGISTERED`)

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

#### Scenario: Item replacement keeps the accession and the modality tokens

- **WHEN** an amendment replaces `exam_items` (items added, removed, or both)
- **THEN** the stored array is the full replacement with each item's modality token
  intact, the `accession_no` is unchanged, and an empty replacement is refused
  (检查项目不能为空)
- **AND** the first item's modality token scopes the slot-occupancy count, exactly
  as the create path scopes it
