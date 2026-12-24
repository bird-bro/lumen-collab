package org.birdbro.lumen.system.setting.dto;

import javax.validation.constraints.NotBlank;

import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * Print-template create request ({@code POST /api/v1/setting/print-templates},
 * report-print-template batch 1 task 1.3). The config rides the typed
 * {@link PrintTemplateConfig}; the normalizer clamps/defaults it server-side before
 * persisting. New templates are never default (the explicit switch endpoint owns
 * that flag).
 *
 * @author birdbro
 */
@Data
public class PrintTemplateSaveRequest {

    @ApiModelProperty("模板名称 (required)")
    @NotBlank(message = "name 不能为空")
    private String name;

    @ApiModelProperty("报告标题文本")
    private String title;

    @ApiModelProperty("布局配置 (jsonb; 缺省项由服务端归一化补齐)")
    private PrintTemplateConfig config;

    @ApiModelProperty("启用 (default 1)")
    private Integer enable;

    @ApiModelProperty("绑定的检查类型 (dict-1024 modality VALUE, e.g. US; 空 = 通用)")
    private String modality;
}
