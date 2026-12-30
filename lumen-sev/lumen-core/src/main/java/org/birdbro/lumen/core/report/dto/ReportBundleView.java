package org.birdbro.lumen.core.report.dto;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The enter bundle (report-partition task 4; spec delta exam-report "Report Instance
 * Lifecycle" 2026-12-30): entering an order exposes ALL of its report instances -
 * existing content rows carry their saved documents, never-entered rows carry the
 * empty skeleton. The workbench renders one tab per instance, keyed {@code repId}.
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ReportBundleView {

    /** The entered order id. */
    private Integer orderId;

    /** The order's instance views, status-row id ascending (stable tab order). */
    private List<ReportInstanceView> instances;
}
