# Design — us-order-type-body-projection

> Coordination parent: `openspec/coordination/us-worklist-ops-columns.md`. Every shape
> here mirrors a LANDED precedent (us-order-registrar-column) — this design is that
> precedent re-targeted at the exam-item catalog, plus the setting-side provider.

## Context

- `RegistrationOrderServiceImpl.page()` already resolves `registrarName` read-time:
  ONE batched `systemUserApi.listInternalByIds(distinct uids)` (the
  `applyRegistrarNames` method), degrade-to-null on any failure, page never fails.
- The provider precedent `InternalUserController` (`/api/v1/system/internal/users/list`)
  sits OUTSIDE the JWT gates behind an `InternalKeyInterceptor` registered by a
  domain-own `WebMvcConfigurer` (one configurer per internal family — the room family's
  `InternalRoomApiWebConfig` and the user family's `InternalUserApiWebConfig` are
  separate, byte-identical-shaped classes).
- The Feign consumer precedent `SystemUserApi` rides the shared
  `lumen.feign.system.url` target key + the consumer's context-wide X-Internal-Key
  request interceptor; its fallback degrades to the HONEST EMPTY list.
- dict-1024 values ARE the raw modality tokens (verified: DR/CT/MR/DSA/US/ENDO) —
  `examType` needs NO dict join anywhere; `examBody` needs the
  `exam_item.body_id → exam_body.name` join, which belongs to the setting side.

## Decisions

- **D1 Provider (lumen-system, setting domain)**: new
  `org.birdbro.lumen.setting.controller.InternalExamItemController` at
  `GET /api/v1/setting/internal/exam-items/list?ids=…` answering
  `List<ExamItemInternalSummary>`. New `org.birdbro.lumen.setting.config.InternalExamItemApiWebConfig`
  scopes the interceptor to exactly this path. The interceptor REUSES the existing
  `org.birdbro.lumen.manage.config.InternalKeyInterceptor` (same-jar import — no copy,
  no edit; the manage family stays untouched). Console exam-item endpoints untouched.
- **D2 Provider read**: new setting service method `listInternalByIds(List<Integer> ids)`
  on the exam-item service family: batched item select (logic-delete auto-filtered by
  the MP `@TableLogic`), then ONE batched body select over the distinct bound
  `bodyId`s for the display names. A dangling body binding → null `bodyName`; missing/
  deleted item ids are simply ABSENT from the answer (the omission IS the degrade).
- **D3 DTOs (two same-shaped classes, the UserInternalSummary precedent)**: the
  provider's `org.birdbro.lumen.setting.dto.ExamItemInternalSummary` {id, modality,
  bodyName} and the consumer-side `org.birdbro.lumen.feign.system.ExamItemInternalSummary`
  (same three fields — provider and wire DTOs stay separate, never a shared jar class).
- **D4 Feign consumer**: new `org.birdbro.lumen.feign.system.SettingExamItemApi`
  (`name = "lumen-system-exam-items"`, `url = "${lumen.feign.system.url:}"` — the SAME
  provider-service target key as `SystemUserApi`, distinct client name) +
  `SettingExamItemApiFallback` (honest empty list — a display projection is
  optional-for-correctness). Registered additively wherever `SystemUserApi` registers
  (same scan surface — no config edit).
- **D5 Consumer join (lumen-us)**: new `applyExamCatalogJoin(IPage<RegistrationOrderView>)`
  called right after `applyRegistrarNames` in `page()`:
  1. collect the page's DISTINCT itemIds from the rows' `examItems` refs;
  2. empty set → return untouched (legacy/odd rows never trigger a call);
  3. ONE `settingExamItemApi.listInternalByIds(itemIds)` → `Map<Integer, summary>`;
  4. per row: `examType` = DISTINCT resolved modality tokens joined 「、」 (input
     order-stable); `examBody` = DISTINCT resolved non-null body names joined 「、」;
  5. empty/failed resolution → both fields stay null.
  The dependency rides an `@Autowired` field (the `LogController`/`systemUserApi`
  additive-DI precedent — the create-path constructor stays byte-identical).
- **D6 View**: `RegistrationOrderView` += `private String examType;` /
  `private String examBody;` (additive, nullable; nothing renamed).
- **D7 Verification seam**: the lumen-us suite stubs the Feign seam with `@MockBean`
  (the established suite precedent); the lumen-system side tests the controller/service
  directly (the internal-user family's test idiom) including the keyless-refused case.

## Risks / Notes

- Page size: the distinct itemId set scales with the page (20 rows × few items) — the
  batched call stays one request; no chunking needed.
- A future modality COLUMN filter must not grow from these aggregated strings (they are
  display projections — AD-3). Any filtering requirement lands as its own proposal.
- The setting internal family joins the `/api/v1/setting/**` URL prefix and stays OUT of
  the `setting:*` perms family (machine-facing, internal-key gated — AD-9/coordination).
