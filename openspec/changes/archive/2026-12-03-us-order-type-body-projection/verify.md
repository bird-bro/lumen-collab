---
verify:
  change: us-order-type-body-projection
  date: 2026-12-03
  overall: PASS
  stacks:
    backend:
      L1: PASS
      L2: "5/5"
      L3: PASS
---

# Verification — us-order-type-body-projection

## Stacks

| Stack | Layer | Status | Detail |
|:--|:--|:--|:--|
| backend | L1 build | PASS | `./mvnw compile -q`; exit=0; `logs/build-backend.log` |
| backend | L2 spec | 5/5 | all IMPLEMENTED (table below) |
| backend | L3 tests | PASS | `./mvnw test` full reactor; exit=0 — lumen-system 338/0, lumen-us 151/0, lumen-core 65/0, framework/common 74+4/0; `logs/test-backend.log` |

(lumen-web not affected by this change — belongs to `us-worklist-ops-columns-web`.)

## Scenario alignment

### us-station — Order Page Catalog Projection

| Scenario | Status | Evidence |
|:--|:--|:--|
| The page rows carry the exam type and body part | IMPLEMENTED | `lumen-us/.../us/service/impl/RegistrationOrderServiceImpl.java:543-578` (`applyExamCatalogJoin` — LinkedHashSet DISTINCT, 「、」 join, input-order-stable; null bodyName skipped); view fields `RegistrationOrderView.java`; pinned by `UsRegistrationCatalogJoinTests` scenarios ①② |
| An unresolvable item degrades to a null projection | IMPLEMENTED | same join: absent map entry / null envelope / empty answer → fields stay null, page returns 200; fallback honest-empty (`SettingExamItemApiFallback`); pinned by test ② (partial answer + honest-empty re-stub) |
| The catalog lookup is one batched call per page | IMPLEMENTED | `RegistrationOrderServiceImpl.java:543-557` — DISTINCT collect + `CollUtil.isEmpty` early-return BEFORE the call; pinned by test ③ (`times(1)` + ArgumentCaptor, duplicates collapsed {501,502,503}) and test ④ (`never()` on empty page) |

### api — Internal Exam-Item Catalog Read

| Scenario | Status | Evidence |
|:--|:--|:--|
| The internal list answers live items with resolved body names | IMPLEMENTED | `lumen-system/.../setting/controller/InternalExamItemController.java:33-43` (`/api/v1/setting/internal/exam-items/list`) + `ExamItemServiceImpl.java:174-195` (`selectBatchIds` — @TableLogic drops deleted; ONE batched body select over distinct bodyIds; dangling body → null `bodyName`); keyless refusal + live/missing/deleted mix pinned by `AuthExamItemInternalApiTests` (3 tests, shared PG, minted JWT + keyless 401) |
| The internal family stays machine-facing | IMPLEMENTED | `InternalExamItemApiWebConfig.java:36` — interceptor scoped to EXACTLY the one path; `security.permit-all` entry rides the internal-users family precedent shape (`application.yml:90` vs the landed `:84`); console exam-item family untouched (existing `AuthExamItemApiTests` 8/8 green in the suite run) |

## Issues

- None blocking. Cosmetic note (from the Batch A review, accepted): `ExamItemServiceImpl.listInternalByIds` containsKey+get double lookup (`ExamItemServiceImpl.java:184-186`) — one `get` + null-check would be a line shorter; behavior identical.
- Independent dual review trail: Batch A review Approved (provider), Batch C review Approved (consumer + rider 8fd7b9c — the latent `SystemUserApi` boot-breaker fix, covered by its own guard test).
