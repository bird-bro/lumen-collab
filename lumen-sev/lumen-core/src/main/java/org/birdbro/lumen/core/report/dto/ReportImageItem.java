package org.birdbro.lumen.core.report.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * One pasted report image on the instance view (us-report-workflow-sev batch 2, task
 * 2.6; the paste/unpin/reorder WRITES are batch 3): the fields the paper image strip
 * and the side panel render today - the print-layout sequence drives the order.
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ReportImageItem {

    /** The image row id (the unpin/reorder anchor). */
    private Integer id;

    /** The staged source file id (the paste idempotence pair). */
    private Integer captureFileId;

    /** The image fetch url. */
    private String url;

    /** The print-layout sequence (1..N, numberNo-ascending list order). */
    private Integer numberNo;

    /** The per-image tag snapshot (null = 不标记). */
    private ReportLesionTagSnapshot lesionTag;
}
