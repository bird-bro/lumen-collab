package org.birdbro.lumen.us.station.dto;

import java.util.Date;

import io.swagger.annotations.ApiModelProperty;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import org.birdbro.lumen.core.station.dto.RegistrationOrderPageQuery;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * The US order-page query: the shared kernel query plus the HIS extension query
 * family (workstation-station-kernel-sev design D3; us-order-query-extend-2). The
 * hisApply* conditions bind against {@code us_registration_ext} through the
 * {@code StationRegistrationExtPort} contribution - the param names are unchanged.
 *
 * @author birdbro
 */
@Data
@EqualsAndHashCode(callSuper = false)
@ToString(callSuper = true)
public class UsRegistrationOrderPageQuery extends RegistrationOrderPageQuery {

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
