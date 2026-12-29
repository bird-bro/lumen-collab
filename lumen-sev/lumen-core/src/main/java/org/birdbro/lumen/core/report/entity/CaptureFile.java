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
 * One row of the capture staging pool (采图临时池, the EIS order_file staging
 * counterpart; specs/exam-report "Capture Staging Pool"; us-report-workflow-sev batch
 * 1 tasks 1.1/1.2 - the {@code exam_capture_file} row): camera-captured frames and
 * uploads collected per order BEFORE they become report images (the two-段式 ruling
 * #4). Created/listed/deleted on the 免锁旁路 - staging never requires or touches the
 * report lock (the pre-registration capture path works from the queue), and staging
 * files survive abandon and re-enter.
 *
 * @author birdbro
 */
@TableName("exam_capture_file")
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class CaptureFile extends EntityBase {

    /** Primary key, database auto-increment. */
    @TableId(value = "id", type = IdType.AUTO)
    private Integer id;

    /** The owning order id (logical reference, no FK). */
    private Integer orderId;

    /** The fetch url of the staged frame/upload. */
    private String url;

    /** The mime type (image/png, image/jpeg, or video/webm). */
    private String mime;

    /** The original display name. */
    private String fileName;

    /** The client retry key for a recorded Blob; null for ordinary image uploads. */
    private String uploadId;
}
