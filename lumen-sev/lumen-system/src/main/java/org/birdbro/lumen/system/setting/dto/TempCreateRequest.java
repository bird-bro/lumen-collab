package org.birdbro.lumen.system.setting.dto;

import javax.validation.Valid;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import org.birdbro.lumen.system.setting.entity.RepTempContent;

/**
 * Template-node create request ({@code POST /api/v1/setting/rep-temps},
 * exam-setting-api): one tree node - directory (flag=0, content-free) or template
 * (flag=1, finding/impression). The scope rides {@code type}; for type=2 the OWNER
 * BINDING comes from the session, NEVER the request body (the
 * server-side-binding ruling). Carrying {@code content} (rep-temp-content-v3) turns
 * the row structured - the prose pair rides the columns for BOTH forms (the former
 * D1 forced-NULL is retired) and content on directories is refused (D8).
 *
 * @author birdbro
 */
@Data
public class TempCreateRequest {

    @ApiModelProperty("可见范围 (1 公共 / 2 个人, required)")
    @NotNull(message = "type 不能为空")
    private Integer type;

    @ApiModelProperty("检查类型 (dict 1024 value, required)")
    @NotBlank(message = "modality 不能为空")
    private String modality;

    @ApiModelProperty("节点类型 (0 目录 / 1 模板, required)")
    @NotNull(message = "flag 不能为空")
    private Integer flag;

    @ApiModelProperty("上级节点 (optional - null roots the tree)")
    private Integer upId;

    @ApiModelProperty("检查部位锚点 (optional - ONLY public folders flag=0/type=1 bind it; absent leaves unbound)")
    private Integer bodyId;

    @ApiModelProperty("名称 (required)")
    @NotBlank(message = "name 不能为空")
    private String name;

    @ApiModelProperty("影像学表现 (templates only)")
    private String finding;

    @ApiModelProperty("影像学意见 (templates only)")
    private String impression;

    @ApiModelProperty("结构化分节内容 (templates only; v3 测量骨架——分节行 finding/impression 两列照常存)")
    @Valid
    private RepTempContent content;
}
