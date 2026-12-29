package org.birdbro.lumen.core.report.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The 镜号 set/clear request; a null id clears both snapshot columns.
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ReportScopeDeviceRequest {

    /** The org_device id, or null to clear. */
    private Integer deviceId;
}
