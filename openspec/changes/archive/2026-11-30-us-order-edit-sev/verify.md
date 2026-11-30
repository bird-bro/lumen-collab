<!--
  Written by the verify step. This is the archive credential. Archive parses `overall`.
  Do not hand-edit; re-run verify to refresh. Keep it compact: no raw logs or source excerpts.
-->
---
verify:
  change: us-order-edit-sev
  date: 2026-11-27
  overall: PASS
  stacks:
    backend:
      L1: PASS
      L2: "10/10"
      L3: PASS
---

# Verification: us-order-edit-sev

Overall: **PASS**

## Stack Summary

| Stack | L1 Build | L2 Spec | L3 Tests | Log |
|:--|:--|:--|:--|:--|
| backend (lumen-core + lumen-us) | PASS | 10/10 | PASS | logs/build-backend.log · logs/test-backend.log |

- L1 `./mvnw compile -q` (JDK 11 pinned) exit=0
- L3 `./mvnw test -q` (full reactor) exit=0 — surefire aggregate **567 tests / 0 failures / 0 errors**, report timestamps 2026-11-27 16:39 fresh
- Two SDD batch reviews (Approved, 0 Critical / 0 Important) preceded this audit: commits `7293560` (kernel, 4 files) + `a17f0f1` (host, 7 files)

## Scenario Alignment

Kernel delta — Order Amendment:

| Scenario | Status | Evidence |
|:--|:--|:--|
| A REGISTERED order amends in one transaction (facts + re-derive) | IMPLEMENTED | ExamOrderAmendmentServiceImpl.java:68,80,88,93,97 (patch SET + wrapper `.set` bookingTime + EntryCategoryPolicy re-derive); tests ExamOrderAmendmentServiceTests.java:196,237 |
| Non-REGISTERED orders refuse the amendment | IMPLEMENTED | ExamOrderAmendmentServiceImpl.java:72-76 (仅已登记状态可修改 / 检查项目不能为空); tests :266 (five statuses, nothing persisted), :290, :327 |
| Re-booking re-validates the target slot excluding itself | IMPLEMENTED | composed host-side per design D2: RegistrationOrderServiceImpl.java:580-581 (NULL short-circuit — no count/validator call), :626 (`.ne(ExamOrder::getId, orderId)`), :628 (validator signature untouched); tests UsRegistrationAmendApiTests.java:358 (full slot refuses / same-window re-save passes), :407 (clearing runs NO validation, proven with an unconfigured modality token) |
| Item replacement keeps the accession and the modality tokens | IMPLEMENTED | ExamOrderAmendmentServiceImpl.java:80 (tokens verbatim; patch-scoped SET keeps accession out); tests :196 (accession invariance), :290 (empty refuses) |

us-station delta — Registration Order Amendment:

| Scenario | Status | Evidence |
|:--|:--|:--|
| The desk amends a REGISTERED order (view refreshed, ext 1:1) | IMPLEMENTED | RegistrationController.java:132-133 (`PUT /orders/{id}` + `us:order:update`); RegistrationOrderServiceImpl.java:564,579-588,593-596 (tx + view after close); tests UsRegistrationAmendApiTests.java:95 (view + ext 1:1), :219 (non-REGISTERED refusal verbatim) |
| Slot refusals surface verbatim near their cause | IMPLEMENTED | RegistrationOrderServiceImpl.java:626-628 (A0400 passthrough); tests :301, :358 |
| Clearing the booking converts the order in place (清约/补约) | IMPLEMENTED | RegistrationOrderServiceImpl.java:580-581 + kernel re-derivation; tests :407 (清约 → WALK_IN, slot freed), :444 (补约 → PRE_REGISTERED) |
| Room validated like creation; ext rides the transaction | IMPLEMENTED | RegistrationOrderServiceImpl.java:571 (shared `requireValidRoom`, fail-CLOSED, def :784; create calls it at :169); ext guard :641-644 (null block = no-op) + :586 (1:1 in-tx); tests :253 (room refusals + dead-read fail-closed), :185 (ext insert branch) |
| Patient identity is not writable | IMPLEMENTED | RegistrationAmendRequest.java:34-47 (no identity fields exist to bind); test :473 (identity keys inert, patient_uid/snapshot/accession compared untouched) |
| Perms gate the amendment | IMPLEMENTED | RegistrationController.java:132 (`@PreAuthorize` before body); test :506 (tokenless + permless refused) |

## Issues

- Minor (non-blocking): the null-ext-block no-op (`upsertExt` guard, RegistrationOrderServiceImpl.java:641-644) has code + DTO-javadoc evidence but no dedicated test pin — the delta's AND clause is covered by the full-block tests; a one-line pin may ride a future touch of the file.
- Minor (non-blocking): `runAmendSlotDance` duplicates the create dance's five steps (never-modify forces it) — consolidation deferred to a future change that legitimately touches the create path.

## Next

- PASS -> archive us-order-edit-sev (batch with us-order-edit-web per the coordination doc's deferral rule — the pair archives together once the web half verifies).
