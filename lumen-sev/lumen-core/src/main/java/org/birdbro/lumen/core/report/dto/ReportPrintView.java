package org.birdbro.lumen.core.report.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import org.birdbro.lumen.feign.system.PrintTemplateResolved;

/**
 * The print view / print action's HTTP face (report-print-template batch 3, tasks
 * 3.2/3.3; specs/exam-report "Report Print Action and Archive"): the resolved
 * template (config full, {@code null} on the honest degrade) + the full report
 * print data - exactly the {@code {config, report}} payload the renderer consumes.
 * The print-view call carries NO side effects; the print call's {@code status}
 * already reflects the transition (COMPLETED → PRINTED, reprint unchanged).
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ReportPrintView {

    /** The owning order id. */
    private Integer orderId;

    /** The report instance row id. */
    private Integer reportId;

    /** The instance's (post-action) status token - COMPLETED/PRINTED. */
    private String status;

    /** The recorded applied writing-template id (the resolution chain's input). */
    private Integer repTempId;

    /** The resolved print template with its full config (NULL = the degrade). */
    private PrintTemplateResolved template;

    /** The full report print data (the renderer's report payload). */
    private ReportPrintReport report;
}
