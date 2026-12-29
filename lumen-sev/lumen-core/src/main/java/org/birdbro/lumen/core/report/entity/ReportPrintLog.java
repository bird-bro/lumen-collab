package org.birdbro.lumen.core.report.entity;

import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

import org.birdbro.common.core.base.EntityBase;

/**
 * One print-log row of a signed report (specs/exam-report "Report Print Action and
 * Archive"; report-print-template batch 3 task 3.1, design D5 - the ADDITIVE core
 * entity landing in the CONSUMER's department schema, the {@code exam_report_image}
 * shape): one row per print action (resolved template id, operator, print time);
 * {@code pdf_url} + {@code archive_status} record the PDF pipeline's outcome. The
 * archive is runtime-optional (design D2): the row is born {@link #ARCHIVE_PENDING}
 * and settles ARCHIVED or FAILED AFTER the print transaction commits - FAILED is a
 * NORMAL state, never a print refusal.
 *
 * @author birdbro
 */
@TableName("exam_report_print_log")
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class ReportPrintLog extends EntityBase {

    /** Archive outcome: the row waits for the after-commit pipeline. */
    public static final String ARCHIVE_PENDING = "PENDING";

    /** Archive outcome: the PDF landed under the upload tree and pdf_url carries it. */
    public static final String ARCHIVE_ARCHIVED = "ARCHIVED";

    /** Archive outcome: the sidecar/shell/config degraded - a later print regenerates. */
    public static final String ARCHIVE_FAILED = "FAILED";

    /** Primary key, database auto-increment. */
    @TableId(value = "id", type = IdType.AUTO)
    private Integer id;

    /** The printed report row id (logical reference, no physical FK). */
    private Integer reportId;

    /** The resolved print-template id (the binding chain's answer; NULL on degrade). */
    private Integer templateId;

    /** The archived PDF's fetch url (/profile/print-pdf/yyyy/MM/dd/*.pdf; NULL on fail). */
    private String pdfUrl;

    /** The archive outcome token (PENDING/ARCHIVED/FAILED). */
    private String archiveStatus;

    /** The printing operator uid. */
    private Integer printBy;

    /** The print moment. */
    private Date printTime;
}
