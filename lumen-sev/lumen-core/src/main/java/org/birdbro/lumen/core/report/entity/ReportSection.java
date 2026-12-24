package org.birdbro.lumen.core.report.entity;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * One section of {@link ReportContent} (specs/exam-report "Report Content Model"): the
 * template-riding free-text 节名 anchor plus the section's optional measurement rows.
 * The report content section carries NO per-section prose field (ruling #9 - the
 * findings text lives on {@link ReportContent#getFindingsText()}); measures may be
 * absent verbatim (a bare section round-trips with {@code null} measures, never []).
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public class ReportSection {

    /** 节名 (free text, template-owned - no organ/part vocabulary binding). */
    private String name;

    /** 测量项行 (可空/可空数组 - the template-defined rows, value is operator-writable). */
    private List<ReportMeasure> measures;
}
