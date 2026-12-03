# Tasks

## 1. The shared component
- [x] 1.1 `console-shell.tsx` additive: `ConsoleStationTable` + `ConsoleStationColumn` (the station grammar generalized — sticky head / hover fill / fixed widths / pinned first + ops / selected-row rule / onRow / plain empty row / Spin loading); `ConsoleTable` stays byte-identical.
- [x] 1.2 `console-shell.test.tsx`: the component's chrome probes (sticky head backdrop, hover injection, width+minWidth pins, ops header refresh, selected-row rule, empty row).

## 2. Batch 1 — logs / users / roles
- [x] 2.1 `logs`: the read-only audit list rides the station grammar (the centered stamp families at the default font; the 1820-wide set gets comfortable fixed widths; the em-dash fillers retire).
- [x] 2.2 `users`: the actions list converts (perm-gated verbs verbatim; the station families; the '—' fillers retire per 没有数据不要显示).
- [x] 2.3 `roles`: the actions list converts (备注 gains its fixed width + span cap; the '—' fillers retire).
- [x] 2.4 The three pages' tests flip the console-table DOM probes to the station probes.

## 3. Batch 2 — the remaining flat pages
- [x] 3.1 deps / device / room / number-rule / exam-method / exam-slot / exam-item / rep-template (the mechanical swap) + their tests; the component's align grows 'right' for the money columns (headers still center ALWAYS — the 2026-11-30 ruling supersedes the money-header right); the slot/number-rule mono cells keep the ids-row exception; the 未绑定/全局/不带 notes STAY (semantic states, not fillers).

## 4. Batch 3 — master-detail / tree
- [x] 4.1a dicts + orgs migrate (the station selected rule replaces the OPS hairline chrome on dicts; the component's `width` grows optional for fill columns — dicts' 目录 rides the fixed-layout distribution); the tree idiom DESIGN for exam-body + menus goes to the user before 4.2.
- [ ] 4.1b Tree design approval → implement the hand-rolled expand/indent idiom (exam-body + menus).
- [ ] 4.2 Migrate dicts / orgs / exam-body / menus after the tree design; retire ConsoleTable when every consumer is off it (a separate cleanup pass).

## 5. Verify
- [x] 5.1 Batch 1: full web regression 661/661 (exit 0) + tsc clean; one transient room-page red was a single-run green flake (load jitter, page untouched).
- [x] 5.3 Batch 2: the seven page suites 144/144; full regression 661/661 (two transient registration reds were single-run-green flakes — the birthdate suite passes alone); tsc clean.
- [ ] 5.2 User visual confirm per batch → archive: hand-sync `web-system-console` prose, path-isolated commit.
