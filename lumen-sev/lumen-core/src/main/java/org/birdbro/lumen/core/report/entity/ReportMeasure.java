package org.birdbro.lumen.core.report.entity;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * One measurement row of {@link ReportSection} (specs/exam-report "Report Content
 * Model"): {@code code}/{@code label}/{@code unit}/{@code normal} are the
 * template-defined read-only anchors copied verbatim from the applied template
 * skeleton (the setting domain's RepTempMeasure shape), and {@code value} is the ONLY
 * operator-writable field. The value rides as its raw string (operator input may be a
 * decimal, a phrase, or empty) - the over-range validator parses it numerically when
 * a range normal asks for it, and never flags a non-numeric or blank value.
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public class ReportMeasure {

    /** 测量项可选锚 (the template's code anchor, optional per the retired UI input). */
    private String code;

    /** 显示名 (如 主动脉根部内径 - the template-defined anchor). */
    private String label;

    /** 单位 (可空 - the template-defined anchor). */
    private String unit;

    /** 正常范围 v2 tagged union (range/text/null - the template's anchor, verbatim). */
    private ReportMeasureNormal normal;

    /** 测量值 (the only operator-writable field - raw string, blank/phrase allowed). */
    private String value;
}
