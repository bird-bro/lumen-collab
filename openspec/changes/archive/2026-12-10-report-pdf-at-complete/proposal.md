# Proposal

## Why

The archived PDF currently generates only when a doctor prints (report-print-template batch 3: print → after-commit archive). The cloud-report scenario — a patient scans a QR code and views the report remotely, never triggering a physical print (the FILM-lineage future surface) — needs the PDF to exist the moment the report is signed; today a signed-but-unprinted report has no archived PDF at all. Separately, the dominant operator habit on the ward is "just click 打印": today the print tile is locked until the report is signed, forcing every print-first doctor into two deliberate steps (完成 → 打印). The archive should be a consequence of signing, and printing from 诊断中 should compound sign + print into one action. Both were user rulings on 2026-12-09.

## What Changes

- **Archive trigger moves to the complete (sign) event.** Every submit (完成报告) inserts a new PDF version row (status PENDING) inside the sign transaction and queues the existing after-commit archive pipeline — the template + shell + sidecar machinery, storage layout and degradation behavior are unchanged, only the trigger point moves. Every signed report has (or is honestly FAILED-marked toward) an archived PDF from the moment it is signed, print or no print.
- **Versioned archive retention (the change-history chain).** New department-schema table `us_report_pdf_version` (lumen-core report entity family, sibling of `us_report_print_log`): report instance id, 1-based version per instance, pdf url, archive status, trigger source, operator, generated time. Re-completing a report after a signed recall (修改报告 → edit → complete/print) produces version N+1; every prior version stays as the report's change record. This phase stores the chain and exposes the latest-version read only — the patient QR/cloud-report viewing surface is a later FILM-aligned proposal (user ruling: 本期不做).
- **Compound print action.** `POST /us/reports/{orderId}/print` additionally accepts an IN_DIAGNOSIS report: the service runs the submit path (lock check, sign, machine COMPLETED, lock release, SUBMIT op log) inside the same transaction, then the existing COMPLETED → PRINTED flip — end status 已打印, version 1 archived, one operator click. Signed-state prints keep today's behavior (log row + flip, no new version — signed content is frozen).
- **Print no longer queues the archive.** The print log keeps print history only; its archive columns go dormant (new rows leave archive status/url null; the historical columns are not dropped). The archived-PDF face moves to the version table.
- **Latest-version archive read.** New `GET /us/reports/{orderId}/pdf-archive/latest` returns the newest ARCHIVED version (or null when nothing archived). The web 下载 PDF entry switches from the print-log archive read to this endpoint. Repair path for a FAILED archive stays as today's shape: 重开修改 → complete again (version N+1), no dedicated repair endpoint this phase.

## Capabilities

### Modified Capabilities

- `exam-report`: the sign event queues the versioned PDF archive (new version-table lifecycle + after-commit pipeline trigger), the print action accepts the IN_DIAGNOSIS compound input, and a latest-version archive read is exposed; the print log's archive columns go dormant.
- `report-print-pipeline`: archive generation timing (complete-time, versioned, print-independent); the pipeline machinery — renderer asset, pagination, sidecar contract, storage layout, degradation — is unchanged.
- `web-us-station`: the 打印 tile unlocks at 诊断中 as the compound verb (完成并打印), the preview dialog form (already implemented 2026-12-09) enters the spec, and the 下载 PDF entry reads the new latest-version endpoint.

## Impact

- **Backend**: `lumen-core` report family (new `ReportPdfVersion` entity + mapper, additive); `lumen-us` report domain (submit after-commit archive hook, print compound branch, archive orchestration repurposed from print-time to sign-time, latest-version endpoint); additive Flyway migration (`us_report_pdf_version`); `report_print_log` archive columns left in place but no longer written.
- **Web**: `pages/us/report/index.tsx` (打印 tile gate + title), `print-preview-dialog.tsx` (archive read swap to the latest-version endpoint).
- **Data**: one additive table; no destructive migrations; existing archived rows (print-era) stay readable — the version table starts empty and versioning begins with the first post-deploy complete.
- **Out of scope**: patient QR/cloud-report viewing surface and its sharing/permissions (later FILM-aligned proposal), archive-history UI (the chain is queryable but no management page), dedicated archive-repair endpoint (repair = 重开 + complete again).
