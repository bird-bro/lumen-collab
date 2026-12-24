package org.birdbro.lumen.feign.system;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The INTERNAL report-template measure on the Feign wire (us-report-workflow-sev batch
 * 4, task 4.1): one template measure row mirrored from the archived rep-template model
 * - {@code code} optional (the UI retired the input, legacy rows nullable),
 * {@code label} required, {@code unit} an optional phrase, {@code normal} the v2
 * tagged union (nullable).
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class RepTempInternalMeasure {

    /** 测量项可选锚（存量保留,API 直写可带）. */
    private String code;

    /** 显示名（如 主动脉根部内径）. */
    private String label;

    /** 单位（可空）. */
    private String unit;

    /** 正常范围 v2 tagged union（range/text/null,可空）. */
    private RepTempInternalNormal normal;
}
