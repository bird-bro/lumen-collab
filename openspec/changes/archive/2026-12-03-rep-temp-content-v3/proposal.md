# Proposal: rep-temp-content-v3

## Why

报告侧裁决 #9（us-report-workflow：描述统一写所见、逐节文字输入撤场）已定稿——报告实例只有一个所见（findingsText）和一个意见（impression），分节纯粹是测量区。但模板侧仍沿用 D2 分节文本模型（节内 `finding` + 全局 `content.impression`）且 D1 互斥强制分节行的两列为 NULL。结果：模板无法携带固定所见/意见，报告页套用后医生必须手写两段文字，与「模板 = 固定所见/意见 + 测量项配置」的产品语义冲突（用户裁决 2026-12-03：content 只存分节，所见/意见所有模板统一走 finding/impression 两列；套用回填所见/意见）。

## What Changes

- **BREAKING** 内容模型 v3：`content` 瘦身为纯测量骨架 `{ "version": 3, "sections": [ { "name": string, "measures": [ { "code": string|null, "label": string, "unit": string|null, "normal": null | {kind:range,min,max} | {kind:text,text} } ] } ] }` —— 节内 `finding` 键与全局 `impression` 键全部移除；分节唯一职责 = 配置测量项。
- **BREAKING** D1 互斥废除：所有模板（简单 + 分节）都正常读写 `finding`/`impression` 两列，每个模板恒为 1 所见 + 1 意见；分节行两列不再置 NULL（写路径撤除 set-null 分支）。
- 版本钉 2 → 3，V63 一次性数据迁移（V47 先例）：v2 行 → `impression` 列恢复自 `content.impression`、剥离节内 `finding` 键与全局 `impression` 键、`version` 置 3（节顺序/measures/normal 原样保留）；简单行与目录行不动；重放幂等。
- 内部契约补两列：`GET /api/v1/setting/internal/rep-temps/{id}/content`（及 Feign 镜像/消费侧）在分节骨架之外携带模板的 `finding`/`impression` 文本，作为报告页套用回填的数据源。
- web 报告模板编辑器（web-system-console）：分节抽屉撤除节内所见 textarea 与底部影像意见块，抽屉顶部补 影像学所见/影像意见 两个输入（与简单模式同源两列，双形态共用）；简单→分节单向转换撤除「表现→首节所见 / 意见→content.impression」映射（两列文本保持不动，content 只带节骨架）；右表结构化行的 意见 单元格改读 impression 列。
- 报告预览 modal：分节预览的意见行改读 `impression` 列（所见行展示两列文本）。
- 活动变更 `us-report-workflow-web` 修订（本变更之外的单独 artifact 编辑）：任务 4.4 套用语义升级为「confirm 后重建节区 + 回填所见/意见」，其 web-us-station delta 同步修订；依赖本变更的内部契约先行合入。

## Capabilities

### New Capabilities

（无——全部为既有能力的需求修订。）

### Modified Capabilities

- `exam-setting`: Report Template Columns（D1 互斥 → 两列与 content 共存，每模板恒 1 所见 + 1 意见）、Structured Template Content（v3 形状：sections 只剩 name+measures；version 钉 3；写路径保留两列）、新增 v3 一次性迁移 requirement（V47 先例）。
- `exam-report`: Template Aggregation for the Writing Surface（内部内容响应在分节骨架外携带 finding/impression 文本；套用回填的契约面）。
- `web-system-console`: Report Template Page（分节抽屉补所见/意见输入、撤节内所见与底部影像意见、转换撤映射、右表意见单元格读列）、Template Placeholder Convention and Live Preview（预览意见/所见读两列）。

## Impact

- **后端（lumen-system）**：`RepTemp` 写路径（create/update 撤 set-null 分支）、`guardContent`（version 钉 3）、`V63__rep_temp_content_v3.sql` 迁移、`RepTempSection`/`RepTempContent` 实体（撤 finding/impression 字段）、`InternalRepTemp*` DTO/controller（补两列）。
- **Feign/消费侧**：`lumen-feign` system 镜像 DTO 补字段（add-only）；`lumen-us` 报告域透传（套用响应补两列）。
- **前端（lumen-web）**：`setting/rep-template` 编辑器抽屉与右表单元格、报告预览 modal；`us` 诊断页套用回填随活动变更任务 4.4。
- **依赖顺序**：`us-report-workflow-web` 任务 4.4 的回填依赖本变更内部契约先行落地（两变更并行推进，本变更先合）。
- **演示数据**：共享测试库 `system.rep_temp` id 1286–1301 已按 v3 目标形状手工重排（直插非 seed），可作为迁移目标态参照；重建库即失，不入 Flyway。
