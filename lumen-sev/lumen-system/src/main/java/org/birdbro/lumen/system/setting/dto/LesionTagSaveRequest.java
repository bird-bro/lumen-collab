package org.birdbro.lumen.system.setting.dto;

import java.math.BigDecimal;

import javax.validation.constraints.DecimalMax;
import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

import io.swagger.annotations.ApiModelProperty;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The lesion-tag create/update body.
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class LesionTagSaveRequest {

    @ApiModelProperty("部位 id")
    @NotNull(message = "bodyId 不能为空")
    private Integer bodyId;

    @ApiModelProperty("标签名")
    @NotBlank(message = "tagName 不能为空")
    private String tagName;

    @ApiModelProperty("颜色 token: BLUE/GREEN/AMBER")
    @NotBlank(message = "tagColor 不能为空")
    private String tagColor;

    @ApiModelProperty("x 百分比 0-100")
    @NotNull(message = "coordX 不能为空")
    @DecimalMin(value = "0", message = "coordX 必须在 0-100")
    @DecimalMax(value = "100", message = "coordX 必须在 0-100")
    private BigDecimal coordX;

    @ApiModelProperty("y 百分比 0-100")
    @NotNull(message = "coordY 不能为空")
    @DecimalMin(value = "0", message = "coordY 必须在 0-100")
    @DecimalMax(value = "100", message = "coordY 必须在 0-100")
    private BigDecimal coordY;

    @ApiModelProperty("排序")
    @NotNull(message = "sortNo 不能为空")
    private Integer sortNo;
}
