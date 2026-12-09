package org.birdbro.lumen.system.setting.dto;

import java.util.List;

import javax.validation.constraints.NotNull;

import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * Exam-type binding full-replace request ({@code PUT
 * /api/v1/setting/print-templates/{id}/bindings}, report-print-template batch 1
 * task 1.4): the submitted exam-type id set REPLACES the template's bindings
 * (RoleService binding family precedent); uniqueness per type is enforced and a
 * conflict names the holding template. An empty set unbinds all.
 *
 * @author birdbro
 */
@Data
public class BindingReplaceRequest {

    @ApiModelProperty("检查类型 id 集 (rep_temp 目录行; 全替换语义)")
    @NotNull(message = "typeIds 不能为空")
    private List<Integer> typeIds;
}
