package org.birdbro.lumen.us.report.service;

/**
 * The PDF archive pipeline (report-print-template batch 3, task 3.4; specs/
 * report-print-pipeline "Renderer Sidecar Contract and PDF Archive"): assembles the
 * FULLY self-contained HTML document (renderer shell + injected {@code
 * window.__PRINT_DATA__} payload with the template config and the report data,
 * images embedded as data URIs - no runtime fetches, no auth), renders it through
 * the sidecar Feign client, stores the returned PDF under the upload tree
 * (print-pdf/yyyy/MM/dd/) and settles the print-log row's archive columns.
 *
 * <p>Runtime-optional by design (design D2): the print already succeeded when this
 * runs (the after-commit hook), so EVERY failure degrades to the log row's FAILED
 * state - template/shell resolution degraded, sidecar unreachable, storage error -
 * and a later print regenerates. The method NEVER throws into the caller.</p>
 *
 * @author birdbro
 */
public interface UsReportPrintArchiveService {

    /**
     * Archives one print's PDF. Reads the print view (the same data face every
     * outlet consumes), embeds the images as data URIs, renders via the sidecar and
     * settles the log row: ARCHIVED with pdf_url, or FAILED with the reason logged.
     *
     * @param orderId the printed order id (the print-view data source)
     * @param logId   the print-log row id to settle
     */
    void archive(Integer orderId, Integer logId);
}
