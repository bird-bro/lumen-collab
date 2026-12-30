package org.birdbro.lumen.system.setting.controller;

import java.util.List;

import javax.validation.Valid;

import org.birdbro.lumen.system.setting.dto.RepTempInternalContent;
import org.birdbro.lumen.system.setting.dto.RepTempInternalNode;
import org.birdbro.lumen.system.setting.dto.RepTempInternalPersonalCreateRequest;
import org.birdbro.lumen.system.setting.service.RepTempService;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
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
 * endpoints are UNTOUCHED and stay JWT + perm gated. Payloads ride the
 * unified envelope via the copied {@code GlobalResponseAdvice} (the {@code R<...>}
 * wire shape the Feign clients read).
 *
 * <p>The {@code /personal/**} subfamily (us-template-personal-sev) carries an EXPLICIT
 * ownerUid because the machine call has no JWT session; the calling service resolves
 * that uid from the report operator before the internal call. The public endpoints
 * below remain PUBLIC-only.</p>
 *
 * @author birdbro
 */
@RestController
@RequestMapping("/api/v1/setting/internal/rep-temps")
public class InternalRepTempController {

    private final RepTempService repTempService;

    public InternalRepTempController(RepTempService repTempService) {
        this.repTempService = repTempService;
    }

    @ApiOperation("模板树（内部服务专用，X-Internal-Key 门控；公共行嵌套 + 叶子节计数）")
    @GetMapping("/tree")
    public List<RepTempInternalNode> tree(@RequestParam("modality") String modality) {
        return repTempService.listInternalTree(modality);
    }

    @ApiOperation("模板 content（内部服务专用；仅公共模板行，其余省略为 null）")
    @GetMapping("/{id}/content")
    public RepTempInternalContent content(@PathVariable("id") Integer id) {
        return repTempService.getInternalContent(id);
    }

    @ApiOperation("模板目录展开键（内部服务专用；按项目部位锚点命中公共目录及上下游）")
    @GetMapping("/expand-keys")
    public List<Integer> expandKeys(
            @RequestParam("modality") String modality,
            @RequestParam("itemIds") List<Integer> itemIds) {
        return repTempService.listInternalExpandKeys(modality, itemIds);
    }

    @ApiOperation("个人模板树（内部服务专用；仅显式归属人）")
    @GetMapping("/personal/tree")
    public List<RepTempInternalNode> personalTree(
            @RequestParam("modality") String modality,
            @RequestParam("ownerUid") Integer ownerUid) {
        return repTempService.listInternalPersonalTree(modality, ownerUid);
    }

    @ApiOperation("个人模板 content（内部服务专用；结构化/散文行均可用）")
    @GetMapping("/personal/{id}/content")
    public RepTempInternalContent personalContent(
            @PathVariable("id") Integer id,
            @RequestParam("ownerUid") Integer ownerUid) {
        return repTempService.getInternalPersonalContent(id, ownerUid);
    }

    @ApiOperation("创建个人模板叶子（内部服务专用；归属人显式绑定）")
    @PostMapping("/personal")
    public Integer createPersonal(
            @Valid @RequestBody RepTempInternalPersonalCreateRequest request) {
        return repTempService.createInternalPersonalTemplate(request);
    }
}
