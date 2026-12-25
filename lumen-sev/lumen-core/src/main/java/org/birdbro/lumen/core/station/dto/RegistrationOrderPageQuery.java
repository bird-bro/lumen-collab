package org.birdbro.lumen.us.station.dto;

import java.util.Date;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;

import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

import org.birdbro.framework.config.PageSizeConfig;

/**
 * The order page query (us-station-registration-sev task 3.2, design D6; widened by
 * us-registration-redesign-api design D4 - the 拍板 03-B RCP∪EIS wide-table union, the
 * two-state workbench's query row; widened again by us-order-query-extend-2, 2026-11-30):
 * status MULTI-select (comma-separated IN semantics; empty = all), accession 检查号
 * substring, the patient-name substring (jsonb snapshot name), the patient-id exact /
 * patient-source MULTI-select IN / card-no exact snapshot conditions, the exam-item name
 * fuzzy (per-element over the exam_items jsonb array), the 检查室 MULTI-select IN-set
 * (roomId, us-order-query-extend 拍板 04-A widened to the set), the 检查时间 range bound
 * on the exam-time anchor COALESCE(booking_time, create_time) (us-order-query-extend 拍板
 * 05-A — 现场单 anchor the registration moment, 预登记单 anchor their booked slot; the
 * param names are unchanged), the 登记时间 range bounding create_time (the audit
 * registration moment), the 报告医生/报告时间 truthful-empty placeholders (the params
 * BIND; no order carries a report source yet — either filter honestly matches ZERO rows
 * until the report-workflow proposal swaps the predicate onto the real columns), the
 * 申请时间 date-level range over the ext apply_time varchar free text (the first 10
 * regex-guarded characters cast to a date; malformed/blank rows silently exclude — the
 * param family hisApply* because the applyTime* names stay owned by the 检查时间
 * anchor), and the 申请医生/申请科室 contains filters over the ext varchar columns.
 * {@code deleted = 0} rides the framework {@code @TableLogic}.
 *
 * @author birdbro
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class RegistrationOrderPageQuery extends PageSizeConfig {

    @ApiModelProperty("状态多选（逗号分隔，IN 语义；空=全部。BOOKED/REGISTERED/IN_PROGRESS/COMPLETED/BOOKING_CANCELLED/CANCELLED）")
    private List<org.birdbro.lumen.core.exam.entity.ExamOrderStatus> status;

    @ApiModelProperty("检查号包含过滤（LIKE contains）")
    private String accessionNo;

    @ApiModelProperty("患者姓名包含过滤（jsonb 快照 name，LIKE contains）")
    private String patientName;

    @ApiModelProperty("患者影像号精确过滤（jsonb 快照 patId）")
    private String patientId;

    @ApiModelProperty("患者来源多选（逗号分隔，IN 语义，jsonb 快照 patientSource；空=全部）")
    private List<String> patientSource;

    @ApiModelProperty("就诊卡号精确过滤（jsonb 快照 cardNo）")
    private String cardNo;

    @ApiModelProperty("检查项目名称模糊过滤（exam_items jsonb 数组逐元素 itemName LIKE contains）")
    private String examItemName;

    @ApiModelProperty("检查室多选（逗号分隔，IN 语义，exam_order.room_id；空=全部。us-order-query-extend 拍板 04-A 多选化）")
    private List<Integer> roomId;

    /**
     * The rail quick-search (user ruling 2026-11-26): ONE text box OR-matching the
     * identity handles - patient name, accession (检查号; the v1 影像号 rides the
     * accession family), snapshot patId/cardNo - AND-composed with the other wide
     * conditions as usual.
     *
     * <p>Placement note (2026-11-26, the exam-room session's mechanical fix on the
     * rail-quick-search slice's behalf): the field originally landed BETWEEN
     * applyTimeStart's annotations and the field itself, silently re-binding
     * {@code @DateTimeFormat}/{@code @ApiModelProperty} to {@code keyword} and
     * stripping {@code applyTimeStart} of its date-binding metadata (the
     * applyTimeRange test went red). The annotations are back on their field.</p>
     */
    private String keyword;

    @ApiModelProperty("检查时间起（=exam-time 锚点 COALESCE(booking_time, create_time)，含；参数名沿用）")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date applyTimeStart;

    @ApiModelProperty("检查时间止（=exam-time 锚点 COALESCE(booking_time, create_time)，含；参数名沿用）")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date applyTimeEnd;

    @ApiModelProperty("登记时间起（exam_order.create_time，含；us-order-query-extend-2）")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date createTimeStart;

    @ApiModelProperty("登记时间止（exam_order.create_time，含；us-order-query-extend-2）")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date createTimeEnd;

    @ApiModelProperty("报告医生包含过滤（报告工作流落地前的诚实空占位——任何报告条件真实匹配 0 行）")
    private String reportDoc;

    @ApiModelProperty("报告时间起（报告工作流落地前的诚实空占位）")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date reportTimeStart;

    @ApiModelProperty("报告时间止（报告工作流落地前的诚实空占位）")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date reportTimeEnd;

    @ApiModelProperty("申请时间起（ext.apply_time 前 10 字符日期级 cast，含；畸形/空白行静默排除；参数族 hisApply*，applyTime* 归检查时间锚点）")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date hisApplyTimeStart;

    @ApiModelProperty("申请时间止（ext.apply_time 前 10 字符日期级 cast，含）")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date hisApplyTimeEnd;

    @ApiModelProperty("申请医生包含过滤（ext.apply_doctor，LIKE contains；HIS 自由文本）")
    private String hisApplyDoctor;

    @ApiModelProperty("申请科室包含过滤（ext.apply_dept，LIKE contains；HIS 自由文本）")
    private String hisApplyDept;
}
