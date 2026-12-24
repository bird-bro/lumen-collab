package org.birdbro.lumen.core.report.entity;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The normal-range v2 tagged union carried on {@link ReportMeasure#getNormal()} - the
 * kernel report domain's own mirror of the setting domain's RepTempMeasureNormal (the
 * archived rep-temp-normal-range stored shape; the kernel never depends on a
 * department module, the dependency iron rule). Exactly one shape rides the
 * {@code kind} discriminator:
 * <ul>
 *   <li>{@code kind=range}: {@code min}/{@code max} as INDEPENDENTLY nullable decimals
 *       (a null end is a single-sided open interval - both-ends-null carries no
 *       comparison);</li>
 *   <li>{@code kind=text}: the qualitative phrase verbatim (阴性/阳性 and friends - no
 *       numeric interval exists, never flagged over-range).</li>
 * </ul>
 * A measure without a range carries {@code normal: null}. The over-range validator
 * consumes the range shape only.
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public class ReportMeasureNormal {

    /** The {@code range} discriminator: numeric interval (min/max nullable decimals). */
    public static final String KIND_RANGE = "range";

    /** The {@code text} discriminator: qualitative phrase (verbatim). */
    public static final String KIND_TEXT = "text";

    /** Shape discriminator (range/text). */
    private String kind;

    /** Interval lower bound (nullable decimal - null opens the interval upward). */
    private BigDecimal min;

    /** Interval upper bound (nullable decimal - null opens the interval downward). */
    private BigDecimal max;

    /** Qualitative phrase (kind=text, stored verbatim). */
    private String text;
}
