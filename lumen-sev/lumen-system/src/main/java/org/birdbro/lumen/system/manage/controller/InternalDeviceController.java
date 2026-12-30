package org.birdbro.lumen.system.manage.controller;

import java.util.List;

import org.birdbro.lumen.system.manage.dto.deviceroom.DeviceInternalDetail;
import org.birdbro.lumen.system.manage.entity.OrgDevice;
import org.birdbro.lumen.system.manage.service.OrgDeviceService;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.annotations.ApiOperation;

/**
 * The INTERNAL device read for the ENDO report 镜号 validation (X-Internal-Key
 * family); the console device endpoints remain JWT + perm gated.
 *
 * @author birdbro
 */
@RestController
@RequestMapping("/api/v1/system/internal/org-devices")
public class InternalDeviceController {

    private final OrgDeviceService orgDeviceService;

    public InternalDeviceController(OrgDeviceService orgDeviceService) {
        this.orgDeviceService = orgDeviceService;
    }

    @ApiOperation("ENDO 设备选项（内部服务专用，X-Internal-Key 门控；id 升序）")
    @GetMapping("/list")
    public List<DeviceInternalDetail> listEndo() {
        return orgDeviceService.listInternalEndo().stream()
                .map(device -> DeviceInternalDetail.builder()
                        .id(device.getId())
                        .name(device.getName())
                        .model(device.getModel())
                        .type(device.getType())
                        .build())
                .collect(java.util.stream.Collectors.toList());
    }

    @ApiOperation("设备校验字段（内部服务专用，X-Internal-Key 门控；缺失回 null）")
    @GetMapping("/{id}")
    public DeviceInternalDetail detail(@PathVariable("id") Integer id) {
        OrgDevice device = orgDeviceService.getById(id);
        return device == null ? null : DeviceInternalDetail.builder()
                .id(device.getId())
                .name(device.getName())
                .model(device.getModel())
                .type(device.getType())
                .build();
    }
}
