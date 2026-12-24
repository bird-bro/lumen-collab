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
import org.birdbro.lumen.core.exam.mapper.ExamItemRefListJsonbTypeHandler;
import org.birdbro.lumen.core.exam.mapper.KernelJsonbTypeHandler;

/**
 * The order DOCUMENT - the aggregate root (spec exam-workflow-kernel "Exam-Order
 * Aggregate"; the anti-god-table split of EIS's 78-field order_info: 编号段/状态段/
 * 申请段/取消段 live here, exam execution and the report are separate 1:1 members, and
 * the patient reference rides {@code patient_uid} NOT NULL + the jsonb snapshot).
 * Department-specific fields are deliberately absent (they belong to department
 * services or their extension columns).
 *
 * @author birdbro
 */
@TableName(value = "exam_order", autoResultMap = true)
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class ExamOrder extends EntityBase {

    /** Primary key, database auto-increment. */
    @TableId(value = "id", type = IdType.AUTO)
    private Integer id;

    /** 检查号 accession (kernel-issued through the exam-side numbering issuer). */
    private String accessionNo;

    /** 预约号 (walk-in orders carry none). */
    private String bookingNo;

    /**
     * 检查时间锚点 (us-walkin-exam-anchor, user ruling 2026-12-01: the FIXED 检查时间
     * column - the diagnosis worklist queries this column directly, never a COALESCE
     * with create_time): TOTAL after the ruling - the walk-in create branch stamps the
     * registration moment (the create_time instant), the pre-registration branch the
     * requested slot, the amendment's 清约 re-stamps create_time (never NULL again),
     * and the department ledger's migration backfilled the legacy NULLs. The slot
     * capacity counts (create + amend + the slot-options picker) EXCLUDE
     * {@code registration_type} WALK_IN rows in exchange - the anchor is the
     * registration moment, never a booked slot (the pre-ruling "walk-in NULL occupies
     * no slot" semantics rides the CATEGORY now). The slot count query stays the
     * department service's (design D2) - the kernel holds no index on it.
     */
    private Date bookingTime;

    /**
     * 登记类别 (us-prereg-as-registered; user ruling 2026-11-24 预约=预登记): the
     * entry category stamped SERVER-SIDE by the create branch - WALK_IN 现场单 /
     * PRE_REGISTERED 预登记 - never accepted from a client body. The queue system
     * (排队叫号) discriminates on this column, not on booking_time null-ness.
     */
    private ExamRegistrationType registrationType;

    /**
     * 检查室锚点 (us-order-exam-room; user ruling 2026-11-26): WHERE the exam happens,
     * chosen at creation and stamped on BOTH entry branches (预约时选房 for
     * pre-registered orders, 现场选房 for walk-ins) - never derived. Nullable by
     * design: no natural default and no legacy backfill; the CREATE-TIME requirement
     * (a room must be supplied and validated) is the registering service's surface
     * rule, not a column rule - legacy rows read NULL and still load.
     */
    private Integer roomId;

    /**
     * 设备快照 (user ruling 2026-12-08): WHICH device the room carried at the last
     * registration/amend - snapshotted at WRITE time, never read-time joined (a
     * room's device binding is mutable; a live join would rewrite history). Nullable
     * by design: an unbound room and legacy rows read NULL.
     */
    private Integer deviceId;

    /** The snapshotted device's display name (denormalized for the read views). */
    private String deviceName;

    /**
     * 申请单号 (independent number: HIS-brought verbatim; RIS-side orders backfill
     * = the accession at registration - same VALUE, own column; EIS-aligned).
     */
    private String applyNo;

    /** HIS 侧单据标识. */
    private String hisId;

    /** 申请渠道 (LOCAL default; REMOTE reserved, not yet enabled). */
    private ExamChannel channel;

    /** 文档状态机状态 (written ONLY through the state-machine transition service). */
    private ExamOrderStatus status;

    /** Patient reference - the patient domain's pat_uid, NOT NULL (decision #3). */
    private Integer patientUid;

    /** jsonb 患者快照 (decision #4; refreshed only while the report is not issued). */
    @TableField(typeHandler = KernelJsonbTypeHandler.class)
    private PatientSnapshot patientSnapshot;

    /**
     * 检查项目引用+名称快照 (kernel holds references + snapshots, not the catalog).
     * Reads go through the TYPED list handler (the raw {@code List.class} parse loses
     * the element type and hands back maps - the modality-scope derivation is the
     * kernel's first typed element accessor).
     */
    @TableField(typeHandler = ExamItemRefListJsonbTypeHandler.class)
    private List<ExamItemRef> examItems;

    /** 急诊标志 (display/notification only, the EIS semantics). */
    private Integer emgFlag;

    /** 取消原因 (cancel branches). */
    private String cancelReason;
}
