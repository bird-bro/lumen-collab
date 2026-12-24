# Proposal

## Why

US report printing was stripped out of the report-workbench proposal (2026-12-02 ruling: print tile entry only) and deferred to a dedicated print proposal, bundled with the editor font-size adjustment (2026-12-08 ruling). Hospitals need configurable report print styles (title, section layout, font sizes) - the EIS reference implements this via PDF form templates that are genuinely poor: a free-form drag-and-drop designer disconnected from output, an iText AcroForm path that clips long findings on a single page and cannot handle image counts beyond pre-made templates, and a production bookjs path whose user font preference is silently overridden by a hardcoded value. lumen must provide multi-page-safe, WYSIWYG report printing with both paper and archived-PDF outputs, without inheriting these defects.

## What Changes

- **Print template model** (system setting domain, sibling of report templates): structured jsonb config over a FIXED print-paper skeleton (no free-form canvas) - header block, patient strip, image area, measure tables, findings/impression, critical-value mark, signature strip, page footer; per-template knobs: title text, page margins, per-section visibility and font sizes, measure-table inline group count (1/2), image layout (auto: 1 centered, 2-4 per row evenly split, max 4/row), continuation header on/off, signature-repeat on/off, footer note.
- **Exam-type binding + default fallback**: templates bind to exam types - the report-template directory tree (腹部/心脏/产科/...; one template per type); a report resolves its type through the applied writing-template id (repTempId, recorded on the instance at template apply), free-written reports and unbound types fall back to the default template; a seeded built-in US default template ships via Flyway.
- **Print pipeline**: one shared print-page renderer (static HTML shell + vanilla JS layout script + one CSS) consumed by three outlets - management-page live preview, browser paper printing, and server-side PDF assembly. PDF archive renders through a headless-Chromium renderer sidecar (docker compose), stored under the upload tree and logged per print; pipeline degrades gracefully (paper printing works without the sidecar).
- **Print action on the report lifecycle**: report page print tile (enabled at COMPLETED) opens the print view; executing a print records a print log, flips the instance to PRINTED, and queues PDF archive generation.
- **Editor font-size preference**: A−/A+ stepping on the findings/impression editors (ladder 13/15/16/18 px), stored as a server-side per-user preference (new generic user-pref storage in the system domain) so the preference roams across shared workstations; print font size comes from the print template only (decoupled from editor preference - EIS conflation avoided).
- **Management page**: 设置 → 报告配置 → 打印模板 (form configurator + live A4 preview; NOT a drag-and-drop designer).

## Capabilities

### New Capabilities

- `report-print-pipeline`: the department-agnostic print execution pipeline - the shared renderer asset contract (single source for preview/paper/PDF), the three-layer pagination model (repeating header / flowing body / repeating signature+footer, no overlap or clipping), image-grid and measure-table layout rules, the print action surface (log + PRINTED transition + queued PDF), the renderer-sidecar contract, archive storage, and degradation when the sidecar is absent.

### Modified Capabilities

- `exam-setting`: new print-template storage (columns + jsonb config incl. per-section alignment knobs), exam-type (report-template directory) binding with default fallback, management endpoints, and the seeded default template.
- `exam-report`: print action on the report instance lifecycle (PRINTED transition from COMPLETED, print log record, archived-PDF reference) and recording the applied writing-template id (repTempId) on the instance.
- `system-data`: new generic user-preference storage (per-user key/value) and its endpoints - first consumer is the report editor font size.
- `web-system-console`: new 打印模板 settings page under 报告配置 with menu/perms seed and live preview.
- `web-us-station`: report page print tile wiring (print view route + browser print), and findings/impression editor A−/A+ font stepping backed by the server preference.

## Impact

- **Backend**: `lumen-system` setting domain (print-template + binding CRUD, user-pref storage/endpoints, Flyway seeds incl. default US template + menu rows); `lumen-us` report domain (print endpoints, print log, PDF archive orchestration); new Feign contract for the renderer sidecar (explicit FeignClients-array registration); `lumen-core` report entity unchanged except additive print-log entity.
- **Web**: new `pages/system/print-template` management page; US report page print tile + print view route; editor font-size control; shared print renderer assets.
- **Infra**: headless-Chromium PDF renderer sidecar (docker compose entry; optional at runtime - backend config `pdf.render.url`, paper printing never depends on it).
- **Data**: new tables `system.rep_print_template` (+ binding), `system.user_pref`, department-schema print log; Flyway seeds only, no destructive migrations.
- **Reference systems**: EIS print-template features consulted; its drag-and-drop designer, iText AcroForm path, and editor-vs-print font coupling are deliberately NOT adopted.
