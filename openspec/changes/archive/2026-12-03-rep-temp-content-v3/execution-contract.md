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

- **Change name**: rep-temp-content-v3
- **Problem to solve**:
报告侧裁决 #9（us-report-workflow：描述统一写所见、逐节文字输入撤场）已定稿——报告实例只有一个所见（findingsText）和一个意见（impression），分节纯粹是测量区。但模板侧仍沿用 D2 分节文本模型（节内 `finding` + 全局 `content.impression`）且 D1 互斥强制分节行的两列为 NULL。结果：模板无法携带固定所见/意见，报告页套用后医生必须手写两段文字，与「模板 = 固定所见/意见 + 测量项配置」的产品语义冲突（用户裁决 2026-12-03：content 只存分节，所见/意见所有模板统一走 finding/impression 两列；套用回填所见/意见）。

<!-- AI: summarize the above into 1-2 sentences -->
- **Intent summary**: 模板内容模型 v3——content 只存分节测量骨架（version 3，sections 仅 name+measures），所见/意见所有模板统一走 finding/impression 两列（废除 D1 互斥），V63 迁移恢复存量 impression，内部契约/套用回填补两列文本，web 编辑器双形态共用两列输入。
- **In scope**: lumen-system 模型/guard/V63 迁移/内部契约；lumen-feign 镜像 + lumen-us 透传；lumen-web 编辑器/右表/预览；活动变更 us-report-workflow-web 任务 4.4 语义修订（artifact 编辑）。
- **Out of scope**: 报告实例文档形状与纸面渲染；测值控件/自动保存/历史对比等 us-report-workflow-web 既有任务面；normal v2 union 规则；code 可选语义；占位符约定；打印提案。

## Approved Behavior

<!-- AI: review and confirm these verification scenarios -->
- `specs/exam-report/spec.md`
5:### Requirement: Template Aggregation for the Writing Surface
21:#### Scenario: Template list aggregates from the setting domain
27:#### Scenario: Applying a template yields the section skeleton and the prose pair
- `specs/exam-setting/spec.md`
5:### Requirement: Report Template Columns
24:#### Scenario: Public and private templates share one tree model
32:#### Scenario: The prose pair survives on structured rows
41:### Requirement: Structured Template Content
71:#### Scenario: Structured template stores the section skeleton and keeps the pair
79:#### Scenario: Invalid content rejected
89:#### Scenario: Blank or absent measure code writes through
96:#### Scenario: Full-replace null content converts structured to simple
102:#### Scenario: Single-sided range normal is accepted
110:### Requirement: Content v3 One-Shot Migration
126:#### Scenario: A v2 row converts to v3 with the impression restored
135:#### Scenario: Migration replay is a no-op
- `specs/web-system-console/spec.md`
5:### Requirement: Report Template Page
71:#### Scenario: Tab toggle switches scope without cross-leak
77:#### Scenario: Sectioned drawer edits the shared pair
84:#### Scenario: Conversion keeps the pair and starts an empty skeleton
91:#### Scenario: Structured row rejects v2-shaped content on save
98:### Requirement: Template Placeholder Convention and Live Preview
139:#### Scenario: Live preview renders the print shape
149:#### Scenario: Placeholder tokens highlight in the right table
165:#### Scenario: Save normalizes leading whitespace per line


## Design Constraints

- **Architecture/Decisions**:
1. **版本钉 2 → 3（而非 2 内加/减字段）**：v2→v3 是收缩性形状变更（删键），沿用 V47「版本号即形状契约」先例；guard 拒绝非 3（v1 plain-string normal、v2 残留 finding/impression 键都在拒绝面 naming the field）。迁移 V63 只重建 version=2 行。
2. **迁移把 content.impression 恢复到列，finding 列不动**：v2 行两列本就 NULL（D1 产物），节内所见文字随 v2 形状死亡（无恢复目标）；存量环境的分节模板会丢失节内所见文字（destructive，spec 已声明——产品语义本就裁定逐节文字撤场）。重放幂等（只触 version=2）。
3. **guardContent 保留、只换钉与键检查**：目录拒 content、version==3、normal union 规则原样；新增对 `sections[].finding` 键与顶层 `impression` 键的拒绝（naming the field）——不静默剥离，直写 API 的脏数据当场报错。
4. **内部契约在 `RepTempInternalContent` 上加 `finding`/`impression` 两个可选字段**（add-only Feign 纪律）；简单行内部接口继续答 `data=null`（消费侧 fail-close 不变），套用回填只发生在分节行——简单行的所见/意见回填暂不进本变更（活动变更 4.4 如需简单行回填，另行走聚合树接口的 prose 字段，不在本契约面）。
5. **编辑器双形态共用抽屉顶部的表现/意见输入**：简单模式=原两 textarea；分节模式=同样两个输入置于节卡片上方；底部影像意见块与节内所见 textarea 删除。简单→分节转换不再映射任何文本（两列保持），content 起空 sections 骨架；分节→简单仍拒绝。右表结构化行表现单元格保留「N 节 · M 项」摘要（结构提示仍有价值——记录的假设，若演示后觉得该格应显示所见全文，一行改动的事）；意见单元格统一读列。
6. **实体层撤字段**：`RepTempSection.finding`、`RepTempContent.impression` 删除（契约面随实体序列化——字段在就是契约垃圾）；`RepTempContent.version` 钉 3 校验迁到 service（现 Bean Validation @NotNull 保留 + service 比对）。演示数据已是 v3 形状，迁移在测试库为 no-op（version 已是 2 的行不存在——演示行已手工升 3 形状但 version 仍写 2，见 Risks）。
- **Technical constraints**: JDK 11 / Spring Boot 2.5 train；schema 变更仅走 Flyway（V63 in `lumen-system/src/main/resources/db/migration`）；Feign 契约 add-only；实体 Lombok 四件套不拆；jsonb+GIN 架构规则不变；永不修改既有 public 方法（撤 set-null 分支 = 修改既有行为，属规格声明的行为变更，走重写而非新增重载——TDD 红先行固化）。

## Task Batches

<!-- AI: review task batching; adjust goals/inputs/outputs per batch -->
5:- [ ] 1.1 红：`RepTempContentApiTests` 补 v3 用例——content version=3 通过、version=2 拒绝（含 `sections[].finding` 键 / 顶层 `impression` 键拒绝面 naming the field）、分节行写入后 finding/impression 两列保持请求文本（create/update 双路径不再 set-null）、content:null 全替换后两列存活且 sections 丢弃；绿：`RepTempContent` 删 `impression` 字段、`RepTempSection` 删 `finding` 字段、`guardContent` 换钉 version==3 + 新增两键拒绝、`RepTempServiceImpl.create/update` 撤 set-null 分支（update 路径两列改写请求文本）。验证：`./mvnw -pl lumen-system -am test -q` 全绿（重定向日志，报 exit code + 失败计数）。
6:- [ ] 1.2 V63 迁移 `V63__rep_temp_content_v3.sql`：单条 UPDATE 只触 `content->>'version'='2'` 行——`impression` 列 ← `content->'impression'`、content 按 WITH ORDINALITY 重建（sections 保序、measures 原样、去节 finding 键与顶层 impression 键、version 置 3）。红：`RepTempContentV3MigrationTests`（V47 测试先例）——v2 行转换断言（impression 恢复、键剥离、保序、measures 逐字节）+ 重放幂等（二次执行零变化）。验证：迁移测试全绿 + 测试库 Flyway 重放零 diff。
7:- [ ] 1.3 内部契约补两列：`RepTempInternalContent` 加 `finding`/`impression` 可选字段（add-only），`listInternalContent` 装配两列；红：`AuthRepTempInternalApiTests` 补断言——分节行响应携带两列文本、简单行仍答 `data=null`、目录/删除/私有仍 degrade。验证：测试全绿。
8:- [ ] 1.4 Feign 镜像与消费侧同步：`lumen-feign` system 的 `RepTempInternalContent` 镜像加同名字段（add-only）；`lumen-us` 报告域套用响应透传两列（模板内容聚合响应补 finding/impression）。验证：`./mvnw test -q`（全 reactor）exit 0。
12:- [ ] 2.1 编辑器双形态共用两列输入：`setting/rep-template` 抽屉顶部 影像学表现/影像意见 textarea 双模式常驻（分节模式置于节卡片上方），分节卡片撤节内所见 textarea、底部影像意见块删除，保存体 content 按 v3 序列化（version 3、sections 只剩 name+measures）、两列随请求正常提交。验证：pnpm dev 起真后端——新建分节模板填两列 + 测量项保存后行数据两列非空、重开抽屉回显一致（文本/DOM 检查，无需截图）。
13:- [ ] 2.2 转换与右表单元格：简单→分节撤映射（两列文本不动、content 起空骨架）；分节→简单仍拒绝；右表结构化行 意见 单元格改读 impression 列、表现单元格保留「N 节 · M 项」摘要。验证：页面文本/DOM 检查 + 既有 rep-template 套件回归绿。
14:- [ ] 2.3 报告预览 modal：分节模式渲染顺序 = 各节 节名 + two-up 测量表 → 所见段落 → 意见段落（数据源改两列）；节内所见段落撤。验证：预览 DOM 断言 + 既有预览测试回归绿。
18:- [ ] 3.1 修订 `openspec/changes/us-report-workflow-web`：web-us-station delta 的 Template Tree and Apply requirement 升级为「confirm 后重建节区 + 回填所见/意见」、proposal/design 决策 7 与任务 4.4 描述同步、补依赖注记（回填字段来自 rep-temp-content-v3 内部契约，4.4 实现排在其合入之后）。验证：`openspec status --change us-report-workflow-web` 正常、delta 与本变更 exam-report delta 语义一致。
22:- [ ] 4.1 全量验证：`./mvnw test -q`（全 reactor）+ `cd lumen-web && pnpm build` 均 exit 0；`openspec validate rep-temp-content-v3` 通过；共享测试库手工校验——迁移重放后 `SELECT id, finding IS NOT NULL, impression IS NOT NULL, content->>'version' FROM system.rep_temp WHERE content IS NOT NULL` 全行 v3 且两列齐全。

## Test Obligations

<!-- AI: identify behaviors requiring failing-test-first from scenarios above -->
- **Behaviors requiring failing-test-first**: ①v3 guard（version 钉 3 / `sections[].finding` 与顶层 `impression` 键拒绝 naming the field）②分节行两列持久化（create/update 双路径不再 set-null）③content:null 全替换两列存活 ④V63 迁移（impression 恢复 + 键剥离 + 保序 + measures 逐字节 + 重放幂等）⑤内部契约两列装配（分节行携带、简单行 data=null 不变）。
- **Required edge cases**: v1 plain-string normal 仍拒；单侧开区间/文本 normal 原样通过；空 sections 拒绝与目录拒 content 不回归；迁移对简单/目录行零触碰；重放对 v3 行零触碰。
- **Regression-sensitive areas**: 既有 rep-temp 套件（Content/NormalRange/InternalApi/PermPin/ScopePerm）、V47 迁移测试、编辑器转换与预览既有断言、右表摘要渲染。

## Execution Mode

- **Mode**: `SDD`
- **Selection rationale**: 8 个任务跨模块（lumen-system + lumen-feign + lumen-us + lumen-web）且任务 3.1 跨 openspec 变更耦合、1.4 依赖 1.1/1.3 合入序、2.x 依赖 1.x 契约字段——超 Batch Inline 阈值，按批派 implementer（批 1 = 任务组 1；批 2 = 任务组 2+3；批 3 = 验证 4.1）。

## Verification Dimensions

| Dimension | Status | Findings |
|:--|:--|:--|
| Completeness | Pass | 3 delta capabilities 全覆盖 proposal Capabilities；8 任务均有内嵌验证；迁移/契约/编辑器/预览面齐 |
| Correctness | Pass | v3 形状与演示数据（测试库 1286–1301）一致；V47 先例映射到 V63；D1 废除的写路径面（create/update set-null 分支）已点名 |
| Coherence | Pass | exam-report delta（回填契约）↔ us-report-workflow-web 4.4 修订（任务 3.1）语义一致；依赖顺序在 tasks/design 标注 |

**Overall**: Pass（2026-12-03 propose 会话自审）

## Review Gates

- **Mandatory review points**: ①任务 3.1 对活动变更 us-report-workflow-web 的修订须与 exam-report delta 逐条对齐（用户已确认回填语义）；②V63 迁移 SQL 在共享测试库重放验证后才可提交；③演示数据 version 仍为 2——迁移上线后按 tasks 4.1 的 SELECT 复核全行 v3。
- **Blocking categories**: 迁移测试红、Feign 镜像破坏性改动（必须 add-only）、跨域写码（前端任务不得动 Java，反之亦然）。

## Escalation Rules

- **When to rewind to proposing**: new scope appears; key design assumption wrong; interfaces change materially
- **When NOT to continue**: contract intent lock no longer matches proposal scope
