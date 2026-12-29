package org.birdbro.lumen.core.report.dto;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The frontend-composed lesion-tag snapshot carried at paste/re-select time.
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ReportLesionTagSnapshot {

    /** Tag display name. */
    private String tagName;

    /** Color token (BLUE/GREEN/AMBER). */
    private String tagColor;

    /** Dot x percent (0-100). */
    private BigDecimal coordX;

    /** Dot y percent (0-100). */
    private BigDecimal coordY;
}
