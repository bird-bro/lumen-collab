package org.birdbro.lumen.core.report.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * One over-range verdict of {@link org.birdbro.lumen.core.report.service
 * .ReportContentValidator#computeOverRangeFlags} (us-report-workflow-sev batch 1,
 * task 1.3; design.md decision 3 - flags ONLY, never persisted, never a submit
 * blocker, rule #10). Positional addressing: {@code sectionIndex}/{@code measureIndex}
 * are the document-order positions of the flagged measure inside the content document
 * (the writing surface renders sections/measures in that same order, so the response
 * envelope zips the flags back onto the rows positionally - measure codes are NOT a
 * safe key, the template's code is optional).
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ReportOverRangeFlag {

    /** The zero-based section position in the content document's sections list. */
    private int sectionIndex;

    /** The zero-based measure position inside that section's measures list. */
    private int measureIndex;

    /**
     * The verdict: TRUE only when a numeric value falls OUTSIDE the measure's range
     * normal (inclusive interval - a boundary value is not over); a text/null normal
     * or a blank/non-numeric value never flags (不标红).
     */
    private boolean overRange;
}
