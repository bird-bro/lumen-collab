package org.birdbro.lumen.system.setting.controller;

import java.util.List;

import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;

import org.birdbro.common.annotation.Log;
import org.birdbro.lumen.system.setting.dto.BodyMapItem;
import org.birdbro.lumen.system.setting.dto.LesionTagItem;
import org.birdbro.lumen.system.setting.dto.LesionTagSaveRequest;
import org.birdbro.lumen.system.setting.service.BodyMapConfigService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import javax.validation.Valid;

/**
 * Body base-map and lesion-tag configuration endpoints.
 *
 * @author birdbro
 */
@Api(tags = "部位示意图配置")
@PreAuthorize("hasAuthority('setting:bodymap:list')")
@RestController
@RequestMapping("/api/v1/setting")
public class BodyMapController {

    private final BodyMapConfigService bodyMapConfigService;

    public BodyMapController(BodyMapConfigService bodyMapConfigService) {
        this.bodyMapConfigService = bodyMapConfigService;
    }

    @ApiOperation("部位示意图及标签列表")
    @GetMapping("/body-maps/list")
    public List<BodyMapItem> listBodyMaps(@RequestParam("modality") String modality) {
        return bodyMapConfigService.list(modality);
    }

    @Log(title = "部位示意图配置", type = "修改")
    @ApiOperation("上传/替换部位底图")
    @PreAuthorize("hasAuthority('setting:bodymap:update')")
    @PutMapping("/body-maps/{bodyId}")
    public Boolean upsertBodyMap(@PathVariable Integer bodyId,
            @RequestPart("file") MultipartFile file) {
        return bodyMapConfigService.upsertMap(bodyId, file);
    }

    @Log(title = "部位示意图配置", type = "删除")
    @ApiOperation("移除部位底图")
    @PreAuthorize("hasAuthority('setting:bodymap:delete')")
    @DeleteMapping("/body-maps/{bodyId}")
    public Boolean deleteBodyMap(@PathVariable Integer bodyId) {
        return bodyMapConfigService.deleteMap(bodyId);
    }

    @ApiOperation("部位标签列表")
    @GetMapping("/lesion-tags/list")
    public List<LesionTagItem> listTags(@RequestParam("bodyId") Integer bodyId) {
        return bodyMapConfigService.listTags(bodyId);
    }

    @Log(title = "部位示意图配置", type = "新增")
    @ApiOperation("创建部位标签")
    @PreAuthorize("hasAuthority('setting:bodymap:create')")
    @PostMapping("/lesion-tags")
    public LesionTagItem createTag(@Valid @RequestBody LesionTagSaveRequest request) {
        return bodyMapConfigService.createTag(request);
    }

    @Log(title = "部位示意图配置", type = "修改")
    @ApiOperation("更新部位标签")
    @PreAuthorize("hasAuthority('setting:bodymap:update')")
    @PutMapping("/lesion-tags/{id}")
    public LesionTagItem updateTag(@PathVariable Integer id,
            @Valid @RequestBody LesionTagSaveRequest request) {
        return bodyMapConfigService.updateTag(id, request);
    }

    @Log(title = "部位示意图配置", type = "删除")
    @ApiOperation("删除部位标签")
    @PreAuthorize("hasAuthority('setting:bodymap:delete')")
    @DeleteMapping("/lesion-tags/{id}")
    public Boolean deleteTag(@PathVariable Integer id) {
        return bodyMapConfigService.deleteTag(id);
    }
}
