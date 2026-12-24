# Batch 1 Report — Kernel amendment service (us-order-edit-sev, tasks 1.1–1.3)

## What was implemented

ADDITIVE kernel service pair on the registration-order aggregate (module `lumen-core`,
no existing file touched, no DDL):

- `ExamOrderAmendmentService` / `ExamOrderAmendmentServiceImpl` — the desk-owned
  full-replace amendment of a REGISTERED order's four facts (`exam_items` with
  verbatim modality tokens / `booking_time` NULL-allowed / `room_id` / `emg_flag`),
  one `@Transactional` (REQUIRED — joins the host tx). D5 refusals verbatim:
  `仅已登记状态可修改` (status gate, first) and `检查项目不能为空` (items guard),
  both `BusinessException(ERROR_A0400, …)` per the create-path precedent;
  检查单不存在 mirrors the state-machine service. The kernel validates NO slots or
  rooms (D2 — caller-side in batch 2).
- `service/support/EntryCategoryPolicy` — the single home of the NULL→WALK_IN /
  future→PRE_REGISTERED derivation; the impl INVOKES it (brief's sanctioned fallback:
  the create-branch stamps live in the lumen-us host's private flow, unreachable from
  the kernel — no existing public seam existed).
- Update mechanics: patch entity (only the 4 facts) + wrapper-explicit
  `.set(bookingTime)` — the wrapper set is REQUIRED for 清约 (null-ignoring
  `updateById` cannot write NULL); the patch-scoped SET list keeps accession_no /
  patient_uid / snapshot / status OUT of the statement. emgFlag null → 0 (the
  insertWithMembers backstop twin). Audit stamps ride the meta-fill, nothing hand-set.
- Signature deviation (brief-sanctioned "adjust"): `Integer orderId/roomId` (entity id
  is Integer/IdType.AUTO; `transition(Integer orderId, …)` precedent), not `Long`.

## TDD evidence

- RED: `./mvnw test -pl lumen-core -q -Dtest=ExamOrderAmendmentServiceTests` →
  EXIT=1 — `找不到符号 类 ExamOrderAmendmentService` (only failure after a test-side
  fix: fastjson is NOT on lumen-core's classpath — header JSON built literally).
- GREEN (after impl): same command → EXIT=0, 4/4 pass.
- Regression: `./mvnw test -pl lumen-core -q` (full module) → EXIT=0;
  surefire aggregate: 16 classes, 69 tests, 0 failures, 0 errors, 0 skipped.
- Log: `reports/batch1-test.log`.

Test notes: 清约 test pins the NULL write; audit pin binds the OPS `USER-HEADER`
request attribute (patient/us test-host precedent) and asserts `update_by=501` — this
also proves the update flows through the auto-filled entity path. Fixtures roll back
(@Transactional), run-unique patient_uid.

## Files changed (all new; commit 7293560, path-scoped adds)

- `lumen-sev/lumen-core/src/main/java/org/birdbro/lumen/core/service/ExamOrderAmendmentService.java`
- `lumen-sev/lumen-core/src/main/java/org/birdbro/lumen/core/service/impl/ExamOrderAmendmentServiceImpl.java`
- `lumen-sev/lumen-core/src/main/java/org/birdbro/lumen/core/service/support/EntryCategoryPolicy.java`
- `lumen-sev/lumen-core/src/test/java/org/birdbro/lumen/core/ExamOrderAmendmentServiceTests.java`

## Self-review findings

- Spec scenario coverage: amendment happy path (future→PRE_REGISTERED), 清约
  NULL→WALK_IN, five locked statuses refuse with nothing persisted, empty/null items
  refuse. "Slot re-validation excluding itself" + "first item's token scopes the
  count" are host-side (D2/batch 2) — correctly absent from the kernel.
- Architecture guard (no boot entry/controller) passes inside the module suite.
- `EntryCategoryPolicy` is public (consumed cross-package from service.impl — the
  requireModality-widening precedent); batch 2's host may inject the same bean.

## Issues / concerns

1. `update_time` does NOT move on updates in this OPS train: `EntityBase.updateTime`
   carries no `FieldFill.UPDATE` and `MetaObjectConfig` fills only `update_by` — the
   DB default stamps it at insert only. Design D1's "audit columns ride the existing
   auto-fill" is honored exactly as the platform does (no hand-set), and the test pins
   `update_by`; batch 2's view does not consume update_time, so no impact — flagged
   for awareness only.
2. A past non-null bookingTime stamps PRE_REGISTERED if a caller bypasses the host
   validator (unreachable through composed flows — the capacity validator refuses it
   first); documented in `EntryCategoryPolicy` javadoc, no kernel-side guard added
   (D5 assigns the past refusal to the validator).
