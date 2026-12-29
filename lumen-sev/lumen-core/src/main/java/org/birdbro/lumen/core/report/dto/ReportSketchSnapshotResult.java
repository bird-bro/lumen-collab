package org.birdbro.lumen.core.report.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The multipart sketch-snapshot response face.
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ReportSketchSnapshotResult {

    /** The stored snapshot url (/profile/captures/...). */
    private String url;
}
