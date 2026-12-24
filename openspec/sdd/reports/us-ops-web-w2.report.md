# Batch W2 Report — worklist ops column RCP grammar (us-worklist-ops-columns-web, tasks 2.1–2.3)

Commit: `f31a709` `feat(web): the worklist ops column mirrors the RCP diagnose grammar`

## What was implemented

- **2.1 (RED tests, `src/test/us-worklist-page.test.tsx`)**: the ops-trio assertions —
  every row carries 诊断/影像/更多 icon-only tooltip'd buttons (aria-labels, 2 rows →
  length 2 each); clicking 更多 mounts the Popover listing 申请单 + 下载影像 in the
  RCP order (asserted via `compareDocumentPosition` … DOCUMENT_POSITION_FOLLOWING);
  诊断 renders `anticon-file-text` and NOT `anticon-arrow-right`; ops th
  width/minWidth both 120px. The existing navigate test gained the file-text glyph
  assertion and survives unchanged otherwise (still length 2, still navigates,
  still no refetch).
- **2.2 (GREEN, `src/pages/us/worklist/index.tsx` + `src/pages/system/console-shell.tsx`)**:
  ACTION_ICONS gains the five additive keys with ruling-citing javadocs (`report:
  FileTextOutlined`, `image: EyeOutlined`, `more: EllipsisOutlined`,
  `applyForm: FileTextOutlined`, `download: DownloadOutlined`; `enter` untouched).
  The ops cell is now the RCP common-operator-wrap trio: two visible
  `<ConsoleAction>` (诊断→navigate /us/diagnosis?orderId=…; 影像→hint) + a
  `<Popover trigger="click" placement="bottomRight">` on 更多 whose content stacks
  申请单 (opens the modal) + 下载影像 (hint), each riding ConsoleAction's tooltip
  chrome. Ops th 76 → 120 (BOTH width and minWidth; sticky shadow + hover
  `!important` overrides untouched).
- **2.3 (RED→GREEN, click semantics)**: 影像 → `messageApi.info('影像调阅将在影像
  集成提案落地后开放')`; 下载影像 → `messageApi.info('影像下载将在影像集成提案落
  地后开放')` (no navigation, no refetch — pinned); 申请单 opens the read-only
  modal; the 诊断 navigate test keeps passing.
- **The 申请单 modal**: new module-scope leaf `WorklistApplyModal` INSIDE
  `worklist/index.tsx` (no shared extraction). State `applyModalRow:
  UsOrderView | null`; header 检查申请单; facts = 患者姓名 / 性别·年龄 (the patient
  cell's dict resolveDictLabel join) / 就诊卡号 / 检查号 / 检查项目 (names joined 、) /
  检查室 / 检查时间 (bookingTime || createTime, the examTime cell's read) / 临床诊断 /
  申请科室 / 申请医生 / 申请时间; absent values render BLANK (modal-local `stamp`
  helper — formatStamp's em-dash filler never enters a fact sheet); 16px fact idiom
  (12px tertiary label, 16px default-ink value) in a two-column grid; footer
  close-ONLY (pinned: exactly one button).

## TDD evidence

- Baseline (pre-change): `npx vitest run src/test/us-worklist-page.test.tsx` → exit 0,
  **22 passed** (/tmp/w2-baseline.log).
- RED: same command → exit 1, **5 failed | 21 passed (26)** (/tmp/w2-red2.log), failing
  for the right reasons: `expected null to be truthy` (file-text glyph), `Unable to
  find a label with the text of: 影像` ×2, `Unable to find a label with the text of:
  更多` ×2. (First RED run had a fixture bug of mine — both override rows named 张三;
  fixture fixed before GREEN, no implementation was written until RED was clean.)
- GREEN: same command → exit 0, **26 passed (26)** (/tmp/w2-green2.log).
- Related suites (console-shell.tsx changed): `npx vitest run src/test/console-shell.test.tsx
  src/test/ops-icons.test.tsx` → exit 0, **16 passed** (/tmp/w2-related.log).
- `npx tsc --noEmit` → exit 0.

## Files changed (exactly three)

- `lumen-web/src/pages/us/worklist/index.tsx` — applyModalRow state, ops trio, th
  120, WorklistApplyModal leaf, stale comment block rewritten (ONE-action → trio).
- `lumen-web/src/pages/system/console-shell.tsx` — icon imports + the five
  additive ACTION_ICONS keys (map ONLY; no other edit to the file).
- `lumen-web/src/test/us-worklist-page.test.tsx` — navigate-test glyph line + 4 new
  tests (trio/glyph/width/popover-order; message hints; modal facts+footer; modal
  blanks).

## Notes / justified deviations

- Brief says "FOUR additive keys" but then lists FIVE with components — implemented
  all five as listed (the list is authoritative; report/applyForm share the
  FileTextOutlined glyph).
- `<ConsoleAction label="更多" icon="more"/>` carries a no-op `onClick={() => {}}`:
  ConsoleAction's `onClick` is a required prop and console-shell.tsx edits are
  scoped to the ACTION_ICONS map per the brief's house rules.
- message asserted via `vi.spyOn(message, 'useMessage').mockReturnValue([...])`
  with try/finally restore — the narrow seam the brief prefers; no full-antd mock.
  The page's established idiom is `messageApi` from the hook, so the info calls
  ride `messageApi.info` (same antd message surface).
- Two GREEN-round test expectation fixes: antd's default two-CJK-char button
  auto-space (textContent `关 闭` — normalized before matching) and the blank-test
  row's createTime (fixture row 12 is 16:30, not 15:00).
- The trio test asserts MORE buttons exist before opening the popover; all
  overlay assertions follow the jsdom gotchas (fireEvent.click → findByLabelText).

## Self-review

- Completeness: trio + popover order + widths + modal facts/anchor/blank rules +
  close-only footer + both hints + navigate regression — all test-pinned. PASS
- Quality: additive keys only; no registration-page change; modal is a leaf in the
  page module; no dead verbs added (the 打印/解锁/呼叫 prohibition test still passes).
  PASS
- Discipline: git status shows exactly the three files. PASS
- Issues/concerns: none blocking. The popover uses plain inline styles (no CSS-class
  hook) since CSS file edits are outside this batch's three-file scope.

## Logs

/tmp/w2-baseline.log · /tmp/w2-red.log (superseded) · /tmp/w2-red2.log (authoritative
RED) · /tmp/w2-green.log · /tmp/w2-green2.log (authoritative GREEN) ·
/tmp/w2-related.log · /tmp/w2-tsc.log
