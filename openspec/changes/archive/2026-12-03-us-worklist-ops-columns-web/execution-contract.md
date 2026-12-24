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

- **Change name**: us-worklist-ops-columns-web
- **Problem to solve**:
Three 2026-12-02 user asks land together on the US station's two wide tables: ① the
`/us/worklist` ops column mirrors the RCP diagnose grammar (诊断/影像 visible, 申请单/
下载影像 collapsed); ② 检查类型/检查部位 columns before 检查项目 on BOTH pages; ③
申请医生+申请科室 merge into ONE two-line column. The backend change ships the
projection; the web renders it and restructures the ops column.

<!-- AI: summarize the above into 1-2 sentences -->
- **In scope**:

- **Out of scope**:
<!-- AI: extract 'Out of scope' items from the scope section above -->

## Approved Behavior

<!-- AI: review and confirm these verification scenarios -->
- `specs/web-us-station/spec.md`
5:### Requirement: Worklist Ops Column Actions
14:#### Scenario: The ops column renders the RCP trio
23:#### Scenario: Unbuilt image-domain actions hint instead of dead-ending
29:#### Scenario: 申请单 opens the read-only row-facts modal
36:### Requirement: Wide Table Type and Body Columns
44:#### Scenario: The columns ride the projection
53:### Requirement: Apply Doctor and Dept Merged Column
60:#### Scenario: The merged column renders both facts on two lines


## Design Constraints

- **Architecture/Decisions**:
- **D1 Ops icons (antd-icons-first)**: 诊断 → NEW `ACTION_ICONS` key `report` =
  `FileTextOutlined` (the RCP report-doc mirror — user ruling; the `enter` key stays for
  any other consumer); 影像 → `EyeOutlined` at the call site; 更多 → `EllipsisOutlined`;
  申请单 → `FileTextOutlined` (same doc glyph — different surface, tooltip disambiguates,
  RCP's own grammar reuses one glyph family); 下载影像 → `DownloadOutlined`. The
  `report` key lands in the shared map only if another consumer needs it; the worklist
  composes its ops with explicit icons either way.
- **D2 Popover + modal**: the 更多 Popover = click trigger (the house popover idiom —
  RCP's hover is NOT ported), content = the two icon actions stacked (申请单 top, 下载
 影像 bottom, RCP order), each a tooltip'd icon button. The 申请单 modal = AntD Modal,
  read-only fact rows (the 回显 16px fact-chip idiom — labels + values, no disabled
  inputs), close-only footer.
- **Technical constraints**:
<!-- AI: fill from proposal Constraints -->

## Task Batches

<!-- AI: review task batching; adjust goals/inputs/outputs per batch -->
9:- [x] 1.1 RED: worklist DEFAULT_ORDER/type-body/merge assertions — the new order
12:- [x] 1.2 GREEN: `WORKLIST_COLUMNS` surgery + `wideCellStyle`/`wideCellContent` mappings
15:- [x] 1.3 RED→GREEN: the SAME surgery on `us/registration/index.tsx` (WIDE_COLUMNS +
18:- [x] 1.4 `UsOrderView` types += `examType?: string | null` / `examBody?: string | null`
23:- [x] 2.1 RED: the ops trio — 诊断 renders the report-doc glyph (aria 诊断), 影像
26:- [x] 2.2 GREEN: the ops cell markup — three glyphs, `EllipsisOutlined` popover
29:- [x] 2.3 RED→GREEN: click semantics — 影像/下载影像 `message.info` hints (no
35:- [x] 3.1 The two page suites green + `pnpm build` type-clean; log to file, report counts
36:- [x] 3.2 Real-backend pass: both pages render the type/body/merged columns from the
38:- [x] 3.3 `/opsx:verify` → verify.md (both changes PASS before the batch archive)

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
