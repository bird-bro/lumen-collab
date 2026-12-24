# Design

See proposal.md for motivation and specs/ for the behavior contract. This document
covers the how: renderer architecture, data model, the sidecar, and the seams between
the three stacks.

## Context

The US report workbench exists (kernel report domain, `/api/v1/us/reports/**`, print
tile entry only). The setting domain in `lumen-system` already hosts the sibling
report-template feature (`/api/v1/setting/**`, `setting:temp:*`), the exam-item
catalog (`exam_item`), and the menu/perms seed machinery (V32/V33 precedent). Report
images live in the upload tree (`upload.home` + `/profile/**` static serving) with
URLs persisted per image and a print-order sequence (`number_no`). The kernel already
carries a PRINTED token. There is no deployment compose file in the repo yet (docker/
holds only a README) — the sidecar therefore ships as a documented compose entry plus
runtime-optional backend config, never a hard dependency.

## Goals / Non-Goals

Goals: one layout implementation serving preview, paper, and PDF; multi-page correctness
by construction; template config without a free-form designer; server-roaming editor
font preference; graceful PDF degradation.

Non-Goals: radiology/endo print wiring (their report domains do not exist yet — the
model is department-agnostic but v1 consumer is US); endo organ-diagram decoration
(jsonb `decoration` slot reserved, no v1 work); PDF/A compliance; report批注/水印 beyond
the ruled patient-strip watermark absence in print; editing the workbench paper layout.

## Decisions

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
  (`@page`) from the app.

Data contract: the shell embeds a `<script>window.__PRINT_DATA__ = {...}</script>`
payload `{config, report}` where report carries patient-strip fields, content (sections,
findings, impression), per-measure over-range flags, images (ordered by `number_no`,
each with `url` or inline `dataUri`), and signing fields. Image `src` accepts both a
URL (browser outlets) and a data URI (PDF path embeds base64 so the sidecar needs no
network access and no auth bypass).

### D2 — PDF rendering through a headless-Chromium sidecar (not pure-Java HTML→PDF)

Backend assembles the self-contained HTML and POSTs it to a renderer sidecar (docker
compose entry, e.g. a minimal Chromium headless HTTP service; contract: accept HTML,
return PDF bytes, bounded timeout). Chosen over openhtmltopdf (CSS subset — no
flex/grid — and a second, non-identical renderer) and over the EIS-style external
bookjs cloud API (third-party availability + intranet reachability/auth; the user
reports EIS introduced it precisely because the default PDF component could only emit
single-page PDFs, and found it extremely unstable — an anti-pattern to avoid). Feign
client in `lumen-feign` (`org.birdbro.lumen.feign.render`, explicit FeignClients-array
registration — missed registration is a startup bomb per project memory) with a
Sentinel fallback that reports archive-unavailable instead of failing the print.

### D3 — Fixed skeleton + structured jsonb config (no free-form canvas)

`rep_print_template.config` jsonb (versioned, unknown keys preserved) drives the fixed
skeleton. This is the direct rejection of the EIS drag-and-drop designer: free
positioning produced fragile output that could not be made multi-page-correct. The
knob set is the one enumerated in the exam-setting columns requirement. Validation is a
server-side normalizer (clamps margins/font sizes to sane ranges, defaults missing
knobs) rather than a strict schema reject, so older configs keep rendering.

### D4 — Binding target is the exam type (report-template directory); writes are full-replace

`rep_print_template_type(type_id unique)` — one template per exam type, where the type
anchor is the report-template directory tree (the 腹部/心脏/产科/… categories the
writing side already organizes by). Resolution: report instance's recorded repTempId →
writing template → its directory → bound print template; free-written reports
(repTempId null) and unbound types fall back to the default template. Chosen over
per-exam-item binding: items within a type differ mainly in section structure (which
the renderer derives from content anyway — 普通报告 vs 分节报告 both render through the
same fixed skeleton), and per-item binding makes multi-item orders (心脏 + 腹部常规 on
one report) ambiguous. One report instance carries one repTempId, so resolution never
faces per-item ambiguity. Chosen over per-writing-template binding: 目录 granularity
pairs print layout with the writing side without per-template maintenance; the
repTempId column is the only report-domain change (additive, written when a template
is applied / draft saved). EIS evidence: its external html→PDF service existed because
the default PDF component could only emit single-page PDFs, and per-item template
differentiation never solved multi-page either — the self-hosted sidecar avoids both.
Full-replace binding writes follow the RoleService binding family precedent (assign
full-replace with per-type uniqueness enforcement and conflict identification).
Default template: single row flag, atomic switch, seeded via Flyway with a
deterministic id (dict-seed convention) so rebuilds are reproducible.

### D5 — Print log is an additive core entity landing in the department schema

`report_print_log` (report_id, template_id, pdf_url, archive_status, print_by,
print_time) declared in `lumen-core` report domain, mapped into each department's
schema (same shape as `us_report_image`). The COMPLETED→PRINTED transition rides the
kernel state machine (the token already exists); the us report service composes log
insert + transition in one transaction, then queues the archive asynchronously (after-
commit hook); archive completion/failure updates the log row.

### D6 — Editor font preference is a generic per-user KV, decoupled from print

`system.user_pref(user_id, pref_key, pref_value)` with a server-side key registry
(validating key + allowed values). First key `us.report.editorFontSize` (ladder
13/15/16/18; absent = 14). Print font sizes come only from the template config — the
EIS failure mode (editor px persisted onto the report row, then overridden by a
hardcoded value) is structurally impossible here because the two paths never read the
same field.

### D7 — Menu seed anchors on perms/component, never titles

Follows the V60/V61 contract-anchor convention (user-edited menu titles have drifted).
New page rows under 报告配置 join via perms contract; grant carry-over mirrors the
`setting:temp:list` holder rule; admin role 1 auto-grant per seed precedent.

## Risks / Trade-offs

- [Chromium sidecar is a heavyweight docker image] → runtime-optional by design; compose
  entry documented; paper printing and preview never depend on it; archive retries are
  idempotent.
- [Base64-embedded images bloat the assembled HTML (≈ several MB for 10 captures)] →
  acceptable for a local headless render; bounded by sidecar timeout config; no
  pagination impact (images are block-level).
- [iframe printing quirks across browsers] → hospital fleet is Chrome/Edge standard;
  print view sizes the iframe to the paper CSS; jsdom tests cover the host logic, real
  print behavior is verified manually per project testing discipline.
- [jsonb config drift as knobs evolve] → version field + server-side normalizer with
  defaults; renderer reads defensively (missing knob = built-in default).
- [Parallel sessions sharing the worktree during apply] → loop-state single-slot and
  QUEUED discipline per project memory; commits path-isolated.

## Migration Plan

1. Flyway (system schema): `rep_print_template`, `rep_print_template_item`,
   `user_pref`, seed rows (default US template deterministic id; menu rows; perms).
2. Deploy backend; renderer asset endpoint live immediately (no consumers until web
   deploy).
3. Deploy web (management page, print view route, tile wiring, editor steppers).
4. Add sidecar to docker compose; set `pdf.render.url`; archives start succeeding.
   Rollback: soft-delete templates (unbinds), remove web route entries; archives remain
   as files; PRINTED reports stay PRINTED (no reverse migration needed).

## Open Questions

None blocking. The endo decoration slot (reserved jsonb key) follows the EIS
endoscope SketchMap pattern (confirmed 2026-12-08): an organ diagram as background
with the pasted images' capture positions annotated as dots, composited into ONE image
in the workbench at writing time and persisted as a report artifact — the print
pipeline then renders it as a plain image block (no canvas capability at render time;
PDF path embeds it as a dataUri like other images). Bottom-image sources per exam type
(stomach/intestine) and the dot-annotation interaction belong to the future endo
report domain. The future 段落式 (A-style) layout option is likewise a reserved jsonb
key, deliberately unspecified until it lands.
