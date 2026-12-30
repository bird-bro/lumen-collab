package org.birdbro.lumen.core.report.service;

import org.birdbro.lumen.core.report.dto.ReportPrintLogView;
import org.birdbro.lumen.core.report.dto.ReportPrintView;

/**
 * The US report print surface (report-print-template batch 3, tasks 3.2/3.3; specs/
 * exam-report "Report Print Action and Archive"): the print VIEW reads the resolved
 * template + the full report print data with NO side effects (COMPLETED/PRINTED
 * only); the print ACTION records a print-log row and flips the signed report
 * COMPLETED &rarr; PRINTED on the FIRST print through the KERNEL state machine (the
 * PRINTED token already exists) in ONE transaction, a PRINTED reprint appending its
 * own log row with the status unchanged. The PDF archive is queued AFTER the commit
 * (design D5's after-commit hook) through the print pipeline - never inside the
 * transaction; the pipeline is runtime-optional so an archive failure can never
 * refuse a print.
 *
 * <p>The template resolves per the print-template binding rules (repTempId → writing
 * template → directory → bound template; free-written/unbound → the default): a
 * degraded resolution (the setting domain unreachable) records a NULL template id and
 * the print still succeeds - the log row carries the honest omission.</p>
 *
 * @author birdbro
 */
public interface ReportPrintService {

    /**
     * PRINT VIEW: the resolved template config + the full report print data (patient
     * strip fields, content, over-range flags, images in numberNo sequence, signing
     * fields) for a signed report. Refuses a missing instance (A0440) and an unsigned
     * report (A0400); creates NO log row and changes NO status.
     *
     * @param orderId the order id whose report is previewed
     * @return the {@code {template, report}} payload the renderer consumes
     */
    ReportPrintView printView(Integer orderId);

    /**
     * PRINT ACTION: guards the signed state (unsigned refuses A0400, no log row, no
     * status change), then in ONE transaction appends the print-log row (resolved
     * template id, operator, print time) and - on the FIRST print only - flips the
     * order COMPLETED &rarr; PRINTED through the kernel machine with the instance
     * mirror following; a PRINTED reprint appends its log row with NO transition. The
     * PDF archive is queued after the commit (a pipeline failure degrades to the log
     * row's failure state, never a refusal).
     *
     * @param orderId the order id whose report is printed
     * @return the print payload (the post-action status rides it)
     */
    ReportPrintView print(Integer orderId);

    /**
     * LATEST PRINT LOG (batch 6 task 6.1 - the archive read the print view toolbar's
     * download entry consumes): the NEWEST log row of the order's report with its
     * pdf_url/archive_status/print_time. Answers the NULL carrier (no error) when the
     * report has no log row yet or the order carries no report instance at all - the
     * toolbar hides the download entry on the honest absence.
     *
     * @param orderId the order id whose newest print log row is read
     * @return the newest row's archive face, or null when nothing is readable
     */
    ReportPrintLogView latestLog(Integer orderId);

    // ------------------------------------------------- row variants (report-partition 4.4)

    /** PRINT VIEW ROW: the per-row print data (the ACTIVE tab's signed row). */
    ReportPrintView printView(Integer orderId, Integer repId);

    /** PRINT ACTION ROW: the per-row compound print (the signed row's flip). */
    ReportPrintView print(Integer orderId, Integer repId);
}
