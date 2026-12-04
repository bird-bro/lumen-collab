# Verification: us-report-workflow-web

- **Change**: us-report-workflow-web
- **Schema in use**: spec delta `web-us-station` (10 ADDED Requirements)
- **Verify date**: 2026-12-04
- **Stack**: lumen-web (React 18 + TS + AntD 5 + Vitest, no mock layer)
- **Backend dependency**: us-report-workflow-sev (archived 2026-12-03, verify PASS — exam-report capability)

## Layer 1: Build (L1)

| Check | Command | Result |
|:--|:--|:--|
| Type check (strict) | `pnpm tsc --noEmit` | PASS — 0 TS errors |
| Production build | `pnpm build` | PASS — `✓ built in 2.29s`; the report page emits its own lazy chunk (`dist/assets/pages/us/index-*.js`); the >500kB index warning is pre-existing (the vendor bundle), not introduced here |
| Route registration | `/us/report/:orderId` in `src/router.tsx` (lazy `@/pages/us/report`) | PASS — menu-path resolution and the registration/worklist routes unchanged |

## Layer 2: Spec Alignment (L2) — 10/10 Requirements

| Requirement | Evidence |
|:--|:--|
| Diagnosis Page Shell | `pages/us/report/index.tsx` — the four-column locked-viewport shell (queue rail / paper / template+image panels / far-right icon rail); no page-level scroll, columns absorb scroll (`minHeight:0` + inner overflow) |
| Diagnosis Queue Rail | `shared/QueueOrderCard.tsx` + `shared/QueueRail.tsx` consumption — the station card anatomy with the 1032 report-status chips (the `REPORT_STATUS_BRIDGES`/`reportStatusChipIndex` seam from `utils/dict-items`), the 呼叫 placeholder (`call` verb, additive to ConsoleAction), the 我·锁定 band badge, the room dropdown (Station Room Directory) |
| Report Paper Three-Block Writing | content-driven: measure sections as standalone paragraphs (bare name leads, no 节 N, no add/delete controls), 影像学所见 textarea (260px min), 影像学意见 (160px min); the section structure is template-owned, never mutated on the writing surface |
| Measure Input Control | AntD `InputNumber` with the template unit as a read-only `suffix`, the hover-reveal stepper chrome (AntD default), the auto-fill `repeat(auto-fill, minmax(300px, 1fr))` grid (two columns at paper width), over-range red wrapper driven by the draft envelope flags (the page never computes the verdict) |
| Capture Float Window | `CaptureFloatWindow.tsx` — draggable (pointer events), 600×480 maximize, localStorage-persisted window box + shortcut key (default F7), document-level keydown with a debounced canvas-grab PNG upload into the staging pool; minimize → hanging chip → restore; the window seam (`__usCaptureStream`) covers jsdom |
| Staging Pool and Paste Ordering | `ImagePanel.tsx` — 报告贴图 / 采图临时池 groups; double-click or ＋ to paste (idempotent per capture file), unpin returns to the pool, HTML5 drag-reorder persists the batch `images/order` PUT (one list state shared conceptually with the paper strip) |
| Template Aggregation | `TemplatePanel.tsx` — the US modality tree (folder/leaf icons, keyword filter), a Modal confirm before every apply (the overwrite guard), the fail-closed skeleton endpoint rebuilding sections with empty values and backfilling fixed findings/impression; a failed Feign read degrades to an empty tree |
| History Compare Side Rail | `HistorySideRail.tsx` — 历史检查 (by patUid) / 同名检查 (by name) leftward popovers with row checks → 对比（n） → a 960px Drawer rendering read-only content + images side by side (lock-free detail reads); 多人对比/操作记录 are placeholder rails (the latter opens a timeline placeholder modal) |
| Action Bar and Autosave | the paper-top bar: 退出 leftmost, 危急值 toggle (danger red), COMPLETED-gated 打印 entry, manual 保存草稿, 完成报告 (提交即签), 放弃; the 5s debounced autosave covers measure/findings/impression changes, paints the green saved indicator, writes the draft envelope flags back to the red controls; the lock-conflict mask (A0440) renders exit-only over the whole workbench |
| (no extra requirement — the delta's 10th Requirement is Action Bar and Autosave) | — |

## Layer 3: Tests (L3)

| Suite | Count | Notes |
|:--|--:|:--|
| `src/test/us-report-page.test.tsx` (new) | 19 | the page's full slot contract: shell anchors, frosted lock mask, three-block surface, InputNumber controls + over-range, patient strip order, fake-timer autosave + envelope writeback, capture window open/F7/minimize, two-stage image panel (paste/unpin/drag-reorder), template apply confirm, history popover + compare drawer, action bar matrix, critical toggle, operation log |
| `src/test/us-rail-card-baseline.test.tsx` (task 1.1) | 2 | the byte baseline — four-variant `us-ocard` outerHTML snapshot + the shell aria-anchor set; stayed green UNCHANGED through the shared-component extraction (the byte-faithful equivalence proof) |
| `src/test/us-registration-page.test.tsx` (pre-existing) | 121 | the registration desk's full suite — green after `QueueOrderCard`/`QueueRail` extraction (no behavior change, DOM byte-identical) |
| `src/test/us-worklist-page.test.tsx` (pre-existing) | 13 | the worklist's 1032 chip idiom — green (the report page mirrors it, does not modify it) |
| **Full repo (`pnpm test`)** | **682/682** | 41 test files, 0 failures |

### Test-seam lessons recorded in the suite

- The dict transport is `fetchDictItemsMap` (one map fetch) — per-catalId `fetchDictItemsById` was a fiction; dict stub codes must match fixture values (`resolveDictLabel`'s raw-code fallback otherwise pins numeric codes into snapshots).
- Fake timers freeze the microtask queue: the fake clock covers ONLY the debounce window; save-promise settlement needs real timers (`vi.useRealTimers()` before the assertion).
- AntD `InputNumber` swallows its `className` onto the inner input — the red wrapper rides an outer span.
- AntD Select mirrors its aria-label onto an inner input (duplicate-label assertions use `findAllByLabelText`).
- AntD Popover mounts its layer lazily on click (the jsdom overlay gotcha — the us-worklist `fireEvent` idiom) and split-span text needs function matchers with className typeof guards (SVG nodes expose `SVGAnimatedString`).
- jsdom lacks `DataTransfer`, `mediaDevices`, and `setPointerCapture` — minimal mocks / optional chains / the window stream seam cover all three.

## Known follow-ups (explicitly out of scope, recorded for later proposals)

- **Print preview / print mechanism** — the print tile is an entry only; the layout + mechanism belong to the separate print proposal (per the prototype's removed 叁 section).
- **多人对比** — a placeholder rail icon until a multi-report compare need is specified.
- **操作记录 timeline content** — the modal shell exists; the audit-feed data source is a future proposal.
- **叫号 (the 呼叫 placeholder)** — the queue card's 呼叫 action is inert until the kernel 叫号域 lands (its icon is the additive `call` ConsoleAction verb).
- **Video recording** — retired in the prototype round (v2); not implemented.

## Overall: PASS

L1 build green, L2 all 10 delta Requirements trace to implementation + tests, L3 682/682 green across the full repository with the byte-faithful rail extraction proven by an unchanged baseline snapshot.
