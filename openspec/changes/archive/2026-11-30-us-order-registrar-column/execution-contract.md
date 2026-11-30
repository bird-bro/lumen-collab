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

- **Change name**: us-order-registrar-column
- **Problem to solve**:
The registration wide-list rework (us-registration-wide-list 2026-11-30 ruling, the user's
visual review) aligns the column layout with the EIS ultrasound list, which carries the
登记医生 column. lumen's page rows already carry `createBy` (the registrar's uid) but never
the NAME — the 检查医生 column needs the display name joined at read time. The EIS mapping:
检查医生 ← EIS 登记医生 (`checkinDoc`); 检查时间 already exists (the anchor column); 报告医生/
报告时间 (EIS 诊断医生/诊断时间) have NO v1 data source (the report workflow proposal is
pending) and ride as frontend placeholder columns rendering "—" — NOT this change.

<!-- AI: the page rows gain registrarName via ONE batched create_by-uid -> display-name
lookup through a NEW internal user directory channel (add-only Feign + system endpoint). -->
- **In scope**: lumen-feign trio (SystemUserApi/Fallback/UserInternalSummary, add-only);
  lumen-system InternalUserController + internal-key path entry + the read query;
  lumen-us VO field + applyRegistrarNames (one call per page, degraded nulls).

- **Out of scope**: no 报告医生/报告时间 (no v1 report domain); no registrar filter; no
  caching; no kernel/schema change; no frontend work (us-registration-wide-web consumes).

## Approved Behavior

<!-- AI: review and confirm these verification scenarios -->
- `specs/us-station/spec.md`
5:### Requirement: Registration Surface
41:#### Scenario: Create a booked order
59:#### Scenario: Invalid pre-registration is refused verbatim
68:#### Scenario: Create refuses a missing or invalid room
79:#### Scenario: Below-capacity pre-registration occupies the slot
86:#### Scenario: The create result carries the derived state
97:#### Scenario: Illegal transition is refused verbatim
103:#### Scenario: Cancel carries a reason
114:#### Scenario: Modality reaches the issuer port
120:#### Scenario: The page rows carry the registrar's display name


## Design Constraints

- **Architecture/Decisions**:
- **D1 — Feign shape**: `SystemUserApi` under `feign/system` (add-only): `R<List<UserInternalSummary>> listInternalByIds(@RequestParam("ids") List<Integer> ids)`; `UserInternalSummary {id, name}`; the fallback mirrors `SystemRoomApiFallback` (empty list + warn). `@FeignClient(name = "lumen-system", path = "/api/v1/system/internal/users", contextId = "systemUserApi")` — the room client's config family.
- **D2 — system endpoint**: `InternalUserController` at `/api/v1/system/internal/users/list?ids=` behind the SAME `X-Internal-Key` interceptor family (the room controller's javadoc contract); a read-only query over the user directory (`SELECT id, name FROM user WHERE id IN (...) AND deleted = 0` via the existing user mapper/service — no new table). ids param = comma-separated (Feign List → query expansion, the room list's shape).
- **D3 — the join**: `applyRegistrarNames(IPage<RegistrationOrderView>)` after `applyRoomNames` — collect distinct non-null `createBy` uids, ONE `listInternalByIds` call when non-empty, map id→name onto the views; a null/empty answer (fallback/degraded) leaves names null. Runs INSIDE the existing page read; the meter (statusCounts) untouched — it returns counts, not rows.
- **D4 — add-only Feign discipline**: no edits to existing feign files beyond the new trio (Api + Fallback + DTO); the `feign/system` package grows, nothing else moves. The US module's seam tests already `@MockBean` the room client family — the new client joins the same mock family (the feign-consumer-test-seam precedent).
- **Technical constraints**:
- JDK 11 reactor build from lumen-sev/; add-only feign discipline (no edits to existing feign
  files); the X-Internal-Key interceptor family (manage-domain configurer, never the copied
  framework WebMvcConfig); unified envelope via GlobalResponseAdvice; Integer ids as JSON
  numbers; Hutool-first.

## Task Batches

<!-- AI: review task batching; adjust goals/inputs/outputs per batch -->
5:- [ ] 1.1 Red: a lumen-system test hits `GET /api/v1/system/internal/users/list?ids=` through the internal-key seam and asserts the {id, name} summaries (missing/deleted ids omitted); the Feign fallback contract test (the SystemRoomApiFallbackContractTest family) pins the empty-list degradation
6:- [ ] 1.2 Green: `UserInternalSummary` DTO + `SystemUserApi` + `SystemUserApiFallback` (feign/system, add-only); `InternalUserController` + the read query in the manage domain (the room-controller pattern: X-Internal-Key family, unified envelope); the internal-key configurer gains the users path (additive entry)
7:- [ ] 1.3 The api-spec delta section (internal user reads) rides the change's spec.md per the api spec organization
11:- [ ] 2.1 Red: the US page test family — rows carry `registrarName` (ONE batched call per page asserted on the mocked seam); an unresolvable uid yields null (never a failed page); the meter call unaffected
12:- [ ] 2.2 Green: `RegistrationOrderView` + `registrarName`; `applyRegistrarNames` after `applyRoomNames` (design D3); the mock seam family gains SystemUserApi
16:- [ ] 3.1 `openspec verify` L1/L2/L3 — the lumen-us + lumen-system suites green (JDK 11 reactor); verify.md overall PASS

## Test Obligations

<!-- AI: identify behaviors requiring failing-test-first from scenarios above -->
- **Behaviors requiring failing-test-first**: the internal endpoint summary read (missing/
  deleted ids omitted) + the fallback empty-list degradation + the US page join (one batched
  call; null on unresolvable uid; meter untouched).
- **Required edge cases**: empty ids list; a page whose createBy set is empty (legacy rows);
  duplicate createBy uids collapse in the lookup; fallback (system down) = null names, page OK.
- **Regression-sensitive areas**: applyRoomNames behavior + the existing page/meter tests
  untouched; the room internal endpoint family unaffected.

## Execution Mode

- **Mode**: `Batch Inline`
- **Selection rationale**: 6 tasks, three modules but one small additive slice with the room
  precedent to mirror; batch inline in-context.

## Verification Dimensions

| Dimension | Status | Findings |
|:--|:--|:--|
| Completeness | Pending | - |
| Correctness | Pending | - |
| Coherence | Pending | - |

**Overall**: Pending

## Review Gates

- **Mandatory review points**: add-only feign discipline; the internal endpoint gated by
  the SAME X-Internal-Key family; the join = ONE call per page (never N+1).
- **Blocking categories**: any edit to existing feign/framework files; JWT-perm drift on the
  internal path; per-row lookups.

## Escalation Rules

- **When to rewind to proposing**: new scope appears; key design assumption wrong; interfaces change materially
- **When NOT to continue**: contract intent lock no longer matches proposal scope
