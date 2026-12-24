# report-print-pipeline Specification

## Purpose

Defines the department-agnostic report print pipeline: the shared print-page renderer
contract consumed identically by the management preview, browser paper printing, and
server-side PDF assembly; the three-layer pagination model (multi-page safe); the
image-grid and measure-table layout rules; the renderer sidecar contract; and archive
storage with graceful degradation. The print ACTION on the report lifecycle is owned by
`exam-report`; this capability owns HOW a resolved template + report data becomes
pages. Layout knobs are configured per template by the print-template feature
(`exam-setting`); this spec fixes the rendering CONTRACT those knobs drive.

<!-- synced from: report-print-template 2026-12-09 -->

## Requirements

### Requirement: Single-Source Print Renderer

The print layout SHALL be implemented once as a self-contained renderer asset (HTML
shell + vanilla-JS layout script + one CSS) served by the backend; every outlet SHALL
consume this same asset. The management-page live preview SHALL render it in an iframe
fed template config + sample data; the report print view SHALL render it in an iframe
fed the resolved template + real report data; the server-side PDF path SHALL assemble
the final HTML by injecting the data payload into the same shell (no fetch, no auth
dependency). No outlet may re-implement the layout.

#### Scenario: Three outlets share one renderer asset

- **WHEN** the management preview, the report print view, and the server PDF assembly
  render the same template config and report data
- **THEN** all three consume the same renderer asset (identical layout markup and
  stylesheet), and there is exactly one renderer asset in the system (no web-side copy)

### Requirement: Three-Layer Pagination Model

Every printed page SHALL consist of three layers: a repeating header, a flowing body,
and a repeating bottom pendant. The body area height SHALL equal the page height minus
the header and the bottom pendant. Content that does not fit SHALL flow to the next
page; the renderer MUST NOT overlap body content with the header or pendant and MUST
NOT clip or truncate it. Block elements (an image grid row, a measure table, a
paragraph line) SHALL move to the next page as a whole when they do not fit.

#### Scenario: Multi-page content flows without overlap

- **WHEN** a report's body content (findings text, images, tables) exceeds one page
- **THEN** the output is N pages; on every page the body stays between the header and
  the bottom pendant, text continues mid-paragraph across the page boundary, and no
  body element is overlapped, clipped, or lost

#### Scenario: Page count in the footer reflects reality

- **WHEN** a print renders to N pages
- **THEN** each page footer shows 第 i 页 / 共 N 页 with the same page-height rule for
  every page

### Requirement: First-Page Patient Strip and Condensed Continuation Header

The full patient strip (the ruled block) SHALL appear on page 1 only. Its fields SHALL
carry bold labels (姓名：/性别：/年龄：/影像号：/检查号：… — the RCP report idiom) and
render from the template's field flow: a fixed field set (性别+年龄 as one merged unit)
in user-configured order where
insertable ROW BREAKS split the flow into strip lines (the 2026-12-02 three-row print
structure is superseded — the workbench writing-surface paper is unaffected); segments
with no visible fields render no row. The strip carries ONE font size and one alignment
for all fields. Continuation pages SHALL show, inside the repeating header, one
condensed line with exactly the five labeled identity fields
(姓名：/性别：/年龄：/影像号：/检查号：) — the condensed line's field set is fixed and
does not follow the strip field config. The strip and the condensed line SHALL be
switchable per template.

#### Scenario: Continuation page shows the condensed identity line

- **WHEN** a report prints to more than one page
- **THEN** page 1 carries the full patient strip below the header, and pages 2..N carry
  the condensed labeled five-field line inside the repeating header with no repeated
  patient strip

#### Scenario: Condensed line off keeps headers plain

- **WHEN** the template disables the condensed continuation line and the report spans
  multiple pages
- **THEN** continuation pages repeat only the base header (title / hospital / QR
  settings) with no patient identity line

#### Scenario: Hidden fields, reorder, and user-designed rows render per config

- **WHEN** the template hides 临床诊断 and places a row break mid-flow
- **THEN** the printed strip omits 临床诊断 and renders the flow's segments as separate
  strip lines in configured order, all with the strip's single font size

### Requirement: Image Grid Auto Layout

The image area SHALL lay images out automatically by count: a row holds at most 4
images; row cells divide the row width evenly; the area alignment (left / center /
right, default CENTERED) applies to the grid block; a single image is centered at the
template-configured single-image width (not stretched full width); a trailing row with
fewer than 4 images divides by its actual count (one trailing image centered). Images
keep the 4:3 crop-fill box with the 图 N badge (N = the report image sequence) and the
grid continues across pages in sequence without duplicates or gaps.

#### Scenario: One image renders centered

- **WHEN** the report has exactly one pasted image
- **THEN** the grid renders one centered cell at the configured single-image width

#### Scenario: Two to four images divide evenly

- **WHEN** the report has 2, 3, or 4 images
- **THEN** all images sit in one row divided evenly (2, 3, or 4 equal cells)

#### Scenario: More than four images wrap by rows of four

- **WHEN** the report has 6 images
- **THEN** row 1 holds images 1-4 in four equal cells and row 2 holds images 5-6 in two
  equal cells; a 9-image report puts the ninth image alone, centered, in row 3

### Requirement: Measure Table Inline Group Layout

Each measure section renders as its own table. The column order within a group is
FIXED: 名称 / 测量值 / 参考范围 / 单位 (the unit is the LAST column). The template's
inline group count (1, 2, or 3) SHALL control how many measure entries share one table
row: N groups = N name/value/range/unit column groups side by side (lab-report style),
the trailing row's leftover entries occupying fewer groups with empty cells, and a
fully empty trailing group slot stays blank. Over-range values stay red in print.

#### Scenario: Two-group layout pairs entries per row

- **WHEN** a section has 5 measures and the template sets inline group count 2
- **THEN** rows 1-2 render two measure groups each and row 3 renders the fifth measure
  in the first group with the second group's cells empty

#### Scenario: Three-group layout renders twelve columns

- **WHEN** a section has 8 measures and the template sets inline group count 3
- **THEN** rows 1-2 render three groups each (名称/测量值/参考范围/单位 ×3) and row 3
  renders the remaining two measures with the third group empty

#### Scenario: Column order is name, value, range, unit

- **WHEN** any measure group renders
- **THEN** its columns read 名称, 测量值, 参考范围, 单位 from left to right, the unit
  last

#### Scenario: Over-range value prints red

- **WHEN** a measure value falls outside its normal range (or its range is one-sided)
- **THEN** the value cell prints in red in the printed page and the archived PDF

### Requirement: Signature Strip as Page-Bottom Pendant

The signature strip (报告医师 / 记录医生 / 报告时间) SHALL render at the bottom of EVERY
page, directly above the page footer, as part of the repeating bottom pendant, when the
template enables it. It SHALL NOT participate in the flowing body. The page footer
SHALL show three segments: print time LEFT, page number (第 i 页 / 共 N 页) CENTERED,
and the configurable note RIGHT-aligned.

#### Scenario: Signature repeats on every page

- **WHEN** a report prints to 3 pages with the signature strip enabled
- **THEN** each of the 3 pages shows the same signature strip above its footer

#### Scenario: Signature strip off leaves footer alone

- **WHEN** the template disables the signature strip
- **THEN** pages show only the footer pendant (page numbers / note / print time)

#### Scenario: Footer segments follow the ruled layout

- **WHEN** any printed page renders its footer
- **THEN** the print time sits at the left edge, 第 i 页 / 共 N 页 is centered, and the
  note is right-aligned on the same line

### Requirement: Renderer Sidecar Contract and PDF Archive

The backend SHALL render archived PDFs by feeding a fully self-contained HTML document
(template config + report data + images embedded, no runtime fetches) to a renderer
sidecar service that returns PDF bytes. Archive PDFs SHALL be stored under the upload
tree (print-pdf/yyyy/MM/dd/) and referenced from the report's PDF version rows (the
versioned archive of the exam-report capability — one row per sign event, url settled
on ARCHIVED). The archive trigger is the SIGN event (submit or compound print), never
the plain print action: a signed report owns an archived PDF (or an honestly FAILED
version row) regardless of whether it was ever printed. The sidecar SHALL be optional
at runtime: paper printing and the print view MUST work without it; when it is
unreachable, the sign still succeeds, the version row records the archive failure
state, and a later re-sign (重开修改 → complete) can produce the next version. The
renderer contract (self-contained shell + `window.__PRINT_DATA__` payload seam +
escaped JSON) is unchanged.

#### Scenario: Print archives a PDF through the sidecar

- **WHEN** a report is signed (submit or compound print) while the renderer sidecar is
  reachable
- **THEN** the archived PDF is stored under print-pdf/yyyy/MM/dd/ and its URL is
  written to that sign's PDF version row (settled ARCHIVED) — the print action itself
  never triggers a render (plain prints reuse the existing archive)

#### Scenario: Sidecar absent degrades to paper-only

- **WHEN** a report is signed while the renderer sidecar is unreachable
- **THEN** the sign still completes, the version row records the archive failure, and
  a later re-sign after 重开修改 can produce the next version with the PDF

#### Scenario: Archived PDF reproduces the printed layout

- **WHEN** the archived PDF for a report is opened
- **THEN** its layout matches the browser paper print of the same report under the
  same template (same pagination model, image grid, measure tables, pendants)

#### Scenario: Plain print of a signed report reuses the archive

- **WHEN** a signed (COMPLETED) report prints and no content change happened since its
  last sign
- **THEN** no new version row is created and the existing archived PDF remains the
  report's current archive face

### Requirement: Print Critical-Value Mark

The print report payload SHALL set `critical` from the live critical-value event. A report
without a live event SHALL leave the marker null. A REPORTED event SHALL render its display
snapshot; a CONFIRMED event SHALL render its display snapshot with the confirmation time; a
CANCELLED event SHALL leave the marker null.

#### Scenario: The print payload uses the critical-value snapshot

- **WHEN** the print view is built for a report with a live critical-value event
- **THEN** `critical` is the event's stored display snapshot, and CONFIRMED includes the
  confirmation time

#### Scenario: No active critical value prints no marker

- **WHEN** the print view is built for a report with no live event or a CANCELLED live event
- **THEN** `critical` remains null
