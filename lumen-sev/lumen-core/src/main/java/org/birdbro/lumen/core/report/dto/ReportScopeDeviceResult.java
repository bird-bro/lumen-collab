package org.birdbro.lumen.core.report.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The 镜号 set/clear response face.
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ReportScopeDeviceResult {

    /** The stored device id (null when cleared). */
    private Integer scopeDeviceId;

    /** The stored display snapshot (null when cleared). */
    private String scopeDeviceText;
}
