# Proposal — us-worklist-ops-columns-web

> Coordination parent: `openspec/coordination/us-worklist-ops-columns.md` (change 2 of 2,
> web). Builds on `us-order-type-body-projection` — the columns consume the REAL
> projected row fields (`examType`/`examBody`), never a frontend catalog join
> (no mock layer). Implement AFTER the backend change is user-verified.

## Why

Three 2026-12-02 user asks land together on the US station's two wide tables: ① the
`/us/worklist` ops column mirrors the RCP diagnose grammar (诊断/影像 visible, 申请单/
下载影像 collapsed); ② 检查类型/检查部位 columns before 检查项目 on BOTH pages; ③
申请医生+申请科室 merge into ONE two-line column. The backend change ships the
projection; the web renders it and restructures the ops column.

## What Changes

- **Worklist ops column (RCP grammar)**: three glyphs — 诊断 (FileTextOutlined, the RCP
  report-doc mirror; supersedes the enter arrow for this verb), 影像 (EyeOutlined),
  更多 (EllipsisOutlined) opening a click Popover hosting the collapsed 申请单
  (FileTextOutlined) + 下载影像 (DownloadOutlined), each icon+tooltip (ConsoleAction
  chrome). ops width 76 → 120.
- **Click semantics**: 诊断 = the existing `/us/diagnosis?orderId=` navigation; 影像 and
  下载影像 = `message.info` hints (影像调阅/下载将在影像集成提案落地后开放 — the user-ruled
  render+hint override of the dead-button default for THESE verbs); 申请单 = a READ-ONLY
  modal built from the row facts (申请科室/申请医生/申请时间 + patient identity + 检查项目
  + 检查号 + 检查室/检查时间 + 临床诊断).
- **Type/body columns (BOTH pages)**: 检查类型 (100, the centered family) → 检查部位
  (120, left, secondary ink) after 检查时间, before 检查项目 — rendering
  `row.examType`/`row.examBody` verbatim (the backend-joined 「、」 aggregates; null →
  blank cell, no filler). The RCP column order (user ask verbatim).
- **申请医生/科室 merge (BOTH pages)**: the two columns retire into ONE 「申请医生/科室」
  (160) — the 就诊卡号/住院号 merged-column grammar: L1 申请医生 (default ink,
  ellipsis+title), L2 申请科室 (16px tertiary). Row tail: 申请时间(200) → 申请医生/科室(160).
- **Column-pref keys bump** (default-order-change rule): `us-registration.columns.v2` →
  `v3`; `us-worklist.columns.v1` → `v2`. The settings popovers gain the new keys
  automatically (derived from the column defs).

No API client change beyond consuming the two new view fields (the projection change's
contract). BREAKING: none.

## Capabilities

### New Capabilities

(none)

### Modified Capabilities

- `web-us-station` — the Worklist Page requirement's ops column refines to the RCP
  grammar (new ADDED requirement owning the actions + click semantics); new ADDED
  requirements own the type/body columns, the apply merge, and the 申请单 modal across
  the station's wide tables.

## Impact

- `lumen-web/src/pages/us/worklist/index.tsx`: ops column markup + popover + modal +
  WORKLIST_COLUMNS surgery + key bump; `us-registration/index.tsx`: WIDE_COLUMNS surgery
  + key bump (shared cell-grammar mirrors stay mirrored).
- `lumen-web/src/api/us-orders.ts`: `UsOrderView` += `examType`/`examBody` (types only).
- Tests: `us-worklist-page.test.tsx`, `us-registration-page.test.tsx` (ops assertions,
  DEFAULT_ORDER/stored-seed relative-order assertions, column-key bumps).
- The registration ops column stays untouched (one 修改登记单 action, width 76).
