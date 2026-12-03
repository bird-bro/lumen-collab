# Batch 3 Brief: 临时池与贴图（tasks 3.1–3.4）

You are implementing Batch 3 of `us-report-workflow-sev`. Read THIS brief + pointed files; do NOT load the full contract.

## Tasks（全部 TDD 红→绿）
3.1 临时池：`POST /api/v1/us/captures`（PNG/JPG 上传，multipart；浮窗抓帧与手动上传同源同端点）、`GET /api/v1/us/captures?orderId=`、`DELETE /api/v1/us/captures/{id}`。**免锁旁路铁律**：池写/读/删不做任何锁检查（他人持锁时仍可写池——spec Scenario: Staging capture bypasses the report lock）
3.1b 报告读端点：`GET /api/v1/us/reports/{orderId}`——返回实例（content + 贴图列表 numberNo 升序 + 临时池列表）；coordination doc 契约表在列（batch2-review Important#1：web 依赖面，无此端点 web 会 404）；无锁副作用，任何状态可读
3.2 贴图幂等：`POST /api/v1/us/reports/{orderId}/images`（body: captureFileId）——(capture_file_id, report_id) 唯一键兜底；重复贴图返回既有行（no-op 非 4xx）
3.3 取消贴图 `DELETE /api/v1/us/reports/{orderId}/images/{imageId}`——只删贴图行，**池文件保留**；删池文件时**级联删已贴行并重排补洞**（number_no 无洞）
3.4 拖拽重排：`PUT /api/v1/us/reports/{orderId}/images/order`（body: 按 新顺序 的 imageId 数组）——一事务回写 number_no 1..N；读端按 numberNo 升序
   - 文件存储：沿用 lumen-sev 既有上传/文件落盘惯例（查同服务既有上传实现，如 org-logo-upload 或患者档案归档的存储路径惯例；无惯例则落本地 data 目录 + 返回相对 url，设计约束写进 report）

## Authoritative files
- `openspec/changes/us-report-workflow-sev/specs/exam-report/spec.md`（Requirement: Capture Staging Pool / Report Image Paste and Ordering——六个 Scenario 是验收原文）
- `openspec/changes/us-report-workflow-sev/design.md`（决策 5 贴图编号/唯一键/级联）
- `openspec/changes/us-report-workflow-sev/reports/batch1-report.md` + `batch2-report.md`（entity/controller 惯例延续）

## House conventions (hard)
- 同 Batch 1/2 brief（构建命令显式 JDK 11、共享测试库 DELETE 硬删清扫、Entity Lombok、Hutool 先行、naming.md）
- 测试：幂等重复贴图、级联补洞断言 number_no 1..N 无洞、乱序重排断言、免锁旁路（他人持锁时池写成功）、multipart 上传用测试惯用法（查同服务既有文件上传测试）

## Out of scope (YAGNI)
视频/录像、打印、缩略图生成、云存储。

## Deliverables
- 池与贴图端点全绿
- Report: `openspec/changes/us-report-workflow-sev/reports/batch3-report.md`（RED 轮数/测试计数/存储落点决策/偏离及理由）
- Commit: `feat(sev): the capture staging pool and report images (us-report-workflow-sev batch 3)`
