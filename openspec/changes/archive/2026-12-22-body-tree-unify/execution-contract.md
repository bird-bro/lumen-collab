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

- **Change name**: body-tree-unify
- **Problem to solve**:
The 部位分组 / 检查部位 two-concept dictionary caused a real binding failure (a
folder was bound to 浅表其他 instead of 甲状腺及颈部淋巴结 — the names look alike
but the entities differ), and the group layer has zero business consumers (items,
templates, MWL all anchor to bodies only). The template library's organization is
NOT anatomy-shaped in reality — templates are item-shaped and cross-cutting — so
the freeform template tree stays; what unifies is the DICTIONARY: one pure body
tree, and every picker/binding target reads from that single tree.

Unify the body dictionary into ONE pure body tree (the group layer retires;
groups become top-level body nodes) and make every picker/binding target read
that single tree — the freeform template tree and the archived matching rule
stay untouched.
- **In scope**: V73 merge migration (groups → top-level nodes, bodies re-parent,
  `group_id`/table drop); group machinery retirement (classes, endpoints,
  `ItemVO.groupName`, the item page group filter); the 检查部位 page tree editor;
  the 检查项目 drawer/filter tree picker; the report-template binding tree picker;
  same-batch seed-pin updates.
- **Out of scope**: deriving the template tree from the body tree; changing the
  expand-keys matching rule or the US report panel; a group-binding mechanism;
  MWL composition; retiring the freeform template folders.

## Approved Behavior

<!-- AI: review and confirm these verification scenarios -->
- `specs/exam-setting/spec.md`
5:### Requirement: Exam Body Group Columns
18:### Requirement: Body Group and Body Endpoints
31:### Requirement: Body Endpoints
39:#### Scenario: Body list returns the whole forest
45:#### Scenario: Body CRUD unchanged under the same family
53:### Requirement: Exam Body Columns
65:#### Scenario: Body belongs to a group and may nest
76:#### Scenario: Body nests under its parent part
85:#### Scenario: Body carries the device-facing fields
93:#### Scenario: The merge migration converges
- `specs/web-system-console/spec.md`
5:### Requirement: Exam Body Page with In-Page Group Management
25:#### Scenario: Left column manages groups without leaving the page
34:#### Scenario: Tree editor manages the body tree in place
39:#### Scenario: Blocked group delete shows the reason
44:#### Scenario: 操作 header carries the refresh affordance
50:#### Scenario: Centered columns
57:#### Scenario: Forest renders as an expanded tree
64:#### Scenario: Keyword filter prunes to hits plus ancestors
70:### Requirement: Exam Item Page
92:#### Scenario: Group selection cascades the body options
102:#### Scenario: The 检查部位 picker is a body tree
108:#### Scenario: Create posts to the real backend
114:#### Scenario: Filter bar omits the 常用项目 toggle
121:#### Scenario: 项目 cell carries the code on a second line
128:#### Scenario: Centered count and score columns, renamed headers
136:#### Scenario: Table renders the remark column
142:#### Scenario: 操作 header carries the refresh affordance
149:#### Scenario: Drawer order and the closing 常用项目 line
186:### Requirement: Template Folder Body Anchor Binding
199:#### Scenario: The directory drawer binds an optional body part
205:#### Scenario: Clearing the select unbinds the folder
210:#### Scenario: The drawer binds through the 部位分组 → 检查部位 cascade
222:#### Scenario: The binding picker is a body tree
229:#### Scenario: The folder tree echoes the bound body name


## Design Constraints

- **Architecture/Decisions** (design.md D1–D5):
- D1 merge migration V73 (transactional, replay-converging; groups → top-level
  nodes; `group_id`/table drop).
- D2 exam-body `GET /list` = whole forest; 检查部位 page = single-tree editor.
- D3 检查项目 page loses the group dimension (filter select + drawer cascade →
  tree picker; `ItemVO.groupName`/`groupId` param retire).
- D4 the template binding picker = the same tree picker (any node selectable;
  containers cover descendants via the archived ancestor hit rule; the archived
  `rep_temp.body_id` validation untouched).
- D5 group machinery retires end-to-end (entity/mapper/service/controller/
  endpoints, frontend client + types); `SettingSchemaSeedTests` pins update
  same-batch (zero-FK contract holds).
- **Technical constraints**: no existing public method signatures edited
  (retire/delete or additive only); affected test classes fixed in the same
  batch; English artifacts/comments; expand-keys and the US surface untouched.

## Task Batches

<!-- AI: review task batching; adjust goals/inputs/outputs per batch -->
5:- [ ] 1.1 Flyway `V73__body_tree_merge.sql` (transactional: group rows → top-level body nodes, bodies re-parent, `group_id` drops, table retires) — verify the new migration test asserts the merged shape, the fresh-install replay and the zero-FK contract stays green
6:- [ ] 1.2 Group machinery retire: `ExamBodyGroup*` classes delete, `ExamBody.groupId`/insert-update paths drop the field, `GET /list` returns the whole forest (no `groupId` param), delete-refusal on children stays — verify the updated `ExamBodyApiTests`/seed pins (`SettingSchemaSeedTests`: group columns out, body columns updated) are green
7:- [ ] 1.3 Item-side group refs retire: `ItemVO.groupName`, the item page `groupId` query param, the group-name join, `ExamItemServiceImpl`/`ExamMethodServiceImpl` group deps — verify the item API tests stay green
11:- [ ] 2.1 检查部位 page → body tree editor (group column retires; 新建根部位/新建子部位/编辑/删除; 上级部位 tree picker excluding own subtree; keyword prune stays) — verify `exam-body-page.test.tsx` covers the tree editor and the blocked delete
12:- [ ] 2.2 检查项目 page → tree picker (filter bar drops 部位分组; drawer 检查部位 tree picker, any node selectable) — verify `exam-item-page.test.tsx` covers the picker and the dropped group filter
13:- [ ] 2.3 报告模板 drawer binding → tree picker (any node; container = descendant coverage); `exam-body-group.ts` client + group types retire — verify `rep-temp-page.test.tsx` covers the tree binding and `setting-api.test.ts` stays green

## Test Obligations

<!-- AI: identify behaviors requiring failing-test-first from scenarios above -->
- **Behaviors requiring failing-test-first**: the merge migration (merged shape +
  fresh-install replay — new migration test class); the whole-forest body list;
  the tree editor page (root/child create, blocked delete, keyword prune); the
  item drawer tree picker + dropped group filter; the template binding tree
  picker.
- **Required edge cases**: empty-forest modality; delete refusal on nodes with
  children; binding to a container node; keyword prune keeping ancestor chains;
  seed pins after the merge (group columns gone, body columns updated).
- **Regression-sensitive areas**: the zero-FK contract and column pins
  (SettingSchemaSeedTests); expand-keys untouched; the archived template binding
  validation semantics unchanged; the exam-item CRUD flows.

## Execution Mode

- **Mode**: `SDD`
- **Selection rationale**: 6 tasks across two stacks with a destructive schema
  migration at the foundation — cross-module dependency chain and risk
  indicators beyond Batch Inline.

## Verification Dimensions

| Dimension | Status | Findings |
|:--|:--|:--|
| Completeness | Pending | - |
| Correctness | Pending | - |
| Coherence | Pending | - |

**Overall**: Pending

## Review Gates

- **Mandatory review points**: 
- **Blocking categories**: 

## Escalation Rules

- **When to rewind to proposing**: new scope appears; key design assumption wrong; interfaces change materially
- **When NOT to continue**: contract intent lock no longer matches proposal scope
