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

- **Change name**: report-pdf-at-complete
- **Problem to solve**:
The archived PDF currently generates only when a doctor prints (report-print-template batch 3: print → after-commit archive). The cloud-report scenario — a patient scans a QR code and views the report remotely, never triggering a physical print (the FILM-lineage future surface) — needs the PDF to exist the moment the report is signed; today a signed-but-unprinted report has no archived PDF at all. Separately, the dominant operator habit on the ward is "just click 打印": today the print tile is locked until the report is signed, forcing every print-first doctor into two deliberate steps (完成 → 打印). The archive should be a consequence of signing, and printing from 诊断中 should compound sign + print into one action. Both were user rulings on 2026-12-09.

<!-- AI: summarize the above into 1-2 sentences -->
- **Summary**: PDF 归档从"打印后"移到"完成（签发）后"——每次完成插入版本行并在事务提交后跑既有归档管线；诊断中点打印=一键复合（签发+打印+归档 1 版，终态已打印）；版本链留存为报告变更记录；新增最新归档版本读取，web 下载入口换源。
- **In scope**: `us_report_pdf_version` 表（core 实体族 + us Flyway）；submit after-commit 归档钩子；归档编排服务改名 refocus；print 复合分支（IN_DIAGNOSIS→submit→PRINTED）；`GET /pdf-archive/latest`；print log 归档列休眠；web 打印 tile 复合化 + 弹框下载换源。
- **Out of scope**: 患者扫码云报告查看端（后续 FILM 对齐提案）；归档历史管理 UI；专用补档端点（补档=重开+再完成）；放射科接线（内核实体就绪、接线留 us 域）；渲染资产/分页/sidecar 契约任何变更。

## Approved Behavior

<!-- AI: review and confirm these verification scenarios -->
- `specs/exam-report/spec.md`
5:### Requirement: Report Instance Lifecycle
32:#### Scenario: Submit queues the PDF archive after commit
40:#### Scenario: Submit signs even when the sidecar is absent
47:#### Scenario: Compound print from 诊断中 signs, prints and archives in one click
55:### Requirement: Report Print Action and Archive
74:#### Scenario: First print flips a signed report to PRINTED
81:#### Scenario: Print on an unsigned-and-unlocked report is refused
88:#### Scenario: Compound print from 诊断中 by a non-owner is refused
95:#### Scenario: Reprint appends a log row without changing status
100:#### Scenario: Print view reads without side effects
108:#### Scenario: Print log keeps print history without the archive face
116:### Requirement: Versioned PDF Archive
132:#### Scenario: Re-completion appends a new version and keeps history
138:#### Scenario: Latest archive read answers the newest archived version
145:#### Scenario: Nothing archived answers null
151:#### Scenario: Version rows are per instance and ordered
- `specs/report-print-pipeline/spec.md`
5:### Requirement: Renderer Sidecar Contract and PDF Archive
21:#### Scenario: Sign archives a PDF through the sidecar
28:#### Scenario: Sidecar absent degrades to paper-only with FAILED version
34:#### Scenario: Archived PDF reproduces the printed layout
40:#### Scenario: Plain print of a signed report reuses the archive
- `specs/web-us-station/spec.md`
5:### Requirement: Report Print Tile and Print View
25:#### Scenario: Preview tile opens the preview dialog without side effects
31:#### Scenario: 打印 in 诊断中 compounds sign and print in one click
39:#### Scenario: Print tile records the print on a signed report
46:#### Scenario: Tiles render their availability honestly
52:#### Scenario: 下载 PDF rides the latest archived version


## Design Constraints

- **Architecture/Decisions**:
### D1 — Version rows are a core entity in the department schema (the print-log shape)
`ReportPdfVersion` entity + mapper live in `lumen-core` report family
(`org.birdbro.lumen.core.report`), `@TableName("us_report_pdf_version")` landing in each
department's schema — the exact `us_report_print_log` pattern (D5 of report-print-template).
Columns: `id`, `report_id` (instance id), `version` (1-based per instance), `pdf_url`
(null until ARCHIVED), `archive_status` (PENDING/ARCHIVED/FAILED — reuse the print log's
constants), `trigger_source` (SUBMIT / COMPOUND_PRINT), `generated_by`, `generated_time`
+ the OPS `EntityBase` audit fields. Flyway: one additive migration in the us schema.
Version number = `COALESCE(MAX(version), 0) + 1` for the instance, computed in the sign
transaction (the report lock is held — no concurrent sign exists on the same instance).
### D2 — The archive hook rides the submit transaction, not the print transaction
`UsReportLifecycleServiceImpl.submit` inserts the version row (PENDING) inside the sign
- **Technical constraints**: JDK 11 / OPS-verified train（版本勿动）；additive-first（core 实体族新文件，print log 列不删不弃用迁移）；after-commit 钩子绝不进签发事务；Feign 显式数组注册不变；web 无 mock 层（测试在 api seam 桩）；版本号在签发事务内 max+1（报告锁在手，无并发签发）。

## Task Batches

<!-- AI: review task batching; adjust goals/inputs/outputs per batch -->
5:- [ ] 1.1 `lumen-core` report family: `ReportPdfVersion` entity (`@TableName("us_report_pdf_version")`, OPS Lombok combo, `@author birdbro`) + `ReportPdfVersionMapper`; archive-status constants reuse the print log's (PENDING/ARCHIVED/FAILED) and trigger-source constants (SUBMIT / COMPOUND_PRINT)
6:- [ ] 1.2 Flyway additive migration in `lumen-us` `db/migration`: `us_report_pdf_version` (id, report_id, version, pdf_url, archive_status, trigger_source, generated_by, generated_time + EntityBase audit fields; index on report_id)
10:- [ ] 2.1 Rename `UsReportPrintArchiveService(Impl)` → `UsReportPdfArchiveService(Impl)`; `archive(orderId, versionId)` settles a version row (ARCHIVED + url / FAILED); machinery unchanged (printView → shell Feign → data-URI images → payload seam → sidecar → storePdf → settle); FAILED keeps pdf_url null
11:- [ ] 2.2 `submit` (lifecycle impl): insert version row (version = max+1 per instance, trigger SUBMIT, status PENDING, operator) inside the sign transaction; register the after-commit archive hook (never in-tx); submit variant carries the trigger source so compound print reuses it
12:- [ ] 2.3 `UsReportPrintServiceImpl.print`: remove the archive queue + archive-service dependency (print log row loses archive status/url writes)
16:- [ ] 3.1 `print` guard widening: accept IN_DIAGNOSIS (lock owner) → lifecycle `submit(orderId)` in the same tx (trigger COMPOUND_PRINT) → existing COMPLETED → PRINTED flip + `markPrinted` + log row; REGISTERED / IN_EXAM / no-instance refusal unchanged; non-owner IN_DIAGNOSIS refuses via the submit CAS (lock-conflict error)
17:- [ ] 3.2 `GET /us/reports/{orderId}/pdf-archive/latest` controller route (report perms family) → `ReportPdfVersionLatest` view (version, archiveStatus, pdfUrl, generatedTime) or null; newest ARCHIVED by version desc
18:- [ ] 3.3 TDD (tests first, red → green): submit queues version N after commit (GoldenTests-style suite); sidecar-absent sign still lands + row FAILED; compound print from 诊断中 ends PRINTED with version 1 + log row; non-owner compound print refuses; signed print creates no version; re-sign after recall appends N+1 keeping N; latest read answers newest ARCHIVED / null; print-log rows carry null archive fields
22:- [ ] 4.1 `pages/us/report/index.tsx`: 打印 tile gate `signed` → `signed || editable` with the compound title (完成并打印), aria/title text; tile classes follow the 2026-12-09 `.off` visual rule
23:- [ ] 4.2 `print-preview-dialog.tsx`: archive read swaps `latestPrintLog` → `pdfArchiveLatest` (`@/api/us-report` new typed client from the contract); 下载 PDF rides the version url; print log read removed from the dialog
24:- [ ] 4.3 TDD (tests first): dialog auto-print on 诊断中 patch chip via onPrinted PRINTED; 下载 PDF rides pdf-archive/latest url and hides when null; workbench tile enablement matrix (打印 in 诊断中, 预览 signed-only); existing print-preview-dialog + us-report-page suites stay green
28:- [ ] 5.1 `/opsx:verify`: L1 build (backend `./mvnw compile -q` main-only via user-IDEA loop for tests; web `pnpm build`), L2 WHEN/THEN sweep over the three spec deltas, L3 affected suites
29:- [ ] 5.2 Confirm the matrix end-to-end on the real backend: 完成-only report has version 1 without any print; 诊断中 one-click 打印 ends 已打印 with version 1; recall → edit → complete appends version 2 with version 1 intact

## Test Obligations

<!-- AI: identify behaviors requiring failing-test-first from scenarios above -->
- **Behaviors requiring failing-test-first**: submit after-commit 插入版本 N（事务内 PENDING/提交后 ARCHIVED）；sidecar 缺席签发仍落地 + 版本行 FAILED；诊断中复合打印终态 PRINTED + 版本 1 + log 行；非锁主复合打印拒绝（lock-conflict）；已签打印不起新版本；重开再完成追加 N+1 且 N 原样；latest 读=最新 ARCHIVED/无则 null；print log 新行归档列为 null
- **Required edge cases**: 并发提交 CAS 走 signOnSubmit 既有守卫；版本行 generated_by=提交操作者；COMPOUND_PRINT 触发源标记；弹框 onPrinted 原位刷 chip（无重锁往返）；下载入口在 FAILED/null 时隐藏（没有数据不要显示）
- **Regression-sensitive areas**: 既有打印流（COMPLETED→PRINTED + log 行）不回归；预览弹框 verbatim payload 契约不回归；print-preview-dialog + us-report-page 两套既有用例全绿； Feign 数组注册面不动

## Execution Mode

- **Mode**: `Batch Inline`
- **Selection rationale**: 13 任务全部机械性强、文件级已定（design D1-D5）；跨模块链为顺序依赖非并行风险；按用户 token 纪律（2026-12-03 最高优先）本会话内顺序实现，不派 subagent。

## Verification Dimensions

| Dimension | Status | Findings |
|:--|:--|:--|
| Completeness | Done | 三 delta 覆盖 触发时机/版本链/复合打印/换源读/web tile 全部裁决面；degrade 与补档路径有 scenario |
| Correctness | Done | 复合打印走 submit 复用（CAS/锁主守卫沿用），无新状态机边；print log 列休眠不破坏既有读 |
| Coherence | Done | design D1-D5 与 tasks 1-5 一一对应；proposal Out of scope 与 design Non-Goals 一致 |

**Overall**: Done（propose 阶段自审；verify L2 再全量扫 WHEN/THEN）

## Review Gates

- **Mandatory review points**: 
- **Blocking categories**: 

## Escalation Rules

- **When to rewind to proposing**: new scope appears; key design assumption wrong; interfaces change materially
- **When NOT to continue**: contract intent lock no longer matches proposal scope
