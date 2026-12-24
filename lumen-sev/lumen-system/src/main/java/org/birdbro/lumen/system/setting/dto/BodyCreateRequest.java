package org.birdbro.lumen.system.setting.dto;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * Body create request ({@code POST /api/v1/setting/exam-bodies}, reshaped by
 * body-tree-unify): a body is a pure-tree node - {@code upId} is the optional parent
 * (same modality, service-enforced; zero physical FKs).
 *
 * @author birdbro
 */
@Data
public class BodyCreateRequest {

    @ApiModelProperty("检查类型 (dict 1024 value)")
    @NotBlank(message = "modality 不能为空")
    private String modality;

    @ApiModelProperty("上级部位 (optional, must be a body of the same modality)")
    private Integer upId;

    @ApiModelProperty("部位名称 (required)")
    @NotBlank(message = "name 不能为空")
    private String name;

    @ApiModelProperty("部位编码 (optional)")
    private String code;

    @ApiModelProperty("部位token (optional - the DICOM Body Part Examined defined "
            + "term, e.g. CHEST/ABDOMEN/LSPINE, the device-recognized term)")
    private String deviceBodyPart;

    @ApiModelProperty("排序")
    private Integer sort;

    @ApiModelProperty("启用 (dict 1000 codes, required)")
    @NotNull(message = "enable 不能为空")
    private Integer enable;

    @ApiModelProperty("备注 (optional)")
    private String remark;
}
