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

- **Change name**: us-order-query-extend-2
- **Problem to solve**:
The 2026-11-30 desk review of the US registration wide list settled (user rulings, this session):
all conditions must sit on ONE always-visible row in a fixed order, six EIS conditions are
missing entirely (登记时间 / 报告医生 / 报告时间 / 申请时间 / 申请医生 / 申请科室), and
检查室 / 来源 must support multi-select. The backend query (`RegistrationOrderPageQuery`)
carries none of the six, binds `roomId`/`patientSource` as single values, and the report pair
has no data source at all until the report-workflow proposal lands.

<!-- AI: summarized -->
- **In scope**: backend query widen (`RegistrationOrderPageQuery` + the ONE shared predicate builder: 检查室/来源 comma-IN, 登记时间/报告医生/报告时间/申请时间/申请医生/申请科室 per D2–D6) + frontend 14-field always-visible band in the fixed order with multi-select 检查室/来源; meter parity throughout.
- **Out of scope**: report workflow (report pair = truthful-empty placeholder), HIS integration / ext-column typing, schema migration, new endpoints, reworking the wide TABLE columns.

## Approved Behavior

<!-- AI: review and confirm these verification scenarios -->
- `specs/us-station/spec.md`
33:#### Scenario: Status multi-select composes with the wide conditions
38:#### Scenario: Snapshot conditions hit the jsonb document
45:#### Scenario: Exam-item name matches fuzzily across the jsonb array
51:#### Scenario: 检查室 condition filters by the order's room
64:#### Scenario: Apply-time range bounds the registration moment
78:#### Scenario: A pre-registered order appears on its booked day
90:#### Scenario: 登记时间 range bounds the creation moment
97:#### Scenario: 报告医生/报告时间 are truthful empty placeholders
111:#### Scenario: 申请时间 range casts the free-text origin at date level
123:#### Scenario: 申请医生/申请科室 match fuzzily over the HIS origin
- `specs/web-us-station/spec.md`
87:#### Scenario: List renders with state and identity
107:#### Scenario: The card anatomy carries the v2 layout
125:#### Scenario: The card keeps one icon and one bold discipline
134:#### Scenario: The wide table carries the 9-column rework
157:#### Scenario: The wide query zone layers 常驻 and 更多条件
181:#### Scenario: Column settings drag-sort, hide, and reset
197:#### Scenario: Status chips carry the meter and multi-select
209:#### Scenario: The rail quick-search narrows the list and the meter
220:#### Scenario: Wide conditions compose through the query row
231:#### Scenario: 我的查询 persists and auto-applies the default
243:#### Scenario: The wide state keeps the icon discipline
255:#### Scenario: The wide table scrolls horizontally with the ops column pinned
267:#### Scenario: The wide columns follow the EIS layout with the registrar pair
281:#### Scenario: Editing from the wide state never flips the mode


## Design Constraints

- **Architecture/Decisions**:
- **D1 Multi-select binding = the `status` precedent.** `roomId` → `List<Integer>`,
  `patientSource` → `List<String>`, same param names; Spring's list binder accepts both a
  single scalar (→ one-element set) and comma-joined values, so the wire widens without
  breaking any existing caller. Empty/absent = no filter (both in list and meter).
- **D2 `hisApply*` param family.** `applyTimeStart/End` belong to the 检查时间 anchor
  (拍板 05-A, renaming was ruled out then); the HIS application-origin filters take
  `hisApplyTimeStart`/`hisApplyTimeEnd`, `hisApplyDoctor`, `hisApplyDept` — explicit about
  the ext block's HIS-origin semantics (V5: free text, no id anchoring in v1).
- **D3 申请时间 = regex-guarded date-level cast.** Predicate shape:
  `apply_time ~ '^\d{4}-\d{2}-\d{2}' AND SUBSTRING(apply_time FROM 1 FOR 10)::date BETWEEN
  :start::date AND :end::date`. Date granularity matches the frontend's date-only picker
  (full-day bounds); malformed/blank rows silently exclude and the cast never errors.
- **Technical constraints**:
<!-- AI: filled -->
- No schema migration (all predicates hit existing columns; V5 ext columns exist).
- Backend: JDK 11, build from `lumen-sev/` aggregator (reactor rule); TDD red→green per task.
- Frontend: no mock layer — page data rides the real page endpoint; tests stub `@/api/us-orders` at the seam.
- No placeholder hints on query inputs; 18px (`token.fontSize`) label/chip scale stays (landed 2026-11-30).

## Task Batches

<!-- AI: review task batching; adjust goals/inputs/outputs per batch -->
5:- [ ] 1.1 TDD red: extend the query-compose test family — `roomId` IN-set (multi ids, null-room exclusion, empty = all), `patientSource` IN-set over the snapshot, `createTimeStart`/`createTimeEnd` on `create_time`, the report-pair truthful-empty (any report filter ⇒ zero rows), the 申请时间 date-cast (well-formed in-range match; malformed/blank exclusion), `hisApplyDoctor`/`hisApplyDept` contains; meter parity carries the new keys.
6:- [ ] 1.2 Green: widen `RegistrationOrderPageQuery` (`roomId` → `List<Integer>`, `patientSource` → `List<String>`, the six new params with `@DateTimeFormat` on the four range ends) and extend the shared predicate builder per design D1–D6 (the report-pair predicate = honest `FALSE`; the cast regex-guards before `::date`).
7:- [ ] 1.3 API delta alignment: `openspec/specs/api/spec.md` query-param section reflects the widened/new params per the delta (the L2 anchor stays the us-station scenarios); `lumen-web/src/api/us-orders.ts` `UsOrderPageQuery` + the comma-join serialization helper (D8).
11:- [ ] 2.1 TDD red: the band renders all 14 fields in the fixed order (document-order assertion, the query band scoped); 检查室/来源 ride `mode="multiple"` comboboxes committing array values into the page query; 登记时间/报告时间/申请时间 RangePickers complete full-day bounds into their params; 报告医生/申请医生/申请科室 text inputs ride contains params; 重置 clears arrays (`[]`) + all new keys; no placeholder hints.
12:- [ ] 2.2 Green: rework the query band fields/order per design D7 — remove `extrasOpen`/更多条件 remnants, relabel 患者类型 → 来源, wire the new params into both the page query and the meter composition (D9), keep the 18px chrome scale landed earlier this session.
13:- [ ] 2.3 Saved-search round-trip: apply a saved search carrying arrays + new keys (apply/保存/默认 flows stay untouched apart from the widened shape).
17:- [ ] 3.1 Backend: `./mvnw -pl lumen-us -am test` green (the compose family + the meter parity; JDK 11 export per the build contract).
18:- [ ] 3.2 Frontend: `tsc --noEmit` + `vitest run src/test/us-registration-page.test.tsx` green.
19:- [ ] 3.3 L2: verify each delta scenario WHEN/THEN against the landed code (the 检查室 multi, the source IN, the six new conditions, the truthful-empty report pair, the fixed field order).

## Test Obligations

<!-- AI: identified -->
- **Behaviors requiring failing-test-first**: the multi-IN predicates (roomId/patientSource), 登记时间 range, the report-pair truthful-empty, the 申请时间 regex-guarded date cast, the hisApplyDoctor/Dept contains, the meter parity over the new keys (1.1); the 14-field fixed-order band, the multi-select commits, the full-day bounds, 重置 inventory, no-placeholder scan (2.1).
- **Required edge cases**: malformed/blank `apply_time` rows (cast exclusion, never an SQL error); empty IN-set = no filter; null-room and null-source rows excluded under a non-empty IN-set; single-scalar binding (one-element set, wire compat); a report filter over ANY row set ⇒ empty.
- **Regression-sensitive areas**: the meter/list ONE-builder parity (the chips must narrow with every new key); saved-search apply round-trip with arrays; the 检查时间 anchor semantics untouched (applyTimeStart/End names stay).

## Execution Mode

- **Mode**: `SDD`
- **Selection rationale**: 9 tasks across two stacks with a hard backend→frontend dependency (the frontend wires real params only after the backend contract lands) — cross-module, beyond Batch Inline.

## Verification Dimensions

| Dimension | Status | Findings |
|:--|:--|:--|
| Completeness | Pending | - |
| Correctness | Pending | - |
| Coherence | Pending | - |

**Overall**: Pending

## Review Gates

- **Mandatory review points**: backend suite green BEFORE frontend wiring starts (backend-first ruling); L2 scenario walk (3.3) before verify verdict.
- **Blocking categories**: any report-pair no-op-returns-all-rows implementation (violates D4 truthfulness); mock data on the band; dropping the meter parity.

## Escalation Rules

- **When to rewind to proposing**: new scope appears; key design assumption wrong; interfaces change materially
- **When NOT to continue**: contract intent lock no longer matches proposal scope
