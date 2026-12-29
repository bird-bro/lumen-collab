package org.birdbro.lumen.core.report.service;

import java.util.List;

import org.birdbro.lumen.core.report.entity.ReportContent;

import org.birdbro.lumen.core.report.dto.ReportTemplateNode;

/**
 * The US report surface's template aggregation (us-report-workflow-sev batch 4, task
 * 4.1; design decision 4): the writing workbench's template tree + apply action served
 * by aggregating the lumen-system 检查设置域 over Feign - the US service reads the
 * archived rep-template content model (sections/measures/normals) and the apply
 * returns the content skeleton for the client to rebuild the section area (ruling #9 -
 * the server exposes template content, the writing surface owns the
 * confirm-before-overwrite dialog). Both reads are LOCK-FREE (never a lifecycle write,
 * never a token change) and never touch the report instance.
 *
 * <p>Degradation semantics (design decision 4): the TREE read degrades to the HONEST
 * EMPTY tree on any Feign failure (the template panel is optional-for-correctness -
 * the writing surface works without a template library, and the enter skeleton never
 * depends on Feign, the batch-2 empty-content fact) with a warning logged; the APPLY
 * (content) read FAIL-CLOSES on an unavailable template - a fabricated empty skeleton
 * merged after user confirmation would destroy the operator's sections (the
 * fail-closed shape reserved for structure-defining reads).</p>
 *
 * @author birdbro
 */
public interface ReportTemplateService {

    /**
     * Aggregates the modality-scoped template tree from the lumen-system 检查设置域
     * (folders + leaves + the content summary 节计数). The modality rides the Feign
     * call verbatim (the US surface's scope anchor - {@code modality=US} for the US
     * station); a blank modality refuses A0400 (the scope is required). Any Feign
     * failure (a degraded empty answer, a null envelope, a thrown transport) answers
     * the honest EMPTY tree with a warning - never a fabricated panel, never a 5xx.
     *
     * @param modality the dict-1024 modality token to aggregate
     * @return the nested tree roots (possibly empty, never null)
     */
    List<ReportTemplateNode> listTemplates(String modality);

    /**
     * Serves the applied template's content skeleton: the REPORT content document
     * (version 1) rebuilt from the template's sections - measures carry
     * code/label/unit/normal verbatim with EMPTY values, and the prose homes stay with
     * the writing surface (no findingsText/impression seeded - ruling #9). An absent,
     * deleted, private, folder, prose, or unreachable template refuses A0400 (fail
     * closed - nothing fabricated).
     *
     * @param templateId the template node id (the tree leaf the operator picked)
     * @return the v1 content skeleton (sections with measures, empty values)
     */
    ReportContent applyTemplate(Integer templateId);

    // ===================== personal scope (us-template-personal-sev) =====================

    /**
     * Aggregates the CALLING OPERATOR's personal template tree. The owner comes from
     * the JWT; the public contract is untouched. Degradation semantics are the same
     * as the public tree: a Feign outage answers the honest EMPTY tree.
     *
     * @param modality the dict-1024 modality token (e.g. US)
     * @return the nested personal tree roots (possibly empty, never null)
     */
    List<ReportTemplateNode> listPersonalTemplates(String modality);

    /**
     * Applies the CALLING OPERATOR's owned personal template. A structured row yields
     * its section skeleton; a prose row yields an empty section skeleton; both carry
     * the prose pair. Missing/foreign templates fail closed.
     *
     * @param templateId the personal template node id
     * @return the v1 content skeleton (sections with measures, empty values)
     */
    ReportContent applyPersonalTemplate(Integer templateId);

    /**
     * Saves one personal template leaf for the CALLING OPERATOR. The save is
     * fail-closed: an unavailable/refusing setting domain never fabricates success.
     *
     * @param request the template name, optional parent, prose pair, and optional
     *                section skeleton
     * @return the new template node id
     */
    Integer savePersonalTemplate(
            org.birdbro.lumen.core.report.dto.ReportTemplateSaveRequest request);

    // ===================== expand keys (us-template-body-expand-sev) =====================

    /**
     * Resolves the public folder ids the writing surface's template tree should expand
     * for one order (design D2 - the backend owns the semantics): the order's
     * exam_items item ids ride the lumen-system internal expand-keys read, whose hit
     * rule (body anchors ∪ body ancestors → hit folders ∪ folder ancestors ∪ immediate
     * child folders) lives in the setting domain alone. Degradation semantics: an
     * unknown/deleted order, an order whose collapsed item-id set is empty (no Feign
     * call), or ANY unavailable Feign answer (a failed/degraded envelope, a thrown
     * transport) answers the EMPTY list - the page falls back to its default expansion,
     * never an error. Read-only: never a lifecycle write, never a token change.
     *
     * @param orderId the exam order the report is opened for
     * @param modality the dict-1024 modality token (e.g. US - the US station's scope)
     * @return the expand keys (possibly empty, never null)
     */
    List<Integer> listExpandKeys(Integer orderId, String modality);
}
