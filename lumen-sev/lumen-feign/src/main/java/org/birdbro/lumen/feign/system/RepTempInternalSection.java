package org.birdbro.lumen.feign.system;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The INTERNAL report-template section on the Feign wire (us-report-workflow-sev batch
 * 4, task 4.1): one 节 of the template content mirrored from the archived model. The
 * section's per-section prose ({@code finding}) is deliberately NOT mirrored - the
 * report content model unified the prose home into the findings-level field (ruling
 * #9: 逐节文字输入撤场), so the consumer maps only {@code name} + {@code measures}
 * into the report skeleton; unknown wire keys are dropped, never a parse error.
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class RepTempInternalSection {

    /** 节名（自由文本）. */
    private String name;

    /** 测量项行（可空/可空数组 - 任何节可挂）. */
    private List<RepTempInternalMeasure> measures;
}
