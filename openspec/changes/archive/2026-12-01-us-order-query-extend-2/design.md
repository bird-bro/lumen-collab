# Design — us-order-query-extend-2

## Context

`RegistrationOrderPageQuery` (lumen-us) rides `GET /api/v1/us/orders` and
`/status-counts` through ONE shared predicate builder; `status` already binds as a
comma-separated `List` (the Spring list binder). The ext columns (`apply_dept`,
`apply_doctor`, `apply_time` varchar(19) free text) landed with V5 (`us-apply-info`).
`applyTimeStart`/`applyTimeEnd` are TAKEN by the 检查时间 anchor. The frontend query band
landed the 2026-11-30 chrome rulings (18px scale, no placeholder hints, single wrapping
row) earlier this session; this change wires the remaining contract.

## Goals / Non-Goals

**Goals:**
- Six new query conditions + two multi-select widenings, all composing through the ONE
  shared predicate builder (list = meter).
- Frontend band carries all 14 fields in the user-fixed order with multi-select
  检查室/来源.

**Non-Goals:**
- No report workflow (the report pair stays a truthful-empty contract placeholder).
- No HIS integration, no ext-column typing/normalization (the varchar free text stays).
- No schema migration.

## Decisions

- **D1 Multi-select binding = the `status` precedent.** `roomId` → `List<Integer>`,
  `patientSource` → `List<String>`, same param names; Spring's list binder accepts both a
  single scalar (→ one-element set) and comma-joined values, so the wire widens without
  breaking any existing caller. Empty/absent = no filter (both in list and meter).
- **D2 `hisApply*` param family.** `applyTimeStart/End` belong to the 检查时间 anchor
  (拍板 05-A, renaming was ruled out then); the HIS application-origin filters take
  `hisApplyTimeStart`/`hisApplyTimeEnd`, `hisApplyDoctor`, `hisApplyDept` — explicit about
  the ext block's HIS-origin semantics (V5: free text, no id anchoring in v1).
- **D3 申请时间 = regex-guarded date-level cast (round-trip hardening, batch-1 review).**
  A bare shape regex admits calendar-invalid dates (`2026-13-01`, `2026-02-31`) whose
  `::date` cast THROWS — violating the "cast never errors" clause. The predicate therefore
  uses the zero-throw shape: loose digit-shape regex, then `to_date` (lenient — overflow
  ROLLS instead of throwing), then a `to_char` round-trip equality that rejects every
  rolled date, then the `BETWEEN` bound on `to_date(...)`:
  `apply_time ~ '^\d{4}-\d{2}-\d{2}' AND to_char(to_date(SUBSTRING(apply_time FROM 1 FOR
  10), 'YYYY-MM-DD'), 'YYYY-MM-DD') = SUBSTRING(apply_time FROM 1 FOR 10) AND to_date(
  SUBSTRING(apply_time FROM 1 FOR 10), 'YYYY-MM-DD') BETWEEN :start::date AND :end::date`.
  Calendar-invalid strings never match (round-trip mismatch), well-formed ones filter
  exactly; no throw path remains. Date granularity matches the frontend's date-only picker
  (full-day bounds); malformed/blank rows silently exclude. Lexicographic text compare was
  rejected (collation-dependent, spec-unfriendly); a `safe_date` SQL function was rejected
  (needs a migration for what one conjunct does).
- **D4 报告 pair = truthful-empty placeholder.** When `reportDoc` or a report-time range
  is present, the predicate is `FALSE` (no order carries a report yet — matching nothing
  is the honest answer; a no-op returning all rows would lie). Param names
  (`reportDoc`, `reportTimeStart`/`reportTimeEnd`) are FIXED by this change; the
  report-workflow proposal swaps the predicate onto the real columns, contract unchanged.
- **D5 登记时间 = `createTimeStart`/`createTimeEnd`** bounding `create_time` (the audit
  registration moment — `create_by`/`create_time` serve both 现场单 and 预登记单 per
  us-prereg-as-registered). Same `yyyy-MM-dd HH:mm:ss` binding as the anchor pair.
- **D6 申请医生/申请科室 = contains (LIKE)** over the varchar columns — the
  patient-name/exam-item fuzzy precedent, HIS free-text tolerant (user ruling 2026-11-30).
- **D7 Frontend field order and shapes.** Fixed order per the user ruling: 检查时间(280px
  RangePicker) · 检查室(multi Select 180) · 检查号(180 mono) · 影像号(180 mono) ·
  就诊卡号(180 mono) · 患者姓名(180) · 来源(multi Select 180) · 检查项目(180) ·
  登记时间(280 RangePicker) · 报告医生(180) · 报告时间(280 RangePicker) · 申请时间(280
  RangePicker) · 申请医生(180) · 申请科室(180); 查询/重置 trail the last field; 我的查询
  keeps `marginLeft: auto`. `更多条件`/`extrasOpen` retire fully. 重置 clears the arrays to
  `[]` and the new text/range keys. No placeholder hints anywhere (2026-11-30 ruling).
- **D8 Client serialization.** `us-orders.ts` query builder joins arrays comma-style for
  the wire exactly like `status` (single shared helper); `UsOrderPageQuery` types
  `roomId?: number[] | null`, `patientSource?: string[] | null` plus the eight new keys.
  Saved-search JSON objects carry arrays transparently (no persistence change).
- **D9 Meter parity.** The status-count meter shares the builder, so every new key
  narrows the chips automatically; the parity test extends to the new keys (one assertion
  family, not per-key suites).

## Risks / Trade-offs

- **Free-text cast fragility (D3):** a future writer of `apply_time` with a non-date
  prefix drops out of 申请时间 filters silently — accepted by the user ruling (the column
  has no parse policy; V5's informational-only stance).
- **Truthful-empty filters may read as "broken" (D4):** a desk operator filtering by
  报告医生 sees zero rows until reports exist — documented in the delta; the frontend
  fields stay live so the contract (and the muscle memory) is real from day one.
- **Multi-select payload shape (D1):** long IN-sets on `patient_source` jsonb comparisons
  stay unindexed — v1 volumes make this a non-issue; the GIN/jsonb discussion belongs to a
  future partitioning proposal if it ever matters.
