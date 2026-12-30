package org.birdbro.lumen.core.report.entity;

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
import org.birdbro.lumen.core.exam.mapper.ItemIdListJsonbTypeHandler;
import org.birdbro.lumen.core.exam.mapper.KernelJsonbTypeHandler;

/**
 * The per-order report instance (specs/exam-report "Report Instance Lifecycle";
 * us-report-workflow-sev batch 1 tasks 1.1/1.2 - the {@code exam_report_document} row, one per
 * order, the US service's ledger): the jsonb content document (typed through the
 * kernel's Types.OTHER jsonb handler - real jsonb, never a double-encoded quoted
 * scalar), the KERNEL status token TEXT (REGISTERED/IN_EXAM/IN_DIAGNOSIS/COMPLETED/
 * PRINTED - the instance never stores a cancel token of its own; the lifecycle
 * transitions ride the order's exam-order state machine in later batches), the
 * enter-lock pair ({@code lock_owner_uid}/{@code lock_at} - the single-owner enter
 * lock, the design's conditional-UPDATE implementation), and the submit-sign pair
 * ({@code signed_by} = 报告医师, {@code signed_at} = 诊断时间 - US one-level 提交即签,
 * no audit chain). The instance SURVIVES abandon (the report and its captured files
 * live on for the next enter).
 *
 * <p>The entity lives in the kernel report domain and maps to the CONSUMER's schema
 * table under the consumer's ledger (the vendored-DDL rule - {@code us.exam_report_document}
 * here).</p>
 *
 * @author birdbro
 */
@TableName(value = "exam_report_document", autoResultMap = true)
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class ReportInstance extends EntityBase {

    /** Primary key, database auto-increment. */
    @TableId(value = "id", type = IdType.AUTO)
    private Integer id;

    /** The owning order id (K rows per order under the coverage partition - logical reference, no physical FK). */
    private Integer orderId;

    /**
     * The coverage partition - the exam-item ids this row covers, together partitioning
     * the order's exam items exactly once (report-partition, 2026-12-30).
     */
    @TableField(typeHandler = ItemIdListJsonbTypeHandler.class)
    private List<Integer> itemIds;

    /**
     * The owning status row (exam_report.id, logical reference no FK - report-partition
     * task 4): one document row per status row; the per-row lock and sign statements
     * key on this link (the former order-based 1:1 retired with the partition).
     */
    private Integer reportId;

    /**
     * The v1 content document (sections/measures/normals/values + findingsText +
     * impression) - the typed jsonb projection, verbatim persistence.
     */
    @TableField(typeHandler = KernelJsonbTypeHandler.class)
    private ReportContent content;

    /**
     * The kernel status token text (REGISTERED/IN_EXAM/IN_DIAGNOSIS/COMPLETED/PRINTED)
     * - the report-instance mirror of the order machine, never a cancel token.
     */
    private String status;

    /** The enter-lock owner uid (NULL = the lock is free). */
    private Integer lockOwnerUid;

    /** The lock acquisition moment (the identity a lock-conflict error carries). */
    private Date lockAt;

    /** 报告医师 uid (the submitting operator - submit = sign, 提交即签). */
    private Integer signedBy;

    /** 记录医生 uid (the explicit report-workbench selection; NULL = no explicit pick,
     * submit falls back to the submitting operator, abandon clears it). */
    private Integer recordBy;

    /** 诊断时间 (the submit moment). */
    private Date signedAt;

    /**
     * The applied writing-template id (report-print-template batch 3, design D4 - the
     * print-resolution chain's input: repTempId → writing template → directory → bound
     * template; free-written reports leave it NULL and resolve the default template).
     * Recorded ADDITIVELY on the draft save; re-applying a template overwrites it.
     */
    private Integer repTempId;

    /** The composited body-map snapshot url (frontend upload; null = no sketch). */
    private String sketchUrl;

    /** The selected endoscope device id (镜号; null = unset). */
    private Integer scopeDeviceId;

    /** The 镜号 display snapshot 「设备名（型号）」 at selection time. */
    private String scopeDeviceText;
}
