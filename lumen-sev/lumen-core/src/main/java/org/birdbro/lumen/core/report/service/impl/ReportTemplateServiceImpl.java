package org.birdbro.lumen.core.report.service.impl;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import org.birdbro.common.core.R;
import org.birdbro.common.enums.ExceptionEnum;
import org.birdbro.common.exception.BusinessException;

import org.birdbro.lumen.core.exam.entity.ExamItemRef;
import org.birdbro.lumen.core.exam.entity.ExamOrder;
import org.birdbro.lumen.core.exam.mapper.ExamOrderMapper;
import org.birdbro.lumen.core.report.entity.ReportContent;
import org.birdbro.lumen.core.report.entity.ReportMeasure;
import org.birdbro.lumen.core.report.entity.ReportMeasureNormal;
import org.birdbro.lumen.core.report.entity.ReportSection;

import org.birdbro.lumen.feign.system.RepTempInternalContent;
import org.birdbro.lumen.feign.system.RepTempInternalMeasure;
import org.birdbro.lumen.feign.system.RepTempInternalPersonalCreateRequest;
import org.birdbro.lumen.feign.system.RepTempInternalNode;
import org.birdbro.lumen.feign.system.RepTempInternalNormal;
import org.birdbro.lumen.feign.system.RepTempInternalSection;
import org.birdbro.lumen.feign.system.SettingRepTempApi;
import org.birdbro.common.utils.SecurityUtils;

import org.birdbro.lumen.core.report.dto.ReportTemplateNode;
import org.birdbro.lumen.core.report.dto.ReportTemplateSaveRequest;
import org.birdbro.lumen.core.report.service.ReportTemplateService;

/**
 * The US report surface's template aggregation impl (us-report-workflow-sev batch 4,
 * task 4.1; design decision 4): a thin read-only composition over the lumen-system
 * 检查设置域 internal family - the tree rides the Feign answer verbatim (re-wrapped
 * into the US-owned {@link ReportTemplateNode} face), the apply read converts the
 * template's own v3 content into the REPORT content skeleton (version 1, empty
 * measure values, the template's fixed finding/impression pair backfilled into the
 * skeleton's prose homes - ruling #9 + rep-temp-content-v3 2026-12-03). LOCK-FREE:
 * no code path reads {@code exam_report_document.lock_*} or touches any report row - the
 * aggregation never depends on a report instance existing (the enter skeleton is the
 * batch-2 EMPTY content document; the template panel is optional-for-correctness).
 *
 * <p>Degradation semantics (the interface javadoc carries the design): the TREE read
 * degrades to the honest EMPTY tree on ANY Feign failure - the fallback's empty answer,
 * a null envelope, or a thrown transport - with a warning logged, never a fabricated
 * panel, never a 5xx; the APPLY read FAIL-CLOSES on an unavailable template (a
 * fabricated empty skeleton merged after the user's confirm dialog would destroy the
 * operator's sections - the fail-closed shape reserved for structure-defining reads).
 * The warnings ride BOTH degrade points: the Feign fallback logs the Sentinel-routed
 * degrade (production), this service logs the transport-throw route.</p>
 *
 * @author birdbro
 */
@Service
public class ReportTemplateServiceImpl implements ReportTemplateService {

    private static final Logger log =
            LoggerFactory.getLogger(ReportTemplateServiceImpl.class);

    private final SettingRepTempApi settingRepTempApi;

    public ReportTemplateServiceImpl(SettingRepTempApi settingRepTempApi) {
        this.settingRepTempApi = settingRepTempApi;
    }

    /**
     * Additive DI (the constructor stays byte-identical - the never-modify rule): the
     * lifecycle service's order-read seam, the expand-keys anchor source.
     */
    @Autowired
    private ExamOrderMapper examOrderMapper;

    @Override
    public List<ReportTemplateNode> listTemplates(String modality) {
        // the scope is required BEFORE any Feign call - a blank modality is a caller
        // bug, not a degradation (the refusal must never read as an empty library)
        if (StrUtil.isBlank(modality)) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "模板树查询缺少 modality 范围");
        }
        try {
            R<List<RepTempInternalNode>> answer = settingRepTempApi.listInternalTree(modality);
            List<RepTempInternalNode> nodes = answer == null ? null : answer.getData();
            return toNodes(nodes);
        } catch (Exception e) {
            // the honest EMPTY tree degrade - the panel is optional-for-correctness,
            // the writing surface works without it (the enter skeleton never depends
            // on Feign); the warning surfaces the setting-domain outage
            log.warn("模板树汇聚降级为空树（lumen-system 设置域不可达）: modality={}, cause={}",
                    modality, e.getMessage());
            return Collections.emptyList();
        }
    }

    @Override
    public ReportContent applyTemplate(Integer templateId) {
        R<RepTempInternalContent> answer;
        try {
            answer = settingRepTempApi.getInternalContent(templateId);
        } catch (Exception e) {
            // the apply is structure-defining: an unreachable template domain fail-closes
            // (the honest-empty degrade is reserved for the optional tree panel)
            log.warn("模板套用 fail-closed（lumen-system 设置域不可达）: id={}, cause={}",
                    templateId, e.getMessage());
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "报告模板不可读（设置域不可达）: " + templateId);
        }
        RepTempInternalContent content = answer == null ? null : answer.getData();
        if (content == null) {
            // the omission IS the degrade provider-side (missing/deleted/private/folder/
            // prose rows answer null) - the consumer fail-closes on it
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "报告模板不存在或不可用（仅公共结构化模板可套用）: " + templateId);
        }
        return toSkeleton(content);
    }

    // ------------------------------------------------------- personal scope (us-template-personal-sev)

    @Override
    public List<ReportTemplateNode> listPersonalTemplates(String modality) {
        if (StrUtil.isBlank(modality)) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "模板树查询缺少 modality 范围");
        }
        try {
            R<List<RepTempInternalNode>> answer = settingRepTempApi
                    .listInternalPersonalTree(modality, SecurityUtils.getUserId());
            List<RepTempInternalNode> nodes = answer == null ? null : answer.getData();
            return toNodes(nodes);
        } catch (Exception e) {
            log.warn("个人模板树汇聚降级为空树（lumen-system 设置域不可达）: modality={}, ownerUid={}, cause={}",
                    modality, SecurityUtils.getUserId(), e.getMessage());
            return Collections.emptyList();
        }
    }

    @Override
    public ReportContent applyPersonalTemplate(Integer templateId) {
        R<RepTempInternalContent> answer;
        try {
            answer = settingRepTempApi.getInternalPersonalContent(templateId,
                    SecurityUtils.getUserId());
        } catch (Exception e) {
            log.warn("个人模板套用 fail-closed（lumen-system 设置域不可达）: id={}, ownerUid={}, cause={}",
                    templateId, SecurityUtils.getUserId(), e.getMessage());
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "个人模板不可读（设置域不可达）: " + templateId);
        }
        RepTempInternalContent content = answer == null ? null : answer.getData();
        if (content == null) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "个人模板不存在或不可用: " + templateId);
        }
        return toSkeleton(content);
    }

    @Override
    public Integer savePersonalTemplate(ReportTemplateSaveRequest request) {
        if (request == null || StrUtil.isBlank(request.getModality())
                || StrUtil.isBlank(request.getName())) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "模板保存缺少 modality 或 name");
        }
        RepTempInternalPersonalCreateRequest internal = RepTempInternalPersonalCreateRequest
                .builder()
                .ownerUid(SecurityUtils.getUserId())
                .modality(request.getModality())
                .upId(request.getUpId())
                .name(request.getName())
                .finding(request.getFinding())
                .impression(request.getImpression())
                .sections(request.getSections())
                .build();
        R<Integer> answer;
        try {
            answer = settingRepTempApi.createInternalPersonalTemplate(internal);
        } catch (Exception e) {
            log.warn("个人模板保存失败（lumen-system 设置域不可达）: ownerUid={}, cause={}",
                    internal.getOwnerUid(), e.getMessage());
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "模板保存服务不可用");
        }
        if (answer == null || answer.getData() == null
                || !"200".equals(answer.getCode())) {
            String msg = answer == null || StrUtil.isBlank(answer.getMsg())
                    ? "模板保存失败" : answer.getMsg();
            throw new BusinessException(ExceptionEnum.ERROR_A0400, msg);
        }
        return answer.getData();
    }

    // ------------------------------------------------- expand keys (us-template-body-expand-sev)

    @Override
    public List<Integer> listExpandKeys(Integer orderId, String modality) {
        // unknown/deleted order → the honest empty degrade (the page keeps its default
        // expansion); @TableLogic omits deleted rows, so selectById answers null for both
        ExamOrder order = orderId == null ? null : examOrderMapper.selectById(orderId);
        if (order == null) {
            return Collections.emptyList();
        }
        Set<Integer> itemIds = new LinkedHashSet<>();
        if (CollUtil.isNotEmpty(order.getExamItems())) {
            for (ExamItemRef item : order.getExamItems()) {
                if (item != null && item.getItemId() != null) {
                    itemIds.add(item.getItemId());
                }
            }
        }
        // nothing to resolve → the empty answer WITHOUT the Feign call
        if (itemIds.isEmpty()) {
            return Collections.emptyList();
        }
        try {
            R<List<Integer>> answer = settingRepTempApi.listInternalExpandKeys(modality,
                    new ArrayList<>(itemIds));
            if (answer == null || !"200".equals(answer.getCode())
                    || answer.getData() == null) {
                log.warn("模板目录展开键降级为空（lumen-system 设置域应答降级）: orderId={}, modality={}",
                        orderId, modality);
                return Collections.emptyList();
            }
            return answer.getData();
        } catch (Exception e) {
            // the honest EMPTY degrade - the expansion is display-optional, the page
            // falls back to its own default face (never a fabricated panel, never a 5xx)
            log.warn("模板目录展开键降级为空（lumen-system 设置域不可达）: orderId={}, modality={}, cause={}",
                    orderId, modality, e.getMessage());
            return Collections.emptyList();
        }
    }

    // ------------------------------------------------------------------ internals

    /** Re-wraps the Feign tree into the US-owned face (null-safe → the empty tree). */
    private List<ReportTemplateNode> toNodes(List<RepTempInternalNode> nodes) {
        if (nodes == null) {
            return Collections.emptyList();
        }
        List<ReportTemplateNode> wrapped = new ArrayList<>(nodes.size());
        for (RepTempInternalNode node : nodes) {
            if (node == null) {
                continue;
            }
            wrapped.add(ReportTemplateNode.builder()
                    .id(node.getId())
                    .name(node.getName())
                    .flag(node.getFlag())
                    .upId(node.getUpId())
                    .sectionCount(node.getSectionCount())
                    .children(toNodes(node.getChildren()))
                    .build());
        }
        return wrapped;
    }

    /**
     * The template's own v3 content &rarr; the REPORT v1 skeleton: sections map
     * name+measures (the per-section prose key has no report-model home since ruling
     * #9), measures carry the template-defined anchors verbatim with EMPTY values (the
     * operator fills them), and the template's fixed prose pair rides the skeleton's
     * own prose homes (rep-temp-content-v3 2026-12-03 backfill - finding →
     * findingsText, impression → impression; the client merges the skeleton and the
     * textareas backfill after the confirm dialog). A NULL template column stays null
     * (absent from the wire via NON_NULL - nothing fabricated).
     */
    private ReportContent toSkeleton(RepTempInternalContent content) {
        List<ReportSection> sections = new ArrayList<>();
        if (content.getSections() != null) {
            for (RepTempInternalSection section : content.getSections()) {
                if (section == null) {
                    continue;
                }
                sections.add(ReportSection.builder()
                        .name(section.getName())
                        .measures(toMeasures(section.getMeasures()))
                        .build());
            }
        }
        return ReportContent.builder()
                .version(1)
                .sections(sections)
                .findingsText(content.getFinding())
                .impression(content.getImpression())
                .build();
    }

    /** The template measures &rarr; the report measures (anchors verbatim, values empty). */
    private List<ReportMeasure> toMeasures(List<RepTempInternalMeasure> measures) {
        if (measures == null) {
            return null;
        }
        List<ReportMeasure> mapped = new ArrayList<>(measures.size());
        for (RepTempInternalMeasure measure : measures) {
            if (measure == null) {
                continue;
            }
            mapped.add(ReportMeasure.builder()
                    .code(measure.getCode())
                    .label(measure.getLabel())
                    .unit(measure.getUnit())
                    .normal(toNormal(measure.getNormal()))
                    .build());
        }
        return mapped;
    }

    /** The template normal &rarr; the report normal (the v2 tagged union, 1:1 face). */
    private ReportMeasureNormal toNormal(RepTempInternalNormal normal) {
        if (normal == null) {
            return null;
        }
        return ReportMeasureNormal.builder()
                .kind(normal.getKind())
                .min(normal.getMin())
                .max(normal.getMax())
                .text(normal.getText())
                .build();
    }
}
