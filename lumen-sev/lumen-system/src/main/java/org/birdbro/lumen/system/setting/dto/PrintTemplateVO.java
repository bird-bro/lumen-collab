package org.birdbro.lumen.system.setting.dto;

import java.util.List;

import io.swagger.annotations.ApiModelProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Print-template view ({@code /api/v1/setting/print-templates} list + get,
 * report-print-template batch 1 task 1.3): the management list answers the flat
 * row + bound type ids (config null); the detail read adds the full config.
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class PrintTemplateVO {

    @ApiModelProperty("模板 id")
    private Integer id;

    @ApiModelProperty("模板名称")
    private String name;

    @ApiModelProperty("报告标题文本")
    private String title;

    @ApiModelProperty("默认模板 (0/1)")
    private Integer isDefault;

    @ApiModelProperty("启用 (0/1)")
    private Integer enable;

    @ApiModelProperty("绑定的检查类型 id 集")
    private List<Integer> typeIds;

    @ApiModelProperty("布局配置 (仅详情读取携带)")
    private PrintTemplateConfig config;
}
