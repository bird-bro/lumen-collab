package org.birdbro.lumen.system.setting.dto;

import java.util.Date;

import io.swagger.annotations.ApiModelProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Print-template view ({@code /api/v1/setting/print-templates} list + get,
 * report-print-template batch 1 task 1.3; V65 re-anchor): the management list
 * answers the flat row + bound modality tokens + the audit pair (the 创建人/时间
 * column, the roles-page UID idiom); the detail read adds the full config.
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

    @ApiModelProperty("启用 (0/1)")
    private Integer enable;

    @ApiModelProperty("绑定的检查类型 (dict-1024 modality VALUE, e.g. US; null = 通用)")
    private String modality;

    @ApiModelProperty("创建人 UID")
    private Integer createBy;

    @ApiModelProperty("创建时间")
    private Date createTime;

    @ApiModelProperty("布局配置 (仅详情读取携带)")
    private PrintTemplateConfig config;
}
