package org.birdbro.lumen.system.setting.controller;

import cn.hutool.core.bean.BeanUtil;

import org.birdbro.lumen.system.setting.dto.PrintTemplateVO;
import org.birdbro.lumen.system.setting.entity.PrintTemplate;
import org.birdbro.lumen.system.setting.service.PrintTemplateResolveService;
import org.birdbro.lumen.system.setting.service.PrintTemplateService;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.annotations.ApiOperation;

/**
 * The INTERNAL print-template reads (report-print-template batch 3): the print
 * pipeline's aggregation family for service-to-service consumers (the US print view
 * + the PDF archive). Sits OUTSIDE the JWT permission gates (the permit-all list)
 * and behind the shared {@code X-Internal-Key} interceptor (the {@code
 * InternalRepTempController} family precedent - registered by the setting-domain
 * {@code InternalPrintTemplateApiWebConfig}, NOT an edit of the manage configurers
 * nor the copied framework WebMvcConfig); the console print-template endpoints are
 * UNTOUCHED and stay JWT + {@code setting:printTemp:*} gated. The resolve answers
 * the V65 chain verbatim (report modality token → bound template; a null/blank or
 * unbound token falls to the 通用 unbound template, print-template-unbound-fallback)
 * and {@code data = null} when no such template exists - the omission IS the degrade,
 * the consumer never fabricates a config. The renderer read serves the design-D1
 * single-source asset (the String return passes the GlobalResponseAdvice through
 * unwrapped, the console renderer endpoint's shape). Payloads ride the unified
 * envelope via the copied {@code GlobalResponseAdvice} (the {@code R<...>} wire
 * shape the Feign clients read).
 *
 * @author birdbro
 */
@RestController
@RequestMapping("/api/v1/setting/print-templates/internal")
public class PrintTemplateInternalController {

    private final PrintTemplateResolveService printTemplateResolveService;
    private final PrintTemplateService printTemplateService;

    public PrintTemplateInternalController(PrintTemplateResolveService printTemplateResolveService,
            PrintTemplateService printTemplateService) {
        this.printTemplateResolveService = printTemplateResolveService;
        this.printTemplateService = printTemplateService;
    }

    @ApiOperation("打印模板解析（内部服务专用，X-Internal-Key 门控；按检查类型解析，通用未绑定模板兜底）")
    @GetMapping("/resolve")
    public PrintTemplateVO resolve(
            @RequestParam(value = "modality", required = false) String modality) {
        return toVo(printTemplateResolveService.resolve(modality));
    }

    @ApiOperation("打印渲染器资产（内部服务专用；D1 单一来源，raw text/html；UTF-8 pinned - the String converter's ISO-8859-1 default '?'-mangles CJK）")
    @GetMapping(value = "/renderer", produces = "text/html;charset=UTF-8")
    public String renderer() {
        return printTemplateService.rendererAsset();
    }

    /** The resolved row → wire VO copy (config full; the binding rides the row). */
    private static PrintTemplateVO toVo(PrintTemplate row) {
        if (row == null) {
            return null;
        }
        PrintTemplateVO vo = new PrintTemplateVO();
        BeanUtil.copyProperties(row, vo, true);
        return vo;
    }
}
