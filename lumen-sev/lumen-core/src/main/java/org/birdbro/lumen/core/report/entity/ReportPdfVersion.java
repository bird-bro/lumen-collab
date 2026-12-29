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
 * One PDF-version row of a report instance (report-pdf-at-complete, design D1 -
 * the {@code exam_report_print_log} shape: ADDITIVE core entity landing in the
 * CONSUMER's department schema): one row per sign event (submit, incl. the
 * compound-print sign), 1-based version per instance - the report's change-history
 * chain for the cloud-report scenario. {@code pdf_url} + {@code archive_status}
 * record the pipeline's outcome AFTER the sign transaction commits - FAILED is a
 * NORMAL state, never a sign refusal; prior versions are immutable history.
 *
 * @author birdbro
 */
@TableName("exam_report_pdf_version")
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class ReportPdfVersion extends EntityBase {

    /** Archive outcome: the row waits for the after-commit pipeline. */
    public static final String ARCHIVE_PENDING = "PENDING";

    /** Archive outcome: the PDF landed under the upload tree and pdf_url carries it. */
    public static final String ARCHIVE_ARCHIVED = "ARCHIVED";

    /** Archive outcome: the sidecar/shell/config degraded - repair is a re-sign. */
    public static final String ARCHIVE_FAILED = "FAILED";

    /** Trigger source: the plain submit (完成报告 tile). */
    public static final String TRIGGER_SUBMIT = "SUBMIT";

    /** Trigger source: the sign step inside the compound 诊断中 print action. */
    public static final String TRIGGER_COMPOUND_PRINT = "COMPOUND_PRINT";

    /** Trigger source: the post-sign pathology result-section backfill. */
    public static final String TRIGGER_PATHOLOGY_BACKFILL = "PATHOLOGY_BACKFILL";

    /** Primary key, database auto-increment. */
    @TableId(value = "id", type = IdType.AUTO)
    private Integer id;

    /** The signed report row id (logical reference, no physical FK). */
    private Integer reportId;

    /** 1-based version per instance - next = max(version) + 1 inside the sign tx. */
    private Integer version;

    /** The archived PDF's fetch url (/profile/print-pdf/yyyy/MM/dd/*.pdf; NULL on fail). */
    private String pdfUrl;

    /** The archive outcome token (PENDING/ARCHIVED/FAILED). */
    private String archiveStatus;

    /** The sign-event source (SUBMIT / COMPOUND_PRINT). */
    private String triggerSource;

    /** The signing operator uid. */
    private Integer generatedBy;

    /** The sign moment. */
    private Date generatedTime;
}
