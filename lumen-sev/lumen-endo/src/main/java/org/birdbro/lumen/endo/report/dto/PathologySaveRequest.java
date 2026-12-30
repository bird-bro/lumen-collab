package org.birdbro.lumen.endo.report.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The full diagnosis-window pathology save body; absent optional values clear.
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class PathologySaveRequest {

    private String pathologyNo;

    private String biopsySite;

    private String pathoFinding;

    private String pathoImpression;

    /** NEGATIVE/POSITIVE/NOT_TESTED. */
    private String hp;

    /** NEGATIVE/POSITIVE/NOT_CHECKED. */
    private String hbsag;

    /** NEGATIVE/POSITIVE/NOT_CHECKED. */
    private String hcvAb;

    /** NEGATIVE/POSITIVE/NOT_CHECKED. */
    private String hivAb;

    /** NEGATIVE/POSITIVE/NOT_CHECKED. */
    private String tpAb;
}
