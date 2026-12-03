package org.birdbro.lumen.core.report.service;

import java.util.List;

import org.birdbro.lumen.core.report.dto.ReportOverRangeFlag;
import org.birdbro.lumen.core.report.entity.ReportContent;

/**
 * The server-side content validator of the report domain (us-report-workflow-sev
 * batch 1, tasks 1.3/1.4; design.md decision 3): the ONLY two content checks the v1
 * report surface runs - the version pin and the normal-v2 over-range computation.
 * Everything structural about the content (sections present, names non-blank,
 * structure mutations) belongs to the TEMPLATE domain: the writing surface cannot
 * add/remove/reorder sections, so the server persists sections as submitted and does
 * NOT re-validate the template-owned structure here.
 *
 * <p>Every lifecycle write of the report surface (the later batches' draft save and
 * submit) runs the SAME validation through this validator as its preview twin in the
 * coordination API contract.</p>
 *
 * @author birdbro
 */
public interface ReportContentValidator {

    /**
     * Pins the content document version (specs/exam-report "Report Content Model" -
     * "Unknown content version is rejected"): only {@code version == 1} passes.
     *
     * @param content the submitted content document (null counts as no version)
     * @throws org.birdbro.common.exception.BusinessException when the document is null
     *         or carries a missing/non-1 version (A0400, the save must refuse and
     *         nothing persists)
     */
    void assertContentVersion(ReportContent content);

    /**
     * Computes the per-measure over-range verdicts from the range normals (rule #10:
     * flags only - they ride the response envelope, are NEVER persisted and NEVER
     * block a save). One positional entry per measure of every section, in document
     * order; a value is over-range only when it parses numeric AND falls strictly
     * outside the inclusive interval (single-sided ranges honor the one present
     * bound); a text/null normal or a blank/non-numeric value never flags (不标红).
     *
     * @param content the content document (null yields an empty flag list)
     * @return the positional flag list (possibly empty, never null)
     */
    List<ReportOverRangeFlag> computeOverRangeFlags(ReportContent content);
}
