package org.birdbro.lumen.endo.report.dto;

import java.util.Date;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The pathology HTTP face (all nullable; an absent record answers an empty face).
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class PathologyFace {

    private String pathologyNo;

    private String biopsySite;

    private String pathoFinding;

    private String pathoImpression;

    private String hp;

    private String hbsag;

    private String hcvAb;

    private String hivAb;

    private String tpAb;

    private Integer backfillBy;

    private Date backfillAt;
}
