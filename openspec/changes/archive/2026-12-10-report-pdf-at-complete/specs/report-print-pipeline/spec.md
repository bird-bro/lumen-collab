# Spec Delta — report-print-pipeline

## MODIFIED Requirements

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
