package org.birdbro.lumen.core.report.dto;

import java.util.Date;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The live critical-value event's HTTP face (us-report-critical-value-sev). The display
 * text is the report-time snapshot; audit pairs ride the state rather than a separate log
 * read.
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ReportCriticalValueView {
    private Integer id;
    private String criticalText;
    private String status;
    private Integer reportedBy;
    private Date reportedAt;
    private Integer confirmedBy;
    private Date confirmedAt;
    private Integer cancelledBy;
    private Date cancelledAt;
}
