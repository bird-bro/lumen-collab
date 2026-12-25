package org.birdbro.lumen.us.station.dto;

import java.util.Date;
import java.util.List;

import io.swagger.annotations.ApiModelProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import org.birdbro.lumen.core.exam.entity.ExamItemRef;
import org.birdbro.lumen.core.exam.entity.ExamOrderStatus;
import org.birdbro.lumen.core.exam.entity.ExamRegistrationType;
import org.birdbro.lumen.core.exam.entity.PatientSnapshot;

/**
 * The order-list view row (us-station-registration-sev task 3.2, design D6/D7; specs/us-station
 * "Order List" + "US Registration Extension" - the query path returns the extension): the
 * fields the 登记 page renders (accession, patient identity, item summary, state tag, 急诊
 * marker) plus the 1:1 US extension fields, flattened from the order document + the ext
 * row. Jsonb columns serialize as their natural payloads ({@link PatientSnapshot} object,
 * {@link ExamItemRef} array - never a double-encoded string, the kernel handler contract
 * holds on the read path too).
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class RegistrationOrderView {

    // ---- the order document ----

    @ApiModelProperty("检查单 id")
    private Integer orderId;

    @ApiModelProperty("检查号")
    private String accessionNo;

    @ApiModelProperty("状态（状态机词汇）")
    private ExamOrderStatus status;

    @ApiModelProperty("患者引用（patient 域 pat_uid）")
    private Integer patientUid;

    @ApiModelProperty("患者快照（jsonb）")
    private PatientSnapshot patientSnapshot;

    @ApiModelProperty("检查项目引用+名称快照（jsonb 数组）")
    private List<ExamItemRef> examItems;

    @ApiModelProperty("急诊标志")
    private Integer emgFlag;

    @ApiModelProperty("取消原因（取消分支携带）")
    private String cancelReason;

    @ApiModelProperty("创建时间（=登记时间：两种单据的登记都发生在建单那一刻）")
    @com.fasterxml.jackson.annotation.JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private Date createTime;

    @ApiModelProperty("登记人（建单操作人 uid；create_by 即登记人）")
    private Integer createBy;

    @ApiModelProperty("登记类别（服务端落值：WALK_IN 现场单 / PRE_REGISTERED 预登记）")
    private ExamRegistrationType registrationType;

    @ApiModelProperty("预登记时段锚点（null=现场单/无预约）")
    @com.fasterxml.jackson.annotation.JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private Date bookingTime;

    // ---- the exam-room pair (us-order-exam-room: the anchor stored, the name joined
    // at read time over the station's directory; a dangling id yields a null name) ----

    @ApiModelProperty("检查室锚点（存量行/历史单可空）")
    private Integer roomId;

    @ApiModelProperty("设备快照 id（登记/改单时检查室当时绑定的设备；2026-12-08 用户裁决——写时快照，绝不读时反查）")
    private Integer deviceId;

    @ApiModelProperty("设备快照名称（同上；房间未绑设备/存量行为 null）")
    private String deviceName;

    @ApiModelProperty("检查室名称（读取时按站内目录 join；目录缺失/房间已删回 null）")
    private String roomName;

    @ApiModelProperty("检查医生（登记人姓名，create_by 经系统内部用户目录批量解析；不可解析为 null，前端渲染 —）")
    private String registrarName;

    // ---- the exam-catalog pair (us-order-type-body-projection: the item ids are the
    // truth stored on the order, the 检查类型/检查部位 display projections join the
    // setting catalog at read time; unresolvable ids yield null) ----

    @ApiModelProperty("检查类型（exam_items 项目 id 经设置内部检查项目目录批量解析；不可解析为 null，前端渲染 —）")
    private String examType;

    @ApiModelProperty("检查部位（exam_items 项目 id 经设置内部检查项目目录批量解析；不可解析为 null，前端渲染 —）")
    private String examBody;

    // ---- the 1:1 US extension ----

    @ApiModelProperty("妊娠状态（US 扩展，无行时为 null）")
    private String pregnancyStatus;

    @ApiModelProperty("孕周（US 扩展，无行时为 null）")
    private Integer gestationalWeeks;

    @ApiModelProperty("备注（US 扩展，无行时为 null）")
    private String note;

    @ApiModelProperty("申请单号（HIS 携带原文；本地登记回填检查号）")
    private String applyNo;

    @ApiModelProperty("申请科室（HIS 开单科室，US 扩展，无行时为 null）")
    private String applyDept;

    @ApiModelProperty("申请医生（HIS 开单医生，US 扩展，无行时为 null）")
    private String applyDoctor;

    @ApiModelProperty("申请时间（HIS 开单时刻原文，US 扩展，无行时为 null）")
    private String applyTime;

    @ApiModelProperty("申请科室 id（预留锚点，US 扩展，无行时为 null）")
    private String applyDeptId;

    @ApiModelProperty("申请医生 id（预留锚点，US 扩展，无行时为 null）")
    private String applyDoctorId;
}
