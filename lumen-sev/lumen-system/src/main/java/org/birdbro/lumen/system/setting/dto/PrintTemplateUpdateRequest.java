package org.birdbro.lumen.system.setting.dto;

import javax.validation.constraints.NotBlank;

import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * Print-template full-replace update request ({@code PUT
 * /api/v1/setting/print-templates/{id}}, report-print-template batch 1 task 1.3):
 * name/title/config/enable replace verbatim; the default flag is NOT editable
 * here (the explicit atomic switch endpoint owns it).
 *
 * @author birdbro
 */
@Data
public class PrintTemplateUpdateRequest {

    @ApiModelProperty("模板名称 (required)")
    @NotBlank(message = "name 不能为空")
    private String name;

    @ApiModelProperty("报告标题文本")
    private String title;

    @ApiModelProperty("布局配置 (jsonb; 缺省项由服务端归一化补齐)")
    private PrintTemplateConfig config;

    @ApiModelProperty("启用")
    private Integer enable;

    @ApiModelProperty("绑定的检查类型 (dict-1024 modality VALUE, e.g. US; null = 通用)")
    private String modality;
}
