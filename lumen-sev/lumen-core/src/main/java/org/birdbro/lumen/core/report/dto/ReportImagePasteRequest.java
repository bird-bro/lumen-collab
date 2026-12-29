package org.birdbro.lumen.core.report.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The paste request body (us-report-workflow-sev batch 3, task 3.2): the staged source
 * file to paste into the order's report - the (captureFileId, report) pair is the
 * paste idempotence key (design decision 5; the duplicate paste is a no-op returning
 * the existing image).
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ReportImagePasteRequest {

    /** The staged source file id (the pool row the paste carries over). */
    private Integer captureFileId;

    /** The optional lesion-tag snapshot (null = 不标记). */
    private ReportLesionTagSnapshot lesionTag;
}
