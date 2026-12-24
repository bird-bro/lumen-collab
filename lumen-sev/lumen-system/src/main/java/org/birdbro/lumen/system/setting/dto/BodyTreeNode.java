package org.birdbro.lumen.system.setting.dto;

import java.util.ArrayList;
import java.util.List;

import lombok.Data;
import lombok.EqualsAndHashCode;

import org.birdbro.lumen.system.setting.entity.ExamBody;

/**
 * Body tree node ({@code GET /api/v1/setting/exam-bodies/list}): the body entity
 * flattened with its nested children, assembled service-side from the {@code up_id}
 * references. Roots are the up_id-less bodies (former group rows merged in as
 * top-level nodes by V73), so the shape is a forest per modality.
 *
 * @author birdbro
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class BodyTreeNode extends ExamBody {

    /** Nested children (empty for leaves - the tree-select feed). */
    private List<BodyTreeNode> children = new ArrayList<>();
}
