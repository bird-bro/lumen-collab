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

- **Change name**: report-print-template
- **Problem to solve**:
US report printing was stripped out of the report-workbench proposal (2026-12-02 ruling: print tile entry only) and deferred to a dedicated print proposal, bundled with the editor font-size adjustment (2026-12-08 ruling). Hospitals need configurable report print styles (title, section layout, font sizes) - the EIS reference implements this via PDF form templates that are genuinely poor: a free-form drag-and-drop designer disconnected from output, an iText AcroForm path that clips long findings on a single page and cannot handle image counts beyond pre-made templates, and a production bookjs path whose user font preference is silently overridden by a hardcoded value. lumen must provide multi-page-safe, WYSIWYG report printing with both paper and archived-PDF outputs, without inheriting these defects.

<!-- AI: summarize the above into 1-2 sentences -->
- **In scope**:

- **Out of scope**:
<!-- AI: extract 'Out of scope' items from the scope section above -->

## Approved Behavior

<!-- AI: review and confirm these verification scenarios -->
- `specs/exam-report/spec.md`
5:### Requirement: Report Instance Lifecycle
22:#### Scenario: Entering the report page acquires the lock and starts the exam
31:#### Scenario: A second enter on a locked report is refused with owner identity
38:#### Scenario: Draft autosave persists content and returns over-range flags
46:#### Scenario: Submit signs the report and completes the order
53:#### Scenario: Abandon releases the lock back to the queue
61:### Requirement: Report Print Action and Archive
77:#### Scenario: First print flips a signed report to PRINTED
84:#### Scenario: Print on an unsigned report is refused
91:#### Scenario: Reprint appends a log row without changing status
97:#### Scenario: Print view reads without side effects
105:#### Scenario: Print log carries the archive reference
111:#### Scenario: Applied template id is recorded for print resolution
118:#### Scenario: Print resolution survives multi-item orders
- `specs/exam-setting/spec.md`
5:### Requirement: Print Template Columns
23:#### Scenario: Template config stores the full knob set
29:#### Scenario: One exam type binds to exactly one template
34:#### Scenario: Patient-strip fields hide, reorder, and re-row freely
42:### Requirement: Print Template Endpoints
53:#### Scenario: Template CRUD follows the setting endpoint conventions
60:#### Scenario: Binding replace keeps uniqueness
66:#### Scenario: Renderer asset is served for all outlets
72:### Requirement: Print Template Resolution and Default Fallback
84:#### Scenario: Report with an applied template resolves through its type
90:#### Scenario: Free-written report falls back to the default template
95:#### Scenario: Unbound type falls back to the default template
100:#### Scenario: Default switch is atomic
106:### Requirement: Print Template Menu and Perms Seed
113:#### Scenario: Seed anchors by perms, not titles
- `specs/report-print-pipeline/spec.md`
16:### Requirement: Single-Source Print Renderer
26:#### Scenario: Three outlets share one renderer asset
33:### Requirement: Three-Layer Pagination Model
42:#### Scenario: Multi-page content flows without overlap
49:#### Scenario: Page count in the footer reflects reality
55:### Requirement: First-Page Patient Strip and Condensed Continuation Header
70:#### Scenario: Continuation page shows the condensed identity line
77:#### Scenario: Condensed line off keeps headers plain
84:#### Scenario: Hidden fields, reorder, and user-designed rows render per config
90:### Requirement: Image Grid Auto Layout
100:#### Scenario: One image renders centered
105:#### Scenario: Two to four images divide evenly
110:#### Scenario: More than four images wrap by rows of four
116:### Requirement: Measure Table Inline Group Layout
125:#### Scenario: Two-group layout pairs entries per row
131:#### Scenario: Three-group layout renders twelve columns
137:#### Scenario: Column order is name, value, range, unit
143:#### Scenario: Over-range value prints red
148:### Requirement: Signature Strip as Page-Bottom Pendant
156:#### Scenario: Signature repeats on every page
161:#### Scenario: Signature strip off leaves footer alone
166:#### Scenario: Footer segments follow the ruled layout
172:### Requirement: Renderer Sidecar Contract and PDF Archive
182:#### Scenario: Print archives a PDF through the sidecar
188:#### Scenario: Sidecar absent degrades to paper-only
194:#### Scenario: Archived PDF reproduces the printed layout
- `specs/system-data/spec.md`
5:### Requirement: User Preference Storage
17:#### Scenario: Preference persists per user
24:#### Scenario: Unregistered key is rejected
29:#### Scenario: Out-of-ladder value is rejected
35:#### Scenario: Absent preference reads as default
- `specs/web-system-console/spec.md`
5:### Requirement: Print Template Settings Page
27:#### Scenario: Configurator edits mirror into the live preview
34:#### Scenario: Binding editor replaces with conflict feedback
41:#### Scenario: Default switch updates the list state
47:#### Scenario: Menu gate follows perms
- `specs/web-us-station/spec.md`
5:### Requirement: Report Print Tile and Print View
17:#### Scenario: Preview tile opens the print view without side effects
23:#### Scenario: Print tile records the print
30:#### Scenario: Tiles stay disabled before signing
35:### Requirement: Editor Font Size Preference
47:#### Scenario: Stepping up persists and re-renders
52:#### Scenario: Preference roams across workstations
57:#### Scenario: Ladder bounds hold
62:#### Scenario: Editor preference never leaks into print


## Design Constraints

- **Architecture/Decisions**:
### D1 — Renderer asset is a backend-served single source (vanilla JS, not React)
The layout (HTML shell + vanilla-JS layout script + one CSS) lives in backend static
resources and is served at `GET /api/v1/setting/print-templates/renderer`. All three
outlets consume it: management preview and print view render it in an iframe fed
config+data via postMessage; the PDF path injects the data payload into the shell.
- *Why not a React print component on the web side*: a second implementation of the
  same layout guarantees drift; the pipeline spec forbids it.
- *Why not a server-side template engine (FreeMarker/Thymeleaf)*: same drift problem in
  the other direction (server renders one HTML, browser preview renders another).
- *Why an iframe host page rather than importing the script into the SPA*: the renderer
  must be usable headless (no SPA, no fetch, no auth) for the PDF path; keeping it a
  standalone document makes the same artifact serve both worlds and isolates print CSS
- **Technical constraints**:
<!-- AI: fill from proposal Constraints -->

## Task Batches

<!-- AI: review task batching; adjust goals/inputs/outputs per batch -->
5:- [x] 1.1 TDD: Flyway migration for `rep_print_template` + `rep_print_template_type` (columns per exam-setting delta, unique type_id) — test asserts tables/columns/uniqueness exist after migrate; verify `./mvnw -pl lumen-system -am test -q`
6:- [x] 1.2 TDD: config normalizer service (version field, knob clamps, missing-knob defaults, unknown keys preserved) — unit tests for clamp/default/preserve behavior
7:- [x] 1.3 TDD: template CRUD endpoints `/api/v1/setting/print-templates/**` (envelope + `setting:printTemp:*` perms + soft delete unbinding) — AuthRoomInternalApiTests-style suite; verify with the lumen-system test suite
8:- [x] 1.4 TDD: exam-type binding full-replace (unique type_id over report-template directories, conflict identifies holding template; replace rejected on conflict) + default-template atomic switch (exactly one is_default) — service tests
9:- [x] 1.5 TDD: resolution chain (repTempId → writing template → directory → bound template; free-written repTempId null → default; unbound type → default; multi-item order single repTempId) — service tests covering all branches
10:- [x] 1.6 Renderer asset: static shell + vanilla-JS layout + CSS under backend resources implementing the pipeline layout contract (three layers, image grid, measure groups, condensed header, signature pendant, footer page counts); serve at `GET .../print-templates/renderer` — golden-sample test renders config+data fixture and asserts key layout markers (section order, pendant rows, grid cell counts); manual browser check of the A4 output
11:- [x] 1.7 Flyway seed: deterministic-id default US template (title 超声检查报告单, is_default) + 打印模板 menu rows under 报告配置 (perms anchor, role-1 grant + `setting:temp:list` carry-over) + `setting:printTemp:*` perms seed — seed tests assert rows and grants; verify menu renders in console
15:- [x] 2.1 TDD: Flyway migration for `system.user_pref` (unique user_id+pref_key) + registry-validated GET/PUT endpoints `/api/v1/system/user-prefs/{key}` (token-derived user; unknown key rejected; out-of-ladder value rejected; absent row reads null) — endpoint tests for all four scenarios in the system-data delta
19:- [x] 3.1 TDD: additive core entity `report_print_log` (department-schema landing) + Flyway migration in lumen-us — migration test asserts table in us schema
20:- [x] 3.2 TDD: print-view endpoint `GET /api/v1/us/reports/{orderId}/print-view` (resolved template config + full report print data incl. over-range flags and number_no-ordered images; COMPLETED/PRINTED only; no side effects) + repTempId recording on template apply/draft save — endpoint tests
21:- [x] 3.3 TDD: print action `POST /api/v1/us/reports/{orderId}/print` (guard unsigned refusal; COMPLETED→PRINTED + log row in one transaction; PRINTED reprint appends log row without status change; queues archive after commit) — endpoint tests incl. transactional assertions
22:- [x] 3.4 TDD: PDF assembly service (self-contained HTML: inject `window.__PRINT_DATA__` with config+report, images as data URIs) + Feign client to renderer sidecar (`org.birdbro.lumen.feign.render`, explicit FeignClients-array registration, Sentinel fallback = archive-unavailable) + archive persistence under print-pdf/yyyy/MM/dd/ + log-row archive_status update — stubbed-sidecar tests for success and unreachable-degradation paths
26:- [x] 4.1 docker compose entry for the headless-Chromium PDF renderer (HTML in → PDF out, timeout bound) + `pdf.render.url` config example in application-dev.yml.example — deliverable is the compose entry + config docs; smoke: `curl` the sidecar with a one-page HTML and receive a PDF
30:- [x] 5.1 API layer `src/api/print-template.ts` against the real backend (no mock layer)
31:- [x] 5.2 TDD: settings page under 报告配置 route (menu-gated by `setting:printTemp:list`): template list (ConsoleStationTable conventions), open configurator — jsdom tests for list render + gate behavior
32:- [x] 5.3 TDD: configurator form groups (基础/页眉页脚/各区显隐与字号+对齐+测量节表行内组数1-3/贴图, 患者条字段流子面板: 显隐/排序/⏎换行自定义行数) with live A4 MULTI-PAGE preview iframe fed by the renderer asset + postMessage (edits mirror before save; page i/N + continuation headers simulated) — jsdom test asserting preview data updates on knob change
33:- [x] 5.4 TDD: exam-type binding editor (report-template directory tree selector, full-replace save, conflict feedback keeps editor open) + default-template switch (list shows exactly one default) — jsdom tests
34:- [x] 5.5 Drawer/console rulings compliance pass (关钮右上/平铺单列/ConsoleFormHint 钉底/danger 无 tooltip/空值渲染空白) + `pnpm build` green
38:- [x] 6.1 TDD: print view route (fullscreen) rendering resolved template + report data through the renderer iframe; toolbar = 返回 + 打印 + (archived PDF exists → 下载 PDF); preview mode no side effects — jsdom tests for route render + iframe data handoff
39:- [x] 6.2 TDD: tile wiring on the report page (预览/打印 disabled before signing; 预览 opens print view without effects; 打印 opens print mode, on print executes POST /print then 已打印 chip per dict 1034) — jsdom tests for the three web-us-station scenarios
40:- [x] 6.3 TDD: findings/impression A−/A+ steppers (ladder 13/15/16/18, absent=14, bounds hold without writes, server pref save/load, editors only — paper/print untouched) — jsdom tests for the four editor-font scenarios
41:- [x] 6.4 `pnpm build` + full lumen-web vitest suite green; byte-baseline snapshots refreshed where ruled
45:- [x] 7.1 `/opsx:verify` three-layer verification (L1 build both stacks / L2 spec WHEN-THEN walk / L3 configured suites) and write verify.md
46:- [x] 7.2 Manual confirmation checklist for the user (real backend + real browser): configurator live preview, multi-page report print via browser dialog, archived PDF download, editor font roaming after re-login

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
