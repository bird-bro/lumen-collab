package org.birdbro.lumen.core.report.entity;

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
 * One row of the ordered formal paste set (报告贴图; specs/exam-report "Report Image
 * Paste and Ordering"; us-report-workflow-sev batch 1 tasks 1.1/1.2 - the
 * {@code exam_report_image} row): pasted from the capture staging pool, idempotent per
 * the (capture_file_id, report_id) pair (the live-row partial unique index), carrying
 * the {@code number_no} sequence that drives the future print layout (user ruling #5
 * - the paper image strip and the side panel consume the one list). Unpinning removes
 * the row WITHOUT deleting the staged source file.
 *
 * @author birdbro
 */
@TableName("exam_report_image")
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class ReportImage extends EntityBase {

    /** Primary key, database auto-increment. */
    @TableId(value = "id", type = IdType.AUTO)
    private Integer id;

    /** The owning report row id (logical reference). */
    private Integer reportId;

    /** The staged source file id (the paste idempotence pair - logical reference). */
    private Integer captureFileId;

    /** The image fetch url (carried over from the staged file). */
    private String url;

    /** The print-layout sequence (1..N, the drag-reorder write-back). */
    private Integer numberNo;

    /** The pasted-time lesion-tag name snapshot (null = 不标记). */
    private String lesionTagName;

    /** The pasted-time lesion-tag color token snapshot. */
    private String lesionTagColor;

    /** The dot x percent (0-100, snapshot). */
    private java.math.BigDecimal lesionCoordX;

    /** The dot y percent (0-100, snapshot). */
    private java.math.BigDecimal lesionCoordY;
}
