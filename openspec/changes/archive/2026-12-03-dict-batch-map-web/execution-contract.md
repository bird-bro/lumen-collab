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

- **Change name**: dict-batch-map-web
- **Problem to solve**:
The 14 dict-consuming pages fire one per-catalog wire call each on first mount (5 parallel
requests on `/us/registration`, 4 by-name requests on `system/users`, …) and each page carries
4-6 `useState`+effect dict blocks. The OPS reference resolves the whole vocabulary with ONE
batch call + a global store; lumen adopts the batch endpoint (`dict-batch-map-sev`, backend
lands first) WITHOUT a new store - the existing `@/utils/dict-items` session cache IS the
store (coordination `dict-batch-map.md`, user rulings 2026-12-03).

<!-- AI: summarize the above into 1-2 sentences -->
- **Problem in one line**: the frontend adopts the batch dict map (id-anchored registry +
  `dictItemsAll` session resolver + `useDictItems` hook, no new store) and migrates all 14
  dict-consuming pages - the 5 by-name consumers re-anchor to ids - so a session makes exactly
  ONE dict wire call and each page's dict wiring is one hook call.
- **In scope**: `api/dicts.ts` batch transport; `utils/dict-items.ts` registry + batch resolver
  re-routing `dictItemsById`; new `hooks/use-dict-items.ts`; 14 page migrations; by-name helper
  removal; suite stub updates; build+test verify; real-backend wire-count check.
- **Out of scope**: no new store machinery; no per-page id subsets; the by-name ENDPOINT
  contract (backend + api spec) stays; no status-label bridge/fallback redesign.

## Approved Behavior

<!-- AI: review and confirm these verification scenarios -->
- `specs/web-app-shell/spec.md`
5:### Requirement: Dict Vocabulary Batch Resolution
24:#### Scenario: One batch wire call per session
31:#### Scenario: Failed batch fetch degrades and retries
38:#### Scenario: Hook replaces the per-catalog page wiring
44:#### Scenario: Absent catalog id degrades to an empty vocabulary
- `specs/web-system-console/spec.md`
5:### Requirement: User Management
33:#### Scenario: Paged user list
38:#### Scenario: List columns render the profile payload
48:#### Scenario: Role chips come from the row
54:#### Scenario: Duplicate username feedback
59:#### Scenario: Create dialog carries the profile form
66:#### Scenario: Exam-type and audit-tier selects are dict-driven
74:#### Scenario: Signature upload reuses the common transport
82:#### Scenario: Edit opens prefilled with detail
88:#### Scenario: Edit failure keeps the dialog
93:#### Scenario: Delete confirms then removes
98:#### Scenario: Protected-account delete rejection surfaces
103:#### Scenario: Dict-driven gender and title with raw-code fallback
110:#### Scenario: Department select lists departments
116:#### Scenario: Password and enable actions
121:#### Scenario: Encrypted password fields on create and reset
128:#### Scenario: Button-permission gating
134:### Requirement: Role Management and Menu Assignment
152:#### Scenario: Role CRUD round-trip
156:#### Scenario: Menu assignment is full-replace
161:#### Scenario: Type label resolved from the dict
167:#### Scenario: Unknown code falls back to the raw number
171:#### Scenario: Dict fetch failure degrades without blocking
176:#### Scenario: Drawer offers dict categories
182:#### Scenario: One wire call per session
188:#### Scenario: Status switch reflects and toggles the enable flag
196:### Requirement: Modality Catalog Resolution by Id
205:#### Scenario: Pages load against the id anchor
211:#### Scenario: Catalog rename is invisible to the pages


## Design Constraints

- **Architecture/Decisions**:
- **`dictItemsById` stays the public per-catalog resolver, re-routed to the batch.**
  Internally it now awaits the session batch map (`dictItemsAll()`: one wire call with
  `APP_DICT_IDS`, cached as a single promise in the same ITEMS_CACHE discipline - evict on
  failure). Rationale: every existing resolver and spec reference (`web-us-station` pins
  `dictItemsById` by name) stays literally true; the 5 by-name consumers and the hook all
  funnel through one path; zero wire-count regression for any caller pattern.
- **The hook composes per-id resolvers.** `useDictItems(ids)` = `useState` +
  `Promise.all(ids.map(dictItemsById))` → one `Record<number, DictItem[]>` state, alive-guarded;
  failure = ONE `message.error` via `App.useApp()` + empty vocab state. Status-label effects
  on migrated pages DROP their own toast (their catch degrades silently to the bridge floor) -
  the hook's single toast keeps each page at one error message (the web-us-station
  one-error-message wording holds).
- **Technical constraints**: depends on `dict-batch-map-sev` deployed + user-verified
  (backend-first, no mock layer); TypeScript strict, function components + hooks only;
  wire keys are decimal strings (`Record<string, DictItem[]>`) converted to numbers once in
  the resolver; existing-page edits skip the UI-prototype step; pure style untouched.

## Task Batches

<!-- AI: review task batching; adjust goals/inputs/outputs per batch -->
5:- [ ] 1.1 RED: unit tests for `fetchDictItemsMap` (POST `/system/dicts/detail/map`, body
10:- [ ] 1.2 GREEN: `fetchDictItemsMap` in `src/api/dicts.ts`; registry constants
18:- [ ] 2.1 RED: `useDictItems(ids)` hook test - one hook call resolves N catalogs, alive-guard
20:- [ ] 2.2 GREEN: `src/hooks/use-dict-items.ts` composing `Promise.all(ids.map(dictItemsById))`
24:- [ ] 3.1 `system/users`: 性别 1004 / 职称 1005 / 检查类型←1024 / 审核权限 1022 → hook;
26:- [ ] 3.2 `system/roles`: 类型 ← 1020 → hook
27:- [ ] 3.3 `system/logs`: 审计日志类型 ← 1030 → hook
28:- [ ] 3.4 `system/device`: 设备类型 1024 / 设备状态 1025 / 归属类型 1026 → hook
29:- [ ] 3.5 `system/room`: 设备类型 1024 → hook
33:- [ ] 4.1 `us/registration`: four vocab setStates → hook; status-label effect keeps
35:- [ ] 4.2 `us/worklist`: vocab setStates → hook; `reportStatusLabels` effect same toast drop
36:- [ ] 4.3 `system/patients` + `system/number-rule`: dict effects → hook
37:- [ ] 4.4 `setting/exam-body` + `exam-method` + `exam-slot` + `exam-item` + `rep-template`:
42:- [ ] 5.1 Remove `fetchDictItemsByName` / `dictItemsByName` / `ROLE_TYPE_DICT_NAME` /
45:- [ ] 5.2 Update suites stubbing dict transports: URL-matching stubs `/dicts/detail/items-by-id`
51:- [ ] 6.1 `pnpm build` green; `pnpm test` green (log to file, report exit code + counts)
52:- [ ] 6.2 Against the REAL backend: `/us/registration` first mount fires exactly ONE

## Test Obligations

<!-- AI: identify behaviors requiring failing-test-first from scenarios above -->
- **Behaviors requiring failing-test-first**: ONE batch wire call per session across repeated +
  concurrent + cross-page consumers (the web-app-shell core scenario); failure eviction + retry
  semantics; the hook's one-toast-per-page error surface.
- **Required edge cases**: absent registry id → empty vocabulary (raw-code fallback intact);
  by-name pages re-anchored (users 1004/1005/1024/1022, roles 1020, logs 1030, device
  1024/1025/1026, room 1024) with labels/fallbacks unchanged; status meters degrade to bridge
  floors without a second toast.
- **Regression-sensitive areas**: page vocabularies render identically (options, label
  resolution, CSV/VALUE-token semantics on users/device/number-rule); `web-us-station`
  requirements referencing `dictItemsById` stay literally true; the invalidated-cache test
  discipline (suite isolation) keeps holding.

## Execution Mode

- **Mode**: `Batch Inline`
- **Selection rationale**: 15 tasks but one module (lumen-web), a single vertical slice
  (transport → resolver → hook → mechanical page migrations → cleanup → verify) with no
  cross-module deps; batches follow the task groups. The 14-page breadth is mechanical
  per-page edits, not architectural risk.

## Verification Dimensions

| Dimension | Status | Findings |
|:--|:--|:--|
| Completeness | Pending | - |
| Correctness | Pending | - |
| Coherence | Pending | - |

**Overall**: Pending

## Review Gates

- **Mandatory review points**: task 6.2 - the user confirms the real-backend wire count
  (ONE `/detail/map` per session) and unchanged page rendering; task 3.1's 检查类型←1024
  re-anchor touches the users profile form (existing-page edit - user confirms no visual drift).
- **Blocking categories**: any per-page vocabulary rendering change (labels/options/fallbacks
  must be behavior-identical); a second dict wire call appearing per session; by-name endpoint
  contract removal (out of scope).

## Escalation Rules

- **When to rewind to proposing**: new scope appears; key design assumption wrong; interfaces change materially
- **When NOT to continue**: contract intent lock no longer matches proposal scope
