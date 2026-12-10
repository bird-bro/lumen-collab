package org.birdbro.lumen.us.report.service;

/**
 * The PDF archive pipeline (report-pdf-at-complete, task 2.1 - the print-time
 * orchestrator refocused to the sign event; specs/exam-report "Versioned PDF
 * Archive"): assembles the FULLY self-contained HTML document (renderer shell +
 * injected {@code window.__PRINT_DATA__} payload with the template config and the
 * report data, images embedded as data URIs - no runtime fetches, no auth), renders
 * it through the sidecar Feign client, stores the returned PDF under the upload
 * tree (print-pdf/yyyy/MM/dd/) and settles the PDF-version row's archive columns.
 *
 * <p>Runtime-optional by design (design D2): the sign already succeeded when this
 * runs (the after-commit hook), so EVERY failure degrades to the version row's
 * FAILED state - template/shell resolution degraded, sidecar unreachable, storage
 * error - and a later re-sign (重开修改 → complete) produces the next version. The
 * method NEVER throws into the caller.</p>
 *
 * @author birdbro
 */
public interface UsReportPdfArchiveService {

    /**
     * Archives one sign event's PDF. Reads the print view (the same data face every
     * outlet consumes), embeds the images as data URIs, renders via the sidecar and
     * settles the version row: ARCHIVED with pdf_url, or FAILED with the reason
     * logged (pdf_url stays null - the state IS the record).
     *
     * @param orderId   the signed order id (the print-view data source)
     * @param versionId the PDF-version row id to settle
     */
    void archive(Integer orderId, Integer versionId);

    /**
     * The non-blocking face (2026-12-10: the sign/compound-print response never
     * waits for the render chain): submits {@link #archive} to the dedicated
     * {@code pdfArchiveExecutor} worker. The version row is already PENDING inside
     * the sign transaction; the pipeline settles it ARCHIVED/FAILED in the
     * background - the outlets' reads degrade honestly until it lands.
     *
     * @param orderId   the signed order id (the print-view data source)
     * @param versionId the PDF-version row id to settle
     */
    void archiveAsync(Integer orderId, Integer versionId);

    /**
     * The newest ARCHIVED version of the report (report-pdf-at-complete, task 3.2):
     * the web download entry's read. No instance or no ARCHIVED row answers null -
     * the honest absence (没有数据不要显示). Read-only, no side effects.
     *
     * @param orderId the order id whose archive chain is read
     * @return the latest-version face, or null when nothing is archived
     */
    org.birdbro.lumen.us.report.dto.ReportPdfVersionLatest latestVersion(Integer orderId);
}
