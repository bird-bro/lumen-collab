package org.birdbro.lumen.system.setting.dto;

import lombok.Data;
import lombok.EqualsAndHashCode;

import org.birdbro.lumen.system.setting.entity.ExamItem;

/**
 * Item view ({@code GET /api/v1/setting/exam-items/page|/{id}}): the item entity
 * flattened with the SERVER-RESOLVED display names (D2 - the anti-denormalization
 * ruling: the body/method names are JOINED at read time, never copied onto the item
 * row, so a rename can never strand a stale string). The former groupName retired
 * with the group layer (body-tree-unify).
 *
 * @author birdbro
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class ItemVO extends ExamItem {

    /** 检查部位名称 (joined from exam_body). */
    private String bodyName;

    /** 检查方法名称串 (joined per binding, request-order, comma-joined for display). */
    private String methodNames;

    /** 当前绑定的方法 id 集合 (binding order) - the edit form's rewrite input. */
    private java.util.List<Integer> methodIds;
}
