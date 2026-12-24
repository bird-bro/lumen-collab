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

- **Change name**: patient-archive-correction-web
- **Problem to solve**:
患者档案修正的前端面（coordination: patient-archive-correction）：登记台发现档案错录
时需要自助纠错入口，管理侧需要档案治理页的家。原型权威
`docs/prototypes/patient-archive-correction.html`（2026-12-02 用户过目）；菜单 A 案
（数据→档案→患者档案）与入口②（修改登记单抽屉跳转）均为用户裁决。后端端点已存在
（sev 变更只补门控与种子），本变更交付页面与两个入口。

<!-- AI: summarize the above into 1-2 sentences -->
- **In scope**:

- **Out of scope**:
<!-- AI: extract 'Out of scope' items from the scope section above -->

## Approved Behavior

<!-- AI: review and confirm these verification scenarios -->
- `specs/web-patient-archive/spec.md`
11:### Requirement: Patient Archive Page
20:#### Scenario: The query band drives the paged list
27:#### Scenario: A perm-less session degrades honestly
33:### Requirement: Archive Correction Drawer
42:#### Scenario: A correction saves the six editable fields
49:#### Scenario: A merged archive surfaces the refusal verbatim
55:#### Scenario: 证件号变更 triggers the duplicate-archive confirmation
63:### Requirement: Amendment Drawer Deep-Link Entry
72:#### Scenario: The deep link opens the patient's drawer pre-selected
78:#### Scenario: The amendment surface stays identity-unwritable


## Design Constraints

- **Architecture/Decisions**:
- **D1 路由与挂载**：`menu-paths.ts` 增 `system/patients/index → /system/patients`
  （component 键与 sev 种子一致——内容锚定契约）；页面组件
  `src/pages/system/patients/index.tsx` 用 ConsolePage 壳。
- **D2 API 客户端**：新 `src/api/patients.ts`——GET 分页 / GET {id} / PUT {id} /
  POST {id}/resolve-or-merge 四个类型化函数，从既有端点契约直写（无新契约）。
- **D3 证件号变更确认流**：保存时 diff 证件号 → 不同则 Modal.confirm 说明重复检测
  与合并语义 → 确认后先 PUT 更新；后端 resolve-or-merge 由确认流调用（命中检测的
  服务端语义以 sev 实现为准，前端只做确认步 + 结果如实呈现）。
- **D4 入口② 传参**：路由 query `patUid`；页面 mount 时有 patUid → 自动查询并
  展开该患者修正抽屉（详情 GET {id} 补全行数据）；深链对无权用户如实降级。
- **D5 测试缝**：vi.mock('@/api/patients') 套件缝桩（页面测试不假绿——断言走
  closest 就近作用域，vitest-jsdom 惯例）；入口② 回归由既有 us-registration-page
- **Technical constraints**:
<!-- AI: fill from proposal Constraints -->

## Task Batches

<!-- AI: review task batching; adjust goals/inputs/outputs per batch -->
5:- [ ] 1.1 `src/test/patient-archive-page.test.tsx`：查询带驱动分页列表（mono 过滤值
9:- [ ] 1.2 `us-registration-page.test.tsx` 增量断言（红）：修改登记单双宿主身份锁定行
14:- [ ] 2.1 `src/api/patients.ts` 类型化客户端（分页/详情/修正/合并四函数）
15:- [ ] 2.2 `src/pages/system/patients/index.tsx` 页面（查询带/列表/修正抽屉/确认步/
17:- [ ] 2.3 RegistrationEditForm 身份锁定行加"档案纠错 ↗"（双宿主）
21:- [ ] 3.1 页面套件 + us-registration-page 套件绿；`pnpm build` 绿
22:- [ ] 3.2 用户视觉确认（原型已过目，实现对齐原型）；跨栈 gate 后与 sev 批量归档

## Test Obligations

<!-- AI: identify behaviors requiring failing-test-first from scenarios above -->
- **Behaviors requiring failing-test-first**: 
- **Required edge cases**: 
- **Regression-sensitive areas**: 

## Execution Mode

- **Mode**: `Inline` | `Batch Inline` | `SDD`
- **Selection rationale**: <!-- AI: choose based on task count and complexity -->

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
