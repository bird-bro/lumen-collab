package org.birdbro.lumen.system.setting.dto;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The INTERNAL report-template tree node on the wire (us-report-workflow-sev batch 4,
 * task 4.1; design decision 4): one node of the modality-scoped template tree the
 * lumen-system 检查设置域 serves the US report surface over the internal family
 * {@code /api/v1/setting/internal/rep-temps/tree} (the internal exam-items family
 * precedent: X-Internal-Key guarded, NO JWT - the machine read carries no session
 * identity, so the PRIVATE owner-bound scope is structurally unreachable and the tree
 * answers the PUBLIC rows only). Nodes nest folders ({@code flag=0}) and leaves
 * ({@code flag=1}); a structured leaf's {@code sectionCount} is the content summary
 * (节计数 - the tree-panel leaf badge), {@code null} for a folder or a prose
 * (content-free) row. The consumer side mirrors this face as
 * {@code org.birdbro.lumen.feign.system.RepTempInternalNode} (the two-side DTO
 * duplication convention - lumen-system never depends on lumen-feign).
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class RepTempInternalNode {

    /** Node id (rep_temp.id - the apply read's anchor). */
    private Integer id;

    /** 名称（目录名或模板名）. */
    private String name;

    /** 节点类型 (0 目录 / 1 模板). */
    private Integer flag;

    /** 上级节点 (rep_temp.id, null at the tree root). */
    private Integer upId;

    /** Content summary - the section count (节计数); folders/prose rows answer null. */
    private Integer sectionCount;

    /** Child nodes (folders nest their leaves; a leaf answers an empty list). */
    private List<RepTempInternalNode> children;
}
