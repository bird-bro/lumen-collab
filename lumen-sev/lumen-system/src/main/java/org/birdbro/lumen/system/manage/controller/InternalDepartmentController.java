package org.birdbro.lumen.system.manage.controller;

import org.birdbro.lumen.system.manage.dto.department.DepartmentInternalDetail;
import org.birdbro.lumen.system.manage.service.OrgDepService;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.annotations.ApiOperation;

/**
 * The INTERNAL department-by-code read (department-code-binding): station hosts resolve
 * the stable department code to the current database identity without embedding a
 * deployment-local ID. Outside JWT permission gates and behind the shared internal key.
 *
 * @author birdbro
 */
@RestController
@RequestMapping("/api/v1/system/internal/org-deps")
public class InternalDepartmentController {

    private final OrgDepService orgDepService;

    public InternalDepartmentController(OrgDepService orgDepService) {
        this.orgDepService = orgDepService;
    }

    @ApiOperation("按科室编码读取当前启用科室（内部服务专用，X-Internal-Key 门控）")
    @GetMapping("/by-code/{code}")
    public DepartmentInternalDetail byCode(@PathVariable("code") String code) {
        return orgDepService.getInternalByCode(code);
    }
}
