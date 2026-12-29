package org.birdbro.lumen.endo.report.controller;

import java.util.List;

import javax.validation.Valid;

import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;

import org.birdbro.lumen.core.report.entity.ReportContent;

import org.birdbro.lumen.core.report.dto.ReportTemplateNode;
import org.birdbro.lumen.core.report.dto.ReportTemplateSaveRequest;
import org.birdbro.lumen.core.report.service.ReportTemplateService;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The US report surface's template aggregation HTTP face (us-report-workflow-sev batch
 * 4, task 4.1; specs/exam-report "Template Aggregation for the Writing Surface",
 * coordination contract {@code /api/v1/endo/report-templates}) - a THIN read-only face
 * over the aggregation service: the writing workbench's template tree (the lumen-system
 * 检查设置域 aggregated over Feign - folders + leaves + the content summary 节计数)
 * and the apply action's content skeleton (the REPORT v1 document the client merges
 * into its content after the confirm-before-overwrite dialog, ruling #9 - the server
 * exposes template content, the writing surface owns the confirmation). Both reads are
 * LOCK-FREE (never a lifecycle write, never a token change) and never touch the report
 * instance; the tree degrades to the honest EMPTY tree on a setting-domain failure, the
 * apply fail-closes on an unavailable template.
 *
 * <p>Perms: both reads sit behind {@code the host report-enter pin} - the report page's own data
 * fetch (the batch-3 instance-read precedent; the V63 family carries no dedicated
 * template node), via the framework security chain's method pins.</p>
 *
 * @author birdbro
 */
@Api(tags = "ENDO 报告模板")
@RestController
@RequestMapping("/api/v1/endo/report-templates")
public class EndoReportTemplateController {

    private final ReportTemplateService usReportTemplateService;

    public EndoReportTemplateController(ReportTemplateService usReportTemplateService) {
        this.usReportTemplateService = usReportTemplateService;
    }

    /**
     * Aggregates the modality-scoped template tree (folders + leaves + the content
     * summary 节计数) from the lumen-system 检查设置域. A setting-domain failure
     * degrades to the honest EMPTY tree (the panel is optional-for-correctness); a
     * blank modality refuses A0400.
     */
    @ApiOperation("模板树（Feign 汇聚 lumen-system 检查设置域；叶子携节计数；失败降级空树）")
    @PreAuthorize("hasAuthority('endo:report:enter')")
    @GetMapping
    public List<ReportTemplateNode> tree(@RequestParam("modality") String modality) {
        return usReportTemplateService.listTemplates(modality);
    }

    /**
     * Serves the applied template's content skeleton: the REPORT v1 document rebuilt
     * from the template's sections (measures carry code/label/unit/normal verbatim,
     * values EMPTY) plus the template's fixed finding/impression pair riding the
     * skeleton's own prose homes (rep-temp-content-v3 2026-12-03 backfill), which the
     * client merges into its content after user confirmation. An unavailable template
     * refuses A0400 (fail closed - a fabricated empty skeleton would destroy the
     * operator's sections on confirm).
     */
    @ApiOperation("套用模板（出报告 v1 骨架：节+测值锚 verbatim、值空值、所见/意见随模板回填；客户端确认后合并）")
    @PreAuthorize("hasAuthority('endo:report:enter')")
    @GetMapping("/{id}/content")
    public ReportContent content(@PathVariable("id") Integer id) {
        return usReportTemplateService.applyTemplate(id);
    }

    /**
     * Resolves the public folder ids the writing surface's template tree should expand
     * for one order: the order's exam_items item ids ride the lumen-system internal
     * expand-keys read (the hit rule lives in the setting domain alone, design D2). An
     * unknown order, an item-less order, or a degraded internal read answers the EMPTY
     * list - the page falls back to its default expansion, never an error; the read
     * stays lock-free.
     */
    @ApiOperation("模板树展开键（按检查单部位锚解析应展开的公共目录；未知单/无项/降级回答空表）")
    @PreAuthorize("hasAuthority('endo:report:enter')")
    @GetMapping("/expand-keys")
    public List<Integer> expandKeys(@RequestParam("orderId") Integer orderId,
            @RequestParam("modality") String modality) {
        return usReportTemplateService.listExpandKeys(orderId, modality);
    }

    /**
     * Aggregates the CALLING OPERATOR's personal template tree. The owner comes from
     * the JWT; the existing public contract is untouched.
     */
    @ApiOperation("个人模板树（Feign 汇聚 lumen-system 检查设置域；失败降级空树）")
    @PreAuthorize("hasAuthority('endo:report:enter')")
    @GetMapping("/personal/tree")
    public List<ReportTemplateNode> personalTree(@RequestParam("modality") String modality) {
        return usReportTemplateService.listPersonalTemplates(modality);
    }

    /**
     * Serves one owned personal template's content skeleton. A prose row answers an
     * empty section skeleton; both forms carry the prose pair.
     */
    @ApiOperation("套用个人模板（出报告 v1 骨架：结构化/散文模板均可，值空值、所见/意见随模板回填）")
    @PreAuthorize("hasAuthority('endo:report:enter')")
    @GetMapping("/personal/{id}/content")
    public ReportContent personalContent(@PathVariable("id") Integer id) {
        return usReportTemplateService.applyPersonalTemplate(id);
    }

    /**
     * Saves one owned personal template leaf derived from the current report. The
     * owner comes from the JWT; the frontend strips measure values before the call.
     */
    @ApiOperation("保存个人模板（当前报告骨架 + 所见/意见；归属人取当前登录用户）")
    @PreAuthorize("hasAuthority('endo:report:draft')")
    @PostMapping("/personal")
    public Integer savePersonal(@Valid @RequestBody ReportTemplateSaveRequest request) {
        return usReportTemplateService.savePersonalTemplate(request);
    }
}
