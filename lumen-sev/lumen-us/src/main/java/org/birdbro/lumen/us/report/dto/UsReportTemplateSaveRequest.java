package org.birdbro.lumen.us.report.dto;

import java.util.List;

import javax.validation.constraints.NotBlank;

import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import org.birdbro.lumen.feign.system.RepTempInternalSection;

/**
 * The US report surface's save-template request (us-template-personal-sev): one
 * PRIVATE template leaf derived from the current report. The owner is never part of
 * this request - the service derives it from the JWT. Sections are the measurement
 * skeleton only; operator-entered values are stripped by the client.
 *
 * @author birdbro
 */
@Data
public class UsReportTemplateSaveRequest {

    @ApiModelProperty("检查类型 (dict 1024 value, required; the US page sends US)")
    @NotBlank(message = "modality 不能为空")
    private String modality;

    @ApiModelProperty("模板名称 (required)")
    @NotBlank(message = "name 不能为空")
    private String name;

    @ApiModelProperty("上级个人目录 (optional; null roots the personal tree)")
    private Integer upId;

    @ApiModelProperty("影像学所见 (可空)")
    private String finding;

    @ApiModelProperty("影像学意见 (可空)")
    private String impression;

    @ApiModelProperty("结构化分节骨架 (可空 = 纯散文模板; 非空必须为有效 v3 骨架)")
    private List<RepTempInternalSection> sections;
}
