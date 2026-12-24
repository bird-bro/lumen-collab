package org.birdbro.lumen.system.setting.dto;

import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.birdbro.framework.config.PageSizeConfig;

/**
 * Item table query ({@code GET /api/v1/setting/exam-items/page}): modality-scoped with
 * the 名称/编码 keyword. The former 部位分组 filter retired with the group layer
 * (body-tree-unify - selection rides the keyword + 检查类型 filters and the tree
 * picker). No 常用项目 filter - the flag stays a per-row fact for the drawer switch,
 * never a list filter (exam-item-common-filter-drop, 2026-11-16).
 *
 * @author birdbro
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class ItemPageQuery extends PageSizeConfig {

    @ApiModelProperty("检查类型 (dict 1024 value, required)")
    private String modality;

    @ApiModelProperty("关键字, matched against item name or code")
    private String keyword;
}
