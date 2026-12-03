package org.birdbro.lumen.feign.system;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The INTERNAL report-template normal on the Feign wire (us-report-workflow-sev batch
 * 4, task 4.1): the v2 tagged union mirrored 1:1 from the archived rep-temp-normal-range
 * stored shape (the kernel's {@code ReportMeasureNormal} carries the identical face) -
 * {@code range} with independently nullable {@code min}/{@code max}, or {@code text}
 * with the qualitative phrase.
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class RepTempInternalNormal {

    /** Shape discriminator (range/text). */
    private String kind;

    /** Interval lower bound (nullable decimal - null opens the interval upward). */
    private java.math.BigDecimal min;

    /** Interval upper bound (nullable decimal - null opens the interval downward). */
    private java.math.BigDecimal max;

    /** Qualitative phrase (kind=text, stored verbatim). */
    private String text;
}
