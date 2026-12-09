# Tasks

## 1. Setting domain: print template storage + endpoints (backend)

- [x] 1.1 TDD: Flyway migration for `rep_print_template` + `rep_print_template_type` (columns per exam-setting delta, unique type_id) — test asserts tables/columns/uniqueness exist after migrate; verify `./mvnw -pl lumen-system -am test -q`
- [x] 1.2 TDD: config normalizer service (version field, knob clamps, missing-knob defaults, unknown keys preserved) — unit tests for clamp/default/preserve behavior
- [x] 1.3 TDD: template CRUD endpoints `/api/v1/setting/print-templates/**` (envelope + `setting:printTemp:*` perms + soft delete unbinding) — AuthRoomInternalApiTests-style suite; verify with the lumen-system test suite
- [x] 1.4 TDD: exam-type binding full-replace (unique type_id over report-template directories, conflict identifies holding template; replace rejected on conflict) + default-template atomic switch (exactly one is_default) — service tests
- [x] 1.5 TDD: resolution chain (repTempId → writing template → directory → bound template; free-written repTempId null → default; unbound type → default; multi-item order single repTempId) — service tests covering all branches
- [x] 1.6 Renderer asset: static shell + vanilla-JS layout + CSS under backend resources implementing the pipeline layout contract (three layers, image grid, measure groups, condensed header, signature pendant, footer page counts); serve at `GET .../print-templates/renderer` — golden-sample test renders config+data fixture and asserts key layout markers (section order, pendant rows, grid cell counts); manual browser check of the A4 output
- [x] 1.7 Flyway seed: deterministic-id default US template (title 超声检查报告单, is_default) + 打印模板 menu rows under 报告配置 (perms anchor, role-1 grant + `setting:temp:list` carry-over) + `setting:printTemp:*` perms seed — seed tests assert rows and grants; verify menu renders in console

## 2. System domain: user preference store (backend)

- [x] 2.1 TDD: Flyway migration for `system.user_pref` (unique user_id+pref_key) + registry-validated GET/PUT endpoints `/api/v1/system/user-prefs/{key}` (token-derived user; unknown key rejected; out-of-ladder value rejected; absent row reads null) — endpoint tests for all four scenarios in the system-data delta

## 3. Report domain: print action, log, archive (backend)

- [x] 3.1 TDD: additive core entity `report_print_log` (department-schema landing) + Flyway migration in lumen-us — migration test asserts table in us schema
- [x] 3.2 TDD: print-view endpoint `GET /api/v1/us/reports/{orderId}/print-view` (resolved template config + full report print data incl. over-range flags and number_no-ordered images; COMPLETED/PRINTED only; no side effects) + repTempId recording on template apply/draft save — endpoint tests
- [x] 3.3 TDD: print action `POST /api/v1/us/reports/{orderId}/print` (guard unsigned refusal; COMPLETED→PRINTED + log row in one transaction; PRINTED reprint appends log row without status change; queues archive after commit) — endpoint tests incl. transactional assertions
- [x] 3.4 TDD: PDF assembly service (self-contained HTML: inject `window.__PRINT_DATA__` with config+report, images as data URIs) + Feign client to renderer sidecar (`org.birdbro.lumen.feign.render`, explicit FeignClients-array registration, Sentinel fallback = archive-unavailable) + archive persistence under print-pdf/yyyy/MM/dd/ + log-row archive_status update — stubbed-sidecar tests for success and unreachable-degradation paths

## 4. Renderer sidecar infrastructure (docker)

- [x] 4.1 docker compose entry for the headless-Chromium PDF renderer (HTML in → PDF out, timeout bound) + `pdf.render.url` config example in application-dev.yml.example — deliverable is the compose entry + config docs; smoke: `curl` the sidecar with a one-page HTML and receive a PDF

## 5. Web: management page (frontend)

- [x] 5.1 API layer `src/api/print-template.ts` against the real backend (no mock layer)
- [x] 5.2 TDD: settings page under 报告配置 route (menu-gated by `setting:printTemp:list`): template list (ConsoleStationTable conventions), open configurator — jsdom tests for list render + gate behavior
- [x] 5.3 TDD: configurator form groups (基础/页眉页脚/各区显隐与字号+对齐+测量节表行内组数1-3/贴图, 患者条字段流子面板: 显隐/排序/⏎换行自定义行数) with live A4 MULTI-PAGE preview iframe fed by the renderer asset + postMessage (edits mirror before save; page i/N + continuation headers simulated) — jsdom test asserting preview data updates on knob change
- [x] 5.4 TDD: exam-type binding editor (report-template directory tree selector, full-replace save, conflict feedback keeps editor open) + default-template switch (list shows exactly one default) — jsdom tests
- [x] 5.5 Drawer/console rulings compliance pass (关钮右上/平铺单列/ConsoleFormHint 钉底/danger 无 tooltip/空值渲染空白) + `pnpm build` green

## 6. Web: print view + tiles + editor font (frontend)

- [x] 6.1 TDD: print view route (fullscreen) rendering resolved template + report data through the renderer iframe; toolbar = 返回 + 打印 + (archived PDF exists → 下载 PDF); preview mode no side effects — jsdom tests for route render + iframe data handoff
- [x] 6.2 TDD: tile wiring on the report page (预览/打印 disabled before signing; 预览 opens print view without effects; 打印 opens print mode, on print executes POST /print then 已打印 chip per dict 1034) — jsdom tests for the three web-us-station scenarios
- [x] 6.3 TDD: findings/impression A−/A+ steppers (ladder 13/15/16/18, absent=14, bounds hold without writes, server pref save/load, editors only — paper/print untouched) — jsdom tests for the four editor-font scenarios
- [x] 6.4 `pnpm build` + full lumen-web vitest suite green; byte-baseline snapshots refreshed where ruled

## 7. Verification

- [x] 7.1 `/opsx:verify` three-layer verification (L1 build both stacks / L2 spec WHEN-THEN walk / L3 configured suites) and write verify.md
- [x] 7.2 Manual confirmation checklist for the user (real backend + real browser): configurator live preview, multi-page report print via browser dialog, archived PDF download, editor font roaming after re-login
