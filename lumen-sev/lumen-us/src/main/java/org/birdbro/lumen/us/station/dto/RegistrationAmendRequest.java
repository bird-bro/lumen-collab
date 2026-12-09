package org.birdbro.lumen.us.station.dto;

import java.util.Date;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;

import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import org.birdbro.lumen.core.exam.entity.ExamItemRef;
import org.birdbro.lumen.us.station.entity.UsRegistrationExt;

/**
 * The US registration-order amendment body (us-order-edit-sev tasks 2.2/2.3, design
 * D3; specs/us-station ADDED "Registration Order Amendment"): the DESK-OWNED facts
 * only - the 检查项目 references (kernel {@link ExamItemRef} shape, FULL replacement,
 * each with its modality token), the required exam-room anchor (validated server-side
 * like creation), the nullable slot anchor ({@code null} = 清约, no slot validation
 * runs; a strictly-future time runs the create path's capacity dance), the emergency
 * flag, and the US extension block (1:1 full-replace). And NOTHING else: no resolve
 * block, no demographics - the missing fields ARE the contract. Identity-bearing
 * payload keys have no field to bind to (the stored {@code patient_uid} / snapshot
 * are unreachable from this surface; identity corrections ride the patient domain's
 * archive-correction page), and the entry category {@code registrationType} has no
 * channel in either - it re-derives SERVER-SIDE from the final booking time.
 *
 * @author birdbro
 */
@Data
public class RegistrationAmendRequest {

    @ApiModelProperty("检查项目引用+名称快照（全量替换，每项携模态 token；空列表拒绝）")
    private List<ExamItemRef> examItems;

    @ApiModelProperty("检查室（必填；服务端校验存在+启用+属于本站科室，与创建同一道闸）")
    private Integer roomId;

    @ApiModelProperty("预登记时段锚点（可空；null=清约转现场，未来时段=补约并参与容量校验）")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private Date bookingTime;

    @ApiModelProperty("急诊标志（缺省 0）")
    private Integer emgFlag;

    @ApiModelProperty("US 扩展块（妊娠状态/孕周/备注/申请三元组，1:1 全量更新；缺省=不动 ext）")
    private UsRegistrationExt ext;

    @ApiModelProperty("患者快照补丁（可空=不动快照；2026-12-08 信息修改写回——EIS ModifyInfoDialog 形态，字段级 NULL 忽略合并）")
    private UsPatientSnapshotPatch patientSnapshot;
}
