package org.birdbro.lumen.core.exam.entity;

import java.util.Date;
import java.util.List;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

import org.birdbro.common.core.base.EntityBase;
import org.birdbro.lumen.core.exam.mapper.KernelJsonbTypeHandler;
import org.birdbro.lumen.core.exam.mapper.OperationFieldChangeListJsonbTypeHandler;
import org.birdbro.lumen.core.report.entity.ReportContent;

/**
 * One order-aggregate operation record - the order's FULL-LIFECYCLE LOG (user ruling
 * 2026-12-08: 登记/登记单修改/报告的 EVERY operation leaves a record - who did what
 * and when, 相当于日志; the signed recall/re-sign rows are the motivating case, never
 * the whole surface). Action tokens: REGISTER (登记落单) / AMEND (登记单修改) /
 * CANCEL (取消登记) / ENTER / REOPEN (the enter path, REOPEN = the signed recall with
 * detail = the previous signed status) / SAVE_DRAFT / SUBMIT / ABANDON / PASTE /
 * UNPIN / REORDER / CAPTURE / DELETE_CAPTURE / PATHOLOGY_BACKFILL. The operator rides {@code create_by}
 * (the audit meta-fill); the display name resolves through the system user directory
 * at read time - never stored. {@code reportId} is NULLABLE: the registration family
 * and the capture family write before any report row exists.
 *
 * <p>The entity lives in the kernel exam domain and maps to the CONSUMER's schema
 * table under the consumer's ledger (the vendored-DDL rule - {@code
 * us.exam_order_operation_log} here).</p>
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@TableName(value = "exam_order_operation_log", autoResultMap = true)
public class OrderOperationLog extends EntityBase {

    /** Primary key, database auto-increment. */
    @TableId(value = "id", type = IdType.AUTO)
    private Integer id;

    /** The order aggregate anchor. */
    private Integer orderId;

    /** The report instance the operation landed on (null outside the report family). */
    private Integer reportId;

    /** The operation token (REGISTER/AMEND/CANCEL/ENTER/REOPEN/SAVE_DRAFT/SUBMIT/ABANDON/PASTE/UNPIN/REORDER/CAPTURE/DELETE_CAPTURE). */
    private String action;

    /** The free-form detail (the recall's previous status, the capture file name, ...). */
    private String detail;

    /** Structured before/after field diffs (untruncated). */
    @TableField(typeHandler = OperationFieldChangeListJsonbTypeHandler.class)
    private List<OperationFieldChange> changes;

    /** Internal pre-reopen/signed report snapshot for net-diff computation across REOPEN -> SUBMIT. */
    @TableField(typeHandler = KernelJsonbTypeHandler.class)
    private ReportContent snapshot;

    /** The operation wall-clock moment. */
    private Date operateTime;
}
