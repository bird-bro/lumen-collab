# Proposal: us-order-edit-sev

> Cross-stack feature `us-order-edit` — backend half. The frontend half is
> `us-order-edit-web`; shared decisions and the five user rulings (2026-11-27) live
> in `openspec/coordination/us-order-edit.md`. UI authority:
> `docs/prototypes/us-order-edit.html`.

## Why

Every registration-order field is stamped at creation and the only later writes are
state transitions and cancel — the kernel defines NO edit operation, so the desk has
no way to handle real exceptions (booked patient arrives early → convert to walk-in,
reschedule, add/remove items, fix mistyped ext fields) short of cancel + recreate,
which burns the accession number and the order history. `us-order-exam-room`
explicitly deferred room editing to this proposal.

## What Changes

- **New kernel capability — Order Amendment**: lumen-core gains an amendment
  operation on the registration order aggregate: full-replace of `exam_items` (each
  reference keeps its modality token), `booking_time` (NULL allowed = 清约转现场),
  `room_id`, and the emergency flag — gated to `REGISTERED` (client-error refusal
  otherwise), persisted in ONE transaction. NO new DDL: every column already exists.
- **Capacity validation self-exclusion**: the pre-registration validator gains an
  overload taking the excluded order id — the amended order never counts itself, so
  a same-slot re-save never refuses its own move while a genuinely full target slot
  still refuses (该时段已满). The four create-time slot refusals surface VERBATIM.
- **registration_type server re-derivation**: at amend time the stamp re-derives from
  the FINAL `booking_time` (NULL → `WALK_IN`, future → `PRE_REGISTERED`) — the same
  server-owned posture as the create branch; a client body value has no effect.
- **accession immutability**: `accession_no` is NEVER re-issued by an amendment —
  numbers are issued once (the issuer-port posture); item changes touch `exam_items`
  only.
- **BREAKING-free new endpoint**: `PUT /api/v1/us/orders/{id}` behind `us:order:update`
  (the F-node retired with the 登记 action left this perm seeded and unused — NO menu
  migration). The body is the create body MINUS the patient identity block; the
  patient identity / snapshot are never writable through this surface (patient
  corrections ride the patient domain — coordination ruling 4). The room is validated
  by the host with the EXISTING exists/enabled/department check (fail-closed), the ext
  block updates `us_registration_ext` 1:1 in the same service transaction, and the
  response is the refreshed order view row (no view changes).
- **Audit**: the amendment relies on the aggregate's existing update stamps
  (`update_by`/`update_time`) — no edit-log table, no mandatory reason (YAGNI,
  ruling 5).

## Capabilities

### New Capabilities

(none — new requirements inside existing capabilities only)

### Modified Capabilities

- `exam-workflow-kernel`: ADDED requirement **Order Amendment** — the aggregate's
  edit operation (REGISTERED gate, full-replace items, slot re-validation with
  self-exclusion, category re-derivation, accession immutability).
- `us-station`: ADDED requirement **Registration Order Amendment** — the
  `PUT /api/v1/us/orders/{id}` surface, its body contract (identity-less), the
  host-side room validation, the ext update, and the verbatim refusal map.
