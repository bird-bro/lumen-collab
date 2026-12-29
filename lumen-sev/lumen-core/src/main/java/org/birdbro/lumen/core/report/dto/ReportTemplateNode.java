package org.birdbro.lumen.core.report.dto;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The US report surface's aggregated template tree node (us-report-workflow-sev batch
 * 4, task 4.1 - the {@code GET /api/v1/us/report-templates?modality=US} response face):
 * the lumen-system 检查设置域 tree node passed through the Feign aggregation - folders
 * ({@code flag=0}) nest their leaves ({@code flag=1}); a structured leaf carries the
 * content summary (节计数 - the tree-panel leaf badge), folders and prose rows answer
 * {@code null}.
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ReportTemplateNode {

    /** Node id (the apply read's anchor - {@code /{id}/content}). */
    private Integer id;

    /** 名称（目录名或模板名）. */
    private String name;

    /** 节点类型 (0 目录 / 1 模板). */
    private Integer flag;

    /** 上级节点 (null at the tree root). */
    private Integer upId;

    /** Content summary - the section count (节计数); folders/prose rows answer null. */
    private Integer sectionCount;

    /** Child nodes (folders nest their leaves; a leaf answers an empty list). */
    private List<ReportTemplateNode> children;
}
