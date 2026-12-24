# Tasks

> Stacks AFTER us-order-exam-room-sev (archived 2026-11-26 — its V57, room
> validation path, and station rooms directory are the groundwork this change
> reuses). NO migration in this change. Design note: the capacity self-exclusion is
> CALLER-SIDE (the host's occupancy count adds `.ne(id)` — design D2); the kernel
> validator signature is untouched.

## 1. Kernel amendment service (TDD)

- [x] 1.1 Amendment tests FIRST (lumen-core): a REGISTERED order amends — items
      full-replaced with modality tokens, bookingTime/roomId/emgFlag stamped,
      `registration_type` re-derives (NULL→WALK_IN, future→PRE_REGISTERED),
      `accession_no`/`patient_uid`/snapshot untouched, audit stamps updated — red
      against the missing `ExamOrderAmendmentService`
- [x] 1.2 Status-gate tests FIRST: non-REGISTERED statuses (检查中/诊断中/已完成/
      已打印/已取消) refuse 仅已登记状态可修改 with nothing persisted; empty items
      refuse 检查项目不能为空 — red
- [x] 1.3 Implement `ExamOrderAmendmentService` + impl (one transaction; the
      create-branch derivation invoked, not copied) — green

## 2. US amendment surface (TDD)

- [x] 2.1 Endpoint tests FIRST: `PUT /api/v1/us/orders/{id}` gated `us:order:update`
      (keyless perm refused); a valid body amends and the response carries the
      refreshed view row; the ext row updates 1:1 in the same transaction — red
- [x] 2.2 Refusal + slot tests FIRST: roomless/foreign room → 检查室不能为空 /
      检查室不存在或未启用 (fail-CLOSED when the validation read dies); slot refusals
      surface verbatim with the occupancy count EXCLUDING the amended order itself
      (same-window re-save passes at full self-count; a genuinely full slot refuses
      该时段已满); NULL bookingTime runs no count/validator call; 清约转现场 (NULL →
      WALK_IN) and 补约转预约 (future → PRE_REGISTERED) both re-derive; identity-bearing
      payload keys change nothing — red
- [x] 2.3 Implement `RegistrationAmendRequest` DTO (items + roomId + bookingTime +
      emgFlag + ext — no identity fields) + the `amendOrder` service method
      (interface + impl: the host-side slot dance mirrors create — count `.ne(id)` +
      `validatePreregistration` — then the kernel amendment; shared private
      room-validation step) + the controller PUT mapping — green

## 3. Change-scoped regression

- [x] 3.1 Run the backend suite once green — verify: `./mvnw test -q` exit 0
      (JAVA_HOME pinned to JDK 11; reactor build from `lumen-sev/`)
