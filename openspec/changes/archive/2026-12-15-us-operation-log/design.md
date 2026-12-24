# Design

## Context

The backend log is fully landed (user ruling 2026-12-08): `us_order_operation_log` (V66), write points across `RegistrationOrderServiceImpl` (REGISTER/AMEND/CANCEL), `UsReportLifecycleServiceImpl` (ENTER/REOPEN/SAVE_DRAFT/SUBMIT/ABANDON), `UsReportImageServiceImpl` (PASTE/UNPIN/REORDER), `UsCaptureServiceImpl` (CAPTURE/DELETE_CAPTURE), `UsReportPrintServiceImpl` (PRINT); operator rides EntityBase `create_by` meta-fill with read-time batched name resolution; the read endpoint is gated `us:report:enter`; the web client `listReportOperations` is typed. Only the drawer wiring and the AMEND diff are missing. See proposal.md for motivation.

## Goals / Non-Goals

**Goals:**
- Beautify and fix the 操作记录 drawer UX: non-modal side-rail drawers (`mask={false}`), unified mutually-exclusive rail toggle + active highlight, loading/refresh/filter controls, no clear-on-close flicker, and card-style semantic timeline with expandable before→after field diffs.
- Record real report-content diffs (`findingsText`, `impression`, `sections[].measures[].value`) and AMEND field diffs as structured `changes` (`[{field, before, after}]`) + concise `detail` summaries.

**Non-Goals:**
- No dict-table for action labels (system tokens, frontend constant map).
- No permission change (the endpoint's `us:report:enter` gate already covers the report page surface).
- No backfill of historical rows (they stay `changes = null` and render `detail` when present).

## Decisions

1. **AMEND diff = server-computed compact text.** `RegistrationOrderServiceImpl.amend` diffs the stored order against the incoming patch (server is truth) over the ten editable dialog fields (姓名/性别/年龄/影像号/门诊号/住院号/床位号/临床诊断/申请科室/申请医生), rendering each changed field as `字段名: 旧值→新值` joined by `；`. Alternative rejected: JSON detail + typed handler + expandable table UI (mybatis-mp jsonb hazards, UI weight, no user demand beyond readability).
2. **Overflow guard.** Values render through the existing display resolution where applicable; each side of a diff value caps at 40 chars, and the joined text truncates field-by-field to fit 255 with a trailing `…` so the column capacity is never exceeded.
3. **Label map = frontend constant.** `OPERATION_ACTION_LABELS` in the report page module: REGISTER 登记, AMEND 信息修改, CANCEL 取消登记, ENTER 进入诊断, REOPEN 修改报告, SAVE_DRAFT 保存草稿, SUBMIT 签发, ABANDON 放弃报告, PASTE 贴图, UNPIN 取消贴图, REORDER 贴图排序, CAPTURE 采集影像, DELETE_CAPTURE 删除采集, PRINT 打印. Unknown token falls back to the raw token (forward-compatible with future backend codes).
4. **Fetch per open, no cache.** Unlike the history rail's cached lists, the log changes while the workbench is open; the drawer fetches on each open with an alive-flag guard. Time renders `YYYY-MM-DD HH:mm` (dayjs zh-cn already registered).
5. **Component placement.** The timeline body lives inside `HistorySideRail` (the rail's own surface); `index.tsx` passes `orderIdNum`. No new component file, no store.
6. **Timeline form + no-op entry collapse (2026-12-15 user ruling).** The drawer renders AntD `Timeline` items instead of stacked rows; consecutive ENTER rows by the SAME operator with no intervening action collapse into one item (`进入诊断 ×N`, most recent time kept) — re-opening without acting is browsing noise, and the append-only rows stay intact for audit; different-operator ENTERs never merge (the lock-preemption story stays visible). Width 560; type scale follows the page's 回显16px ruling (item label 16/600, meta + detail 14).

## Risks / Trade-offs

- [Long 临床诊断 note blows 255] → per-value 40-char cap + total truncation guard (Decision 2).
- [Unresolved operator names] → existing degraded path already returns null; the row shows a blank operator slot, never a dash or guess (no-data-no-display).
- [Historical rows carry no diff] → accepted; only new AMENDs diff (Non-Goals).

## Migration Plan

None — no schema change, no new endpoint. Deploy backend first (AMEND diff is additive), web consumes the unchanged read contract.

## Open Questions

None.
