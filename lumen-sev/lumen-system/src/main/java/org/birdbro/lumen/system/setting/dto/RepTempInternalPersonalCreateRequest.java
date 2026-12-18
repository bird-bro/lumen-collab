package org.birdbro.lumen.system.setting.dto;

import java.util.List;

import javax.validation.Valid;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import org.birdbro.lumen.system.setting.entity.RepTempSection;

/**
 * The INTERNAL personal report-template create request (us-template-personal-sev):
 * one private template leaf written on behalf of the US report surface. The owner
 * rides the machine request because the internal family has NO JWT session; the
 * caller resolves that identity from the report operator's JWT. Sections are
 * optional (prose rows), but a non-null list must be non-empty and valid v3 shape.
 *
 * @author birdbro
 */
@Data
public class RepTempInternalPersonalCreateRequest {

    @ApiModelProperty("归属人 uid (required; resolved by the calling service)")
    @NotNull(message = "ownerUid 不能为空")
    private Integer ownerUid;

    @ApiModelProperty("检查类型 (dict 1024 value, required)")
    @NotBlank(message = "modality 不能为空")
    private String modality;

    @ApiModelProperty("上级个人目录 (optional; null roots the personal tree)")
    private Integer upId;

    @ApiModelProperty("模板名称 (required)")
    @NotBlank(message = "name 不能为空")
    private String name;

    @ApiModelProperty("影像学表现 (可空)")
    private String finding;

    @ApiModelProperty("影像学意见 (可空)")
    private String impression;

    @ApiModelProperty("结构化分节骨架 (可空 = 纯散文模板; 非空必须为有效 v3 骨架)")
    @Valid
    private List<RepTempSection> sections;
}
