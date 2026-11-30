# Execution Contract

> Auto-generated compact bridge from planning artifacts.
> Do not duplicate full proposal/spec/design/tasks content here; cite source paths and line refs.
> Review AI-marked sections before applying. guard.sh checks contract existence + freshness.

## Source Map

- Proposal: `proposal.md`
- Specs: `specs/*/spec.md`
- Design: `design.md`
- Tasks: `tasks.md`

## Intent Lock

- **Change name**: us-order-edit-sev
- **Problem to solve**:
Every registration-order field is stamped at creation and the only later writes are
state transitions and cancel — the kernel defines NO edit operation, so the desk has
no way to handle real exceptions (booked patient arrives early → convert to walk-in,
reschedule, add/remove items, fix mistyped ext fields) short of cancel + recreate,
which burns the accession number and the order history. `us-order-exam-room`
explicitly deferred room editing to this proposal.

<!-- AI: summarize the above into 1-2 sentences -->
- **In scope**: The kernel gains an additive amendment operation (items full-replace
  / booking_time NULL-able / room / emgFlag — REGISTERED-gated, one transaction,
  accession+identity immutable, registration_type server-re-derived) with a
  caller-side self-excluded occupancy count (kernel validator untouched); lumen-us exposes
  `PUT /api/v1/us/orders/{id}` (`us:order:update`) with the identity-less body, the
  reused room validation, and the 1:1 ext update.
- **Out of scope**:
  No DDL/migration; patient identity/snapshot writes (patient domain — the
  archive-correction page is a separate proposal); MWL linkage; edit-log table /
  mandatory reason; radiology/endo adoption; concurrent-edit detection.

## Approved Behavior

<!-- AI: review and confirm these verification scenarios -->
- `specs/exam-workflow-kernel/spec.md`
5:### Requirement: Order Amendment
23:#### Scenario: A REGISTERED order amends in one transaction
34:#### Scenario: Non-REGISTERED orders refuse the amendment
40:#### Scenario: Re-booking re-validates the target slot excluding itself
53:#### Scenario: Item replacement keeps the accession and the modality tokens
- `specs/us-station/spec.md`
5:### Requirement: Registration Order Amendment
24:#### Scenario: The desk amends a REGISTERED order
37:#### Scenario: Slot refusals surface verbatim near their cause
46:#### Scenario: Clearing the booking converts the order in place
58:#### Scenario: The room is validated like creation and the ext rides the transaction
68:#### Scenario: Patient identity is not writable
77:#### Scenario: Perms gate the amendment


## Design Constraints

- **Architecture/Decisions**: `design.md` D1–D8 — additive `ExamOrderAmendmentService`
  (no existing create/transition/cancel method touched); the capacity validator's
  `excludeOrderId` OVERLOAD (existing signature byte-identical; count predicate adds
  `id != :excluded`); `registration_type` re-derivation from the FINAL booking_time
  (create-branch derivation invoked, not copied); room validation = the create path's
  shared private step (fail-CLOSED internal detail read); ext 1:1 in the SAME
  transaction (hooks are registration-time only); response = the refreshed view via
  the create builder; refusal map D5 (verbatim, A0400); last-write-wins (D6, no
  optimistic locking).
- **Technical constraints**: JDK 11 reactor builds from `lumen-sev/` (JAVA_HOME
  pinned; `./mvnw test -q`); never-modify public methods (additions only, no public-method rewrites);
  house service + `impl/` layout (interface javadoc on the interface, `@Service` on
  the impl); no new ledger version (every column exists); the suite stubs Feign via
  the `@MockBean` seam.

## Task Batches

<!-- AI: review task batching; adjust goals/inputs/outputs per batch -->
- **Batch 1 (kernel amendment service, TDD)**: tasks 1.1–1.3 — REGISTERED amend +
  category re-derivation + accession/identity immutability; five-way status gate;
  empty-items refusal.
- **Batch 2 (us amendment surface, TDD)**: tasks 2.1–2.3 — PUT endpoint (perm gate,
  refreshed-view response, ext 1:1); refusals verbatim incl. the caller-side
  self-excluded slot dance (count `.ne(id)` + untouched validator); 清约转现场 /
  补约转预约.
- **Batch 3 (regression)**: task 3.1 — full reactor suite green.

## Test Obligations

<!-- AI: identify behaviors requiring failing-test-first from scenarios above -->
- **Behaviors requiring failing-test-first**: REGISTERED amendment persistence +
  category re-derivation + accession/identity immutability; the five-way status
  gate; empty-items refusal; the caller-side self-excluded slot dance (same-window
  re-save at full self-count passes; genuinely full slot refuses); the PUT endpoint
  (perm gate, refreshed-view response, ext 1:1); room refusals + fail-CLOSED
  validation read; 清约转现场 / 补约转预约; identity keys change nothing.
- **Required edge cases**: bookingTime NULL runs no slot validation; the
  first-item modality token scopes occupancy; a past/unconfigured/out-of-window
  bookingTime refuses verbatim; audit stamps (update_by/update_time) move.
- **Regression-sensitive areas**: the pre-registration create path (the host count
  dance is shared ground — the amend path must not perturb it); the six-state machine edges;
  the status-count/page surfaces (untouched).

## Execution Mode

- **Mode**: `SDD`
- **Selection rationale**: 9 tasks across TWO modules (lumen-core kernel service +
  lumen-us endpoint) with a cross-module dependency chain (kernel amendment → host
  endpoint) — the SDD coordination doc tracks the batches (the us-order-exam-room-sev
  precedent).

## Verification Dimensions

| Dimension | Status | Findings |
|:--|:--|:--|
| Completeness | Pending | - |
| Correctness | Pending | - |
| Coherence | Pending | - |

**Overall**: Pending

## Review Gates

- **Mandatory review points**: 
- **Blocking categories**: 

## Escalation Rules

- **When to rewind to proposing**: new scope appears; key design assumption wrong; interfaces change materially
- **When NOT to continue**: contract intent lock no longer matches proposal scope
