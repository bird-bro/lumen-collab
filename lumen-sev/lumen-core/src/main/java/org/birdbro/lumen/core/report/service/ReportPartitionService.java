package org.birdbro.lumen.core.report.service;

import java.util.List;

import org.birdbro.lumen.core.report.dto.ReportBundleView;

/**
 * The manual report partition adjustment (report-partition task 5; spec delta
 * exam-report ADDED "Manual Report Partition Adjustment"): whole-partition split and
 * merge for an order's report rows, usable ONLY inside the pre-writing window - no
 * row holds a lock, no row has content beyond the empty skeleton, no row is 已出.
 * Merge folds the absorbed rows' items into the kept row and DELETES the absorbed
 * rows (real rows only - no shadow flags); split expands one row per item. Both run
 * the exactly-once coverage validation against the order's exam items.
 *
 * @author birdbro
 */
public interface ReportPartitionService {

    /**
     * MERGE: folds every absorbed row's {@code itemIds} into the kept row (keep first,
     * absorbed in list order) and deletes the absorbed rows - status rows and their
     * document rows alike. The kept row's document row (when it exists) mirrors the
     * union partition.
     *
     * @param orderId       the order id whose rows are merging
     * @param keepRepId     the surviving report row (exam_report.id)
     * @param absorbedRepIds the rows folded INTO the kept row (deleted)
     * @return the refreshed bundle (one view per surviving row)
     */
    ReportBundleView merge(Integer orderId, Integer keepRepId, List<Integer> absorbedRepIds);

    /**
     * SPLIT: expands one row per item - the kept row retains its FIRST item, one new
     * row lands per remaining item (DRAFTING, no document rows - the enter creates
     * them). A single-item row is a no-op (already atomic).
     *
     * @param orderId the order id whose row is splitting
     * @param repId   the report row (exam_report.id) to expand
     * @return the refreshed bundle (one view per row after the split)
     */
    ReportBundleView split(Integer orderId, Integer repId);
}
