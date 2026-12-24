# Brief — Batch 2: US amendment surface (us-order-edit-sev, tasks 2.1–2.3)

> Full context: change dir `openspec/changes/us-order-edit-sev/` (design.md D2/D3/D4/D5
> authoritative; specs/us-station/spec.md = the ADDED Registration Order Amendment
> requirement). Batch 1 (kernel) is DONE: `ExamOrderAmendmentService` +
> `service/support/EntryCategoryPolicy` exist in lumen-core (commit 7293560).

## Tasks (TDD — failing test FIRST per task, confirm RED, then GREEN)

1. **2.1** Endpoint tests FIRST: `PUT /api/v1/us/orders/{id}` gated `us:order:update`
   (keyless perm refused); a valid body amends and the response carries the refreshed
   view row; the ext row updates 1:1 in the same transaction.
2. **2.2** Refusal + slot tests FIRST: roomless/foreign room → 检查室不能为空 /
   检查室不存在或未启用 (fail-CLOSED when the validation read dies); slot refusals
   verbatim with the occupancy count EXCLUDING the amended order itself
   (same-window re-save passes at full self-count; genuinely full slot refuses
   该时段已满); NULL bookingTime runs NO count/validator call; 清约转现场 (NULL →
   WALK_IN) and 补约转预约 (future → PRE_REGISTERED) re-derive; identity-bearing
   payload keys change nothing.
3. **2.3** Implement `RegistrationAmendRequest` DTO + `amendOrder` (interface + impl)
   + the controller PUT mapping.

## Recon facts (verified this session — do not re-derive)

- Controller `RegistrationController` (lumen-us): `@PreAuthorize("hasAuthority('us:order:xxx')")`
  style; `POST /orders` at :75; add `@PreAuthorize("hasAuthority('us:order:update')")`
  + `@PutMapping("/orders/{id}")`. The perm is ALREADY seeded (the retired 登记 F-node)
  — NO menu migration, NO V-number.
- Service: `RegistrationOrderService` / `RegistrationOrderServiceImpl` (house
  interface+impl layout). The create flow is the template: room validation shared
  private step → slot dance (`:249-259`: `examOrderMapper.selectCount(...)` then
  `examSlotCapacityService.validatePreregistration(modality, bookingTime, occupancy)`)
  → patient resolve → aggregate registration. The amend flow mirrors it MINUS the
  patient resolve: load row → room validation (SAME shared private step, fail-CLOSED)
  → slot dance ONLY when the amend's bookingTime is non-null, with the count query
  adding `.ne(ExamOrder::getId, orderId)` (design D2 — the kernel validator signature
  is UNTOUCHED) → kernel `examOrderAmendmentService.amend(...)` (joins the host tx,
  REQUIRED propagation) → ext 1:1 (`UsRegistrationExtMapper`, same transaction) →
  response = the refreshed `RegistrationOrderView` (reuse the create response's view
  builder path; no new view fields).
- DTO `RegistrationAmendRequest`: `examItems` (the create body's `ExamItemRef` list
  shape — refs + modality tokens), `roomId` (Integer, required), `bookingTime`
  (nullable), `emgFlag` (Integer), `ext` (the `UsRegistrationExt` block). NO identity
  fields — the missing fields ARE the contract (no resolve block, no demographics).
  Occupancy scope follows the FIRST item's modality token (the create dance's
  predicate).
- Kernel service from batch 1: `org.birdbro.lumen.core.service.ExamOrderAmendmentService`
  (gate 仅已登记状态可修改 / 检查项目不能为空 live there — do NOT duplicate them
  host-side). `org.birdbro.lumen.core.service.support.EntryCategoryPolicy` = the
  category derivation bean — the amend path INJECTS it (do not re-derive inline).

## Batch-1 review minors to absorb (cheap, reviewer-asked)

1. Add ONE javadoc sentence to `EntryCategoryPolicy` (lumen-core): the lumen-us host
   create path still carries its own inline stamps
   (`RegistrationOrderServiceImpl` ~:190/:264); the amend path (batch 2) adopts this
   policy — the "single home" becomes real for the amend surface.
2. Two one-line test additions in lumen-core `ExamOrderAmendmentServiceTests`:
   emgFlag null → 0 twin pin; 检查单不存在 refusal. (Run the lumen-core tests once
   after adding.)

## Test conventions (lumen-us)

- Follow `UsRegistrationApiTests` / `UsRegistrationRoomTests` +
  `UsRegistrationFixtures` / `UsApiTestBase` / `UsIntegrationTestBase`. New test
  class e.g. `UsRegistrationAmendApiTests` (the suite-base @MockBean seam stubs
  Feign — `SystemRoomApi` per the feign-consumer-test-seam precedent).
- **Shared test PG hazards**: fixtures MUST hard-delete (never soft-delete) and any
  NEW fixture family's prefix MUST be backfilled into the sweep test's prefix list
  (`UsRegistrationSweepTests`) — the smoke-test sweep ruling. Rollback/unique-uid
  patterns per the existing fixtures.
- The us tests run against the shared team test server (gitignored
  `lumen-sev/.env-test.local` must exist — unconfigured = explicit failure).

## Environment discipline

- EVERY mvnw invocation: `export JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-11.jdk/Contents/Home`
  first. Scoped runs: `./mvnw test -pl lumen-us -q -Dtest=...` per test class;
  redirect output to `reports/batch2-test.log`; report exit code + counts.
- **git: PATH-SCOPED ADDS ONLY** — the worktree carries untracked files from parallel
  sessions; never `git add -A`/`git add .`. English commit message, e.g.
  `feat(us): registration order amendment endpoint ...`.

## Report

Write `reports/batch2-us-amend-surface.md` (same format as batch 1; under 80 lines).
Then report status DONE/DONE_WITH_CONCERNS/BLOCKED/NEEDS_CONTEXT (≤15 lines).
