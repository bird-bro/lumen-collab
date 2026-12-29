package org.birdbro.lumen.core.report.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The tag re-select request (body optional; absent clears the snapshot).
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ReportImageTagRequest {

    /** The replacement tag snapshot, or null for 不标记. */
    private ReportLesionTagSnapshot lesionTag;
}
