package org.birdbro.lumen.us.station.dto;

import io.swagger.annotations.ApiModelProperty;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import org.birdbro.lumen.core.station.dto.RegistrationOrderView;

/**
 * The US order view: the shared kernel view plus the 1:1 US extension fields
 * (workstation-station-kernel-sev design D3 - the US view subclass serializes the
 * existing flattened ext shape; the wire contract is unchanged, 无行时 null).
 * Filled by the US {@code StationRegistrationExtPort} implementation.
 *
 * @author birdbro
 */
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class UsRegistrationOrderView extends RegistrationOrderView {

    @ApiModelProperty("妊娠状态（US 扩展，无行时为 null）")
    private String pregnancyStatus;

    @ApiModelProperty("孕周（US 扩展，无行时为 null）")
    private Integer gestationalWeeks;

    @ApiModelProperty("备注（US 扩展，无行时为 null）")
    private String note;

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
