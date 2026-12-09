package org.birdbro.lumen.system.setting.controller;

import java.util.Collections;

import cn.hutool.core.bean.BeanUtil;

import org.birdbro.lumen.system.setting.dto.PrintTemplateVO;
import org.birdbro.lumen.system.setting.entity.PrintTemplate;
import org.birdbro.lumen.system.setting.service.PrintTemplateResolveService;
import org.birdbro.lumen.system.setting.service.PrintTemplateService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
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
 * the batch-1 chain verbatim (repTempId → writing template → directory → bound
 * template; free-written null and unbound types fall to THE default template) and
 * {@code data = null} when even the default is absent - the omission IS the degrade,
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

    @Autowired
    private PrintTemplateResolveService printTemplateResolveService;

    @Autowired
    private PrintTemplateService printTemplateService;

    @ApiOperation("打印模板解析（内部服务专用，X-Internal-Key 门控；默认模板兜底）")
    @GetMapping("/resolve")
    public PrintTemplateVO resolve(
            @RequestParam(value = "repTempId", required = false) Integer repTempId) {
        return toVo(printTemplateResolveService.resolve(repTempId));
    }

    @ApiOperation("打印渲染器资产（内部服务专用；D1 单一来源，raw text/html）")
    @GetMapping(value = "/renderer", produces = MediaType.TEXT_HTML_VALUE)
    public String renderer() {
        return printTemplateService.rendererAsset();
    }

    /** The resolved row → wire VO copy (config full; bindings stay the console's face). */
    private static PrintTemplateVO toVo(PrintTemplate row) {
        if (row == null) {
            return null;
        }
        PrintTemplateVO vo = new PrintTemplateVO();
        BeanUtil.copyProperties(row, vo, true);
        vo.setTypeIds(Collections.emptyList());
        return vo;
    }
}
