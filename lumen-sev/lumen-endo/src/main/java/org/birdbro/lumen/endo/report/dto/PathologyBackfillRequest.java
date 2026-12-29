package org.birdbro.lumen.endo.report.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The post-sign backfill body; only the result section is accepted by shape.
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class PathologyBackfillRequest {

    private String pathologyNo;

    private String pathoFinding;

    private String pathoImpression;
}
