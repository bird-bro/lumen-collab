package org.birdbro.lumen.core.report.dto;

import java.util.Date;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The print log's latest-row read face (report-print-template batch 6 task 6.1;
 * specs/exam-report "Report Print Action and Archive": the latest archive URL is
 * readable with the log): the toolbar's download entry reads exactly these three
 * fields - {@code pdfUrl} null until the after-commit pipeline lands the PDF, a
 * FAILED row recording the honest failure instead. Null view = no log row yet
 * (the client hides the entry, 没有数据不要显示).
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ReportPrintLogView {

    /** The archived PDF's fetch url (NULL on PENDING/FAILED - the honest absence). */
    private String pdfUrl;

    /** The archive outcome token (PENDING/ARCHIVED/FAILED). */
    private String archiveStatus;

    /** The print moment (the log row's print_time). */
    private Date printTime;
}
