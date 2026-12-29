package org.birdbro.lumen.core.report.dto;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import org.birdbro.lumen.core.report.dto.ReportOverRangeFlag;

/**
 * The draft autosave's response (us-report-workflow-sev batch 2, task 2.3; design
 * decision 3 - rule #10): the refreshed instance view plus the per-measure over-range
 * verdicts computed server-side from the submitted document's range normals. The flags
 * are POSITIONAL (sectionIndex/measureIndex in document order - measure codes are not
 * a safe key), ride the response envelope ONLY, are never persisted and never block a
 * save; the writing surface zips them back onto the rows positionally (不标红 only when
 * the verdict is false).
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ReportDraftResult {

    /** The refreshed instance view (the persisted content round-trips verbatim). */
    private ReportInstanceView report;

    /** The positional per-measure verdicts (possibly empty, never null). */
    private List<ReportOverRangeFlag> overRangeFlags;
}
