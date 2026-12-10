package org.birdbro.lumen.us.report.dto;

import java.util.Date;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The PDF archive's latest-version read face (report-pdf-at-complete, task 3.2;
 * specs/exam-report "Versioned PDF Archive"): the toolbar's download entry reads the
 * newest ARCHIVED version - null view = nothing archived yet (never signed, or every
 * version FAILED) and the client hides the entry (没有数据不要显示).
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ReportPdfVersionLatest {

    /** 1-based version per instance (the change-history chain's position). */
    private Integer version;

    /** The archive outcome token (always ARCHIVED on this read - FAILED/PENDING answer null). */
    private String archiveStatus;

    /** The archived PDF's fetch url. */
    private String pdfUrl;

    /** The sign moment (the version row's generated_time). */
    private Date generatedTime;
}
