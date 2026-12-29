package org.birdbro.lumen.core.report.dto;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import org.birdbro.lumen.core.report.entity.ReportContent;

/**
 * The history detail read's face (us-report-workflow-sev batch 4, task 4.4; specs/
 * exam-report "Cross-Order History Read"): one COMPLETED report's content document +
 * paste list for the compare drawer - a LOCK-FREE, side-effect-free read (the row's
 * status/lock/sign stamps are never touched). A missing or non-COMPLETED report refuses
 * the not-found shape (A0400); the images ride the batch-3 {@link ReportImageItem} face
 * numberNo ascending (the same one data source the paper strip and the side panel
 * consume, ruling #5).
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ReportHistoryDetail {

    /** The report row id. */
    private Integer reportId;

    /** The owning order id. */
    private Integer orderId;

    /** The full content document (sections/measures/normals/values + prose homes). */
    private ReportContent content;

    /** The paste list, numberNo ascending (the print layout's sequence). */
    private List<ReportImageItem> images;
}
