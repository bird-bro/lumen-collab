# Brief — Batch W2: worklist ops column RCP grammar (tasks 2.1–2.3)

Change: `us-worklist-ops-columns-web` (design D1–D3; coordination AD-5/AD-6). Depends on
Batch W1 (DONE — same file, sequential). The RCP reference:
`/Users/birdbro/work/01-JF/00-gitlab/RCP/rcp_web/src/views/diagnose/index.vue` lines
263–299 (`common-operator-wrap` = two visible icon buttons + a More popover hosting the
collapsed actions; each `el-tooltip` + icon button).

## Tasks (TDD per task)

- 2.1 RED: `src/test/us-worklist-page.test.tsx` — the ops trio assertions: each row
  carries 诊断 / 影像 / 更多 icon-only tooltip'd buttons (aria-labels); clicking 更多
  opens the popover listing 申请单 + 下载影像 (RCP order — 申请单 first); 诊断 renders
  the report-document glyph (`anticon-file-text`, NOT the arrow `anticon-arrow-right`).
- 2.2 GREEN: `src/pages/us/worklist/index.tsx` —
  ① `ACTION_ICONS` (in `src/pages/system/console-shell.tsx`, ~line 207) gains FOUR
  additive keys (the invariant: new verbs declare explicitly — `enter` was added the
  same way; each key javadoc cites the ruling):
  `report: FileTextOutlined` (诊断 — the RCP report-doc mirror, user ruling 2026-12-02
  superseding the enter arrow for THIS verb), `image: EyeOutlined` (影像),
  `more: EllipsisOutlined` (更多), `applyForm: FileTextOutlined` (申请单 — same doc
  glyph as report, tooltip disambiguates, RCP's own grammar reuses the family),
  `download: DownloadOutlined` (下载影像).
  ② The ops cell (~line 1618) becomes the RCP trio: `<ConsoleAction label="诊断"
  icon="report" onClick={navigate...}/>`, `<ConsoleAction label="影像" icon="image"
  onClick={hint}/>`, and the 更多 trigger = `<Popover trigger="click"
  placement="bottomRight">` wrapping `<ConsoleAction label="更多" icon="more"/>` whose
  content stacks `<ConsoleAction label="申请单" icon="applyForm" onClick={openModal}/>`
  + `<ConsoleAction label="下载影像" icon="download" onClick={hint}/>` (each still
  tooltip'd — ConsoleAction's chrome). ③ The ops th width 76 → 120 (BOTH `width` and
  `minWidth`; the sticky shadow + hover `!important` overrides ride unchanged).
- 2.3 RED→GREEN: the click semantics —
  ① 影像 → `message.info('影像调阅将在影像集成提案落地后开放')`; 下载影像 →
  `message.info('影像下载将在影像集成提案落地后开放')` (mock antd `message` in tests;
  no navigation, no list mutation); ② 申请单 opens the READ-ONLY modal (below); ③ the
  existing 诊断 navigate test keeps passing unchanged.

## The 申请单 modal (new leaf component INSIDE the worklist page module — no shared
## extraction, one consumer today)

State: `{ applyModalRow: UsOrderView | null }` (null = closed). Content = a read-only
fact display built ONLY from the row: header 检查申请单 + the facts — 患者姓名/性别·年龄,
就诊卡号, 检查号(accessionNo), 检查项目 (the item names joined 、), 检查室(roomName),
检查时间 (bookingTime || createTime), 临床诊断(note), 申请科室(applyDept),
申请医生(applyDoctor), 申请时间(applyTime). Absent values render blank (never a dash
filler). Footer = close-only. Style: the house 16px fact idiom (label tertiary small,
value default ink 16px), a simple two-column stack — no disabled inputs (the 回显 ruling
bans them). AntD `<Modal>` with `open={!!applyModalRow}` + `onCancel`/`footer` close.

## Test notes

- The existing navigate test (~line 336) asserts `getAllByLabelText('诊断')` length 2 —
  it survives unchanged; ADD glyph-class assertions for `anticon-file-text`.
- The Popover content mounts on click (jsdom: `fireEvent.click` the 更多 button, then
  `await screen.findByLabelText('申请单')` — overlay assertion gotchas live in the
  vitest-jsdom memory: overlays need the click + waitFor, never querySelector-before-mount).
- message.info: `vi.mock('antd', ...)` care — the page imports many antd components;
  prefer `vi.spyOn` on the message module IF the idiom exists in the suite, else mock
  `antd`'s `message` namespace narrowly (check how existing suites stub message).
- Run: `cd /Users/birdbro/work/02-birdBro/00-github/lumenCollab/lumen-web && npx vitest
  run src/test/us-worklist-page.test.tsx > /tmp/w2-tests.log 2>&1` — report exit +
  counts.

## House rules

- NO changes outside: `worklist/index.tsx`, `console-shell.tsx` (ACTION_ICONS map only),
  `us-worklist-page.test.tsx`. The registration page is untouched in this batch.
- English comments; cite the 2026-12-02 user rulings verbatim (Chinese fragments like
  the file's existing style) where the established comment idiom does.
- Commit ONE commit: `feat(web): the worklist ops column mirrors the RCP diagnose grammar`
  (English; no attribution line).

## Report

Write ≤80 lines to `openspec/sdd/reports/us-ops-web-w2.report.md` (what / TDD evidence
RED+GREEN / files changed / self-review / issues), then reply Status
(DONE | DONE_WITH_CONCERNS | BLOCKED | NEEDS_CONTEXT) + one-line summary + report path.
