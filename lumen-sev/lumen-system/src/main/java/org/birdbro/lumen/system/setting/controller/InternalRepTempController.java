package org.birdbro.lumen.system.setting.controller;

import org.birdbro.lumen.system.setting.dto.RepTempInternalContent;
import org.birdbro.lumen.system.setting.dto.RepTempInternalNode;
import org.birdbro.lumen.system.setting.service.RepTempService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.annotations.ApiOperation;

/**
 * The INTERNAL report-template reads (us-report-workflow-sev batch 4, task 4.1;
 * design decision 4) - the machine-facing template family for service-to-service
 * consumers (the US report surface's template aggregation). Sits OUTSIDE the JWT
 * permission gates (the permit-all list) and behind the shared {@code X-Internal-Key}
 * interceptor (the {@code InternalExamItemController} family precedent - registered by
 * the NEW setting-domain {@code InternalRepTempApiWebConfig}, NOT an edit of the
 * manage configurers nor the copied framework WebMvcConfig); the console rep-temp
 * endpoints are UNTOUCHED and stay JWT + perm gated. The tree answers the PUBLIC rows
 * only (the machine read carries no session identity - the PRIVATE owner-bound scope
 * is structurally unreachable); the content read serves PUBLIC TEMPLATE rows only -
 * everything else answers null, the omission IS the degrade. Payloads ride the
 * unified envelope via the copied {@code GlobalResponseAdvice} (the {@code R<...>}
 * wire shape the Feign clients read).
 *
 * @author birdbro
 */
@RestController
@RequestMapping("/api/v1/setting/internal/rep-temps")
public class InternalRepTempController {

    @Autowired
    private RepTempService repTempService;

    @ApiOperation("模板树（内部服务专用，X-Internal-Key 门控；公共行嵌套 + 叶子节计数）")
    @GetMapping("/tree")
    public java.util.List<RepTempInternalNode> tree(@RequestParam("modality") String modality) {
        return repTempService.listInternalTree(modality);
    }

    @ApiOperation("模板 content（内部服务专用；仅公共模板行，其余省略为 null）")
    @GetMapping("/{id}/content")
    public RepTempInternalContent content(@PathVariable("id") Integer id) {
        return repTempService.getInternalContent(id);
    }
}
