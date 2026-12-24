# Proposal: us-order-query-extend-2

## Why

The 2026-11-30 desk review of the US registration wide list settled (user rulings, this session):
all conditions must sit on ONE always-visible row in a fixed order, six EIS conditions are
missing entirely (登记时间 / 报告医生 / 报告时间 / 申请时间 / 申请医生 / 申请科室), and
检查室 / 来源 must support multi-select. The backend query (`RegistrationOrderPageQuery`)
carries none of the six, binds `roomId`/`patientSource` as single values, and the report pair
has no data source at all until the report-workflow proposal lands.

## What Changes

- Backend query contract (`lumen-us` `RegistrationOrderPageQuery` + the shared predicate
  builder behind `GET /api/v1/us/orders` and `/status-counts`):
  - 检查室 `roomId`: `Integer` → `List<Integer>` (comma-IN binding, the `status` precedent;
    same param name — wire widening, not breaking)
  - 来源 `patientSource`: `String` → `List<String>` (comma-IN over the snapshot key; same
    param name)
  - NEW 登记时间 range `createTimeStart`/`createTimeEnd` bounding `exam_order.create_time`
  - NEW 报告医生 `reportDoc` (contains) + 报告时间 range `reportTimeStart`/`reportTimeEnd` —
    CONTRACT placeholders: the params bind but NO order carries a report yet, so either
    filter truthfully matches ZERO rows; the real predicate swaps in with the report-workflow
    proposal (user ruling 2026-11-30: 占位定契约 — never a silent no-op)
  - NEW 申请时间 range `hisApplyTimeStart`/`hisApplyTimeEnd` — date-level cast of the ext
    `apply_time` varchar free text (first 10 chars regex-guarded then `::date`, full-day
    bounds; malformed/blank rows silently excluded — user ruling 2026-11-30). The param
    family is `hisApply*` because `applyTime*` is TAKEN by the 检查时间 anchor (us-order-query-extend
    拍板 05-A)
  - NEW 申请医生 `hisApplyDoctor` (contains) + 申请科室 `hisApplyDept` (contains) over the
    ext varchar columns (user ruling 2026-11-30: 包含匹配 — HIS free text)
  - every new condition composes with `status`/`keyword` and narrows the status-count meter
    (ONE shared predicate builder, unchanged shape)
- Frontend (`lumen-web` `us/registration`): the wide query band becomes ONE always-visible
  flex-wrap row in the user-fixed order 检查时间 · 检查室 · 检查号 · 影像号 · 就诊卡号 ·
  患者姓名 · 来源 · 检查项目 · 登记时间 · 报告医生 · 报告时间 · 申请时间 · 申请医生 ·
  申请科室; 检查室/来源 render `mode="multiple"` selects; the 更多条件 toggle retires; the
  new fields wire the new params and the meter composes them (the single-value
  `roomId`/`patientSource` UI reads widen to arrays).

No schema migration (all predicates hit existing columns; the report pair touches no column
yet). No new endpoint.

## Capabilities

### New Capabilities

(none)

### Modified Capabilities

- `us-station`: the Workbench Query Surface requirement widens — 检查室/来源 multi-select
  (IN semantics), the six new conditions with their binding/matching semantics, the
  truthfully-empty report-pair placeholder contract.
- `web-us-station`: the wide query zone scenario supersedes — the 更多条件 two-layer split
  retires for the always-visible single wrapping row in the fixed field order, multi-select
  检查室/来源, the six new fields, and the 2026-11-30 chrome rulings (18px label/chip scale).

## Impact

- `lumen-sev/lumen-us`: `RegistrationOrderPageQuery`, the order page/meter mapper-service
  predicate builder, the query-compose test family.
- `lumen-web/src/api/us-orders.ts`: `UsOrderPageQuery` type + query serialization (array →
  comma-joined, the `status` helper precedent).
- `lumen-web/src/pages/us/registration/index.tsx`: query band fields/order/multi-select,
  重置 inventory, saved-search apply (arrays), the page/meter query composition; the page
  test suite.
- Saved-search persistence stays compatible (the JSON query object simply carries arrays and
  new keys).
