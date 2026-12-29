package org.birdbro.lumen.core.report.dto;

import java.util.Date;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The PDF archive's latest-version read face (report-pdf-at-complete task 3.2;
 * pdf-archive-latest-pending re-anchors it on the newest row; specs/exam-report
 * "Versioned PDF Archive"): the newest version row of ANY archive status — the
 * view's fields come from that ONE row, never an older ARCHIVED substitute. A null
 * view = no version rows at all (never signed); a non-ARCHIVED newest row answers
 * a null pdfUrl and the client keeps the download hidden (没有数据不要显示).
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

    /** The newest row's archive token (PENDING / ARCHIVED / FAILED). */
    private String archiveStatus;

    /** The archived PDF's fetch url — null unless the newest row is ARCHIVED. */
    private String pdfUrl;

    /** The sign moment (the version row's generated_time). */
    private Date generatedTime;
}
