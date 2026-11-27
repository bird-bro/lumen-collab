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

- **Change name**: us-order-query-extend
- **Problem to solve**:
The US registration workbench's wide-list query has two backend gaps (coordination doc
`us-registration-wide-list`, 拍板 04/05, prototype `docs/prototypes/us-registration-wide-list.html`):
1. **The time filter binds `create_time`, so a pre-registered order disappears on its exam day.**
   A 预登记单 created Monday for a Wednesday slot (`booking_time` = Wednesday, `registration_type`
   = PRE_REGISTERED, status already REGISTERED) is invisible under the Wednesday "today" filter —
   the v2 拍板⑩ promise 「到日出现在当日列表」 never lands. Meanwhile the card display already rides
   the 检查时间 anchor (2026-11-26 ruling): display and query sit on DIFFERENT time keys.
2. **The 检查室 condition is missing.** The room model landed (us-order-exam-room: `exam_order.room_id`

<!-- AI summary: the wide-list time range stops bounding create_time and bounds the
exam-time anchor COALESCE(booking_time, create_time) instead (params unchanged), and the
page/meter query gains an exact roomId condition — both inside the ONE shared predicate
builder. -->
- **In scope**: `RegistrationOrderPageQuery` +`roomId`; `RegistrationOrderServiceImpl.appendWideConditions`
  (anchor predicate swap + room eq); the shared meter builder inherits both (no separate meter code);
  `lumen-us` tests for the anchor semantics + room filter + parity.

- **Out of scope**: no schema/index work (functional index deferred until felt); no
  申请/报告/审核 doctor-time conditions; no contract param renames; no frontend work
  (consumed by us-registration-wide-web); no kernel changes.

## Approved Behavior

<!-- AI: review and confirm these verification scenarios -->
- `specs/us-station/spec.md`
5:### Requirement: Workbench Query Surface
27:#### Scenario: Status multi-select composes with the wide conditions
32:#### Scenario: Snapshot conditions hit the jsonb document
38:#### Scenario: Exam-item name matches fuzzily across the jsonb array
44:#### Scenario: 检查室 condition filters by the order's room
55:#### Scenario: 检查时间 range bounds the exam-time anchor
68:#### Scenario: A pre-registered order appears on its booked day
80:#### Scenario: Status counts respect the filters
92:#### Scenario: The rail quick-search OR-matches the identity handles


## Design Constraints

- **Architecture/Decisions**:
- **D1 — anchor via `apply` positional binds**: `.apply("COALESCE(booking_time, create_time) >= {0}", start)`
  / `.apply("... <= {0}", end)`, each guarded by its own non-null check, AND-composed. Matches the
  jsonb-condition idiom already in the builder; `booking_time` is nullable-by-design (walk-ins) and
  COALESCE is total, so no NULL-trap (the icon-guard `IS DISTINCT FROM` hazard does not apply —
  this is a range predicate, not an inequality filter over nullable keys).
- **D2 — `roomId` via typed `.eq`**: `wrapper.eq(query.getRoomId() != null, "room_id", query.getRoomId())`.
  The query DTO gains `private Integer roomId;` (JSON number per the house Integer-id rule). Null =
  no condition (全部). No NOT-NULL anchoring needed: legacy rows with null `room_id` simply never
  match a room-filtered query — the spec states this (they are the pre-us-order-exam-room backlog).
- **D3 — meter rides the same builder**: `statusCounts` keeps calling `appendWideConditions(..., false)`;
  the room + anchor conditions land in the meter for free. The spec's meter clauses are covered by
  the shared-builder structure, asserted by the existing parity test family.
- **Technical constraints**:
- JDK 11 reactor build from `lumen-sev/` (`./mvnw -pl lumen-us -am test -q`); QueryWrapper
  string-column route with positional `apply` binds (the house jsonb-condition idiom);
  Integer ids as JSON numbers; no Flyway migration (booking_time/room_id already exist);
  never-modify rule respected — `appendWideConditions` is edited in place only where the
  two time bounds sit, the rest of the builder stays byte-identical.

## Task Batches

<!-- AI: review task batching; adjust goals/inputs/outputs per batch -->
5:- [ ] 1.1 Red: `UsRegistrationApiTests` — a room-filtered page query returns only that room's orders and an empty/absent `roomId` returns all; the meter narrows identically (the existing page/meter parity fixture gains the room case)
6:- [ ] 1.2 Green: `RegistrationOrderPageQuery` gains `Integer roomId`; `appendWideConditions` adds `wrapper.eq(query.getRoomId() != null, "room_id", query.getRoomId())`
7:- [ ] 1.3 API spec/type client: the delta's 检查室 scenario stays the L2 anchor; the frontend consumes via `us-registration-wide-web` (no lumen-web work in this change)
11:- [ ] 2.1 Red: `UsRegistrationApiTests` — the pre-registered fixture (created D1, `booking_time` D2): a D2-only range MATCHES (page + meter), a D1-only range does NOT; a 现场单 anchors `create_time` (both ranges behave as before)
12:- [ ] 2.2 Green: `appendWideConditions` swaps the two `create_time` bounds for `.apply("COALESCE(booking_time, create_time) >= {0}", ...)` / `<= {0}` (design D1, positional binds, per-bound null guard)
13:- [ ] 2.3 Refactor check: the shared-builder shape is untouched (no copy-paste into the meter path — D3 is structural); `./mvnw -pl lumen-us -am test -q` green
17:- [ ] 3.1 `openspec verify` L1/L2/L3 — the full `lumen-us` suite green (JDK 11, reactor build from `lumen-sev/`); verify.md overall PASS

## Test Obligations

<!-- AI: identify behaviors requiring failing-test-first from scenarios above -->
- **Behaviors requiring failing-test-first**: the room-filtered page+meter scenario
  (「检查室 condition filters by the order's room」) and the anchor semantics
  (「检查时间 range bounds the exam-time anchor」 + 「A pre-registered order appears on
  its booked day」) — both are new observable behavior; red tests first in
  `UsRegistrationApiTests`.
- **Required edge cases**: empty/absent `roomId` = no condition; null `booking_time`
  walk-in anchors create_time (existing behavior unchanged); a D1-only range excludes the
  D2-anchored pre-registration; meter parity under room + anchor filters.
- **Regression-sensitive areas**: the existing wide conditions (status IN, keyword OR,
  snapshot equals, exam-item fuzzy) and the zero-filled six-state meter — the parity
  fixtures must stay green untouched.

## Execution Mode

- **Mode**: `Batch Inline`
- **Selection rationale**: 7 tasks, single module (`lumen-us`), no cross-module deps, no
  risk indicators — two tight TDD pairs (room, anchor) + a verify sweep; batch inline
  beats task-by-task ping-pong.

## Verification Dimensions

| Dimension | Status | Findings |
|:--|:--|:--|
| Completeness | Pending | - |
| Correctness | Pending | - |
| Coherence | Pending | - |

**Overall**: Pending

## Review Gates

- **Mandatory review points**: the anchor predicate binds positionally (no string
  interpolation of user input — SQL-injection surface); the meter builder stays shared
  (no duplicated condition code).
- **Blocking categories**: any schema/kernel change creeping in; any contract param
  rename; any new condition living outside `appendWideConditions`.

## Escalation Rules

- **When to rewind to proposing**: new scope appears; key design assumption wrong; interfaces change materially
- **When NOT to continue**: contract intent lock no longer matches proposal scope
