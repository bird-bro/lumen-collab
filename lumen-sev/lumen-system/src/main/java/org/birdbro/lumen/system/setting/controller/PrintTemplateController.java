package org.birdbro.lumen.system.setting.controller;

import java.util.List;

import javax.validation.Valid;

import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;

import org.birdbro.common.annotation.Log;
import org.birdbro.lumen.system.setting.dto.BindingReplaceRequest;
import org.birdbro.lumen.system.setting.dto.PrintTemplateSaveRequest;
import org.birdbro.lumen.system.setting.dto.PrintTemplateUpdateRequest;
import org.birdbro.lumen.system.setting.dto.PrintTemplateVO;
import org.birdbro.lumen.system.setting.service.PrintTemplateService;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Print-template endpoints (report-print-template batch 1 task 1.3): the 打印模板
 * page's CRUD + exam-type binding + default switch under
 * {@code /api/v1/setting/print-templates/**}, the {@code setting:printTemp:*} perms
 * family guarding each operation (the report-template controller conventions:
 * unified envelope, {@code @PreAuthorize} pins, soft delete). The renderer endpoint
 * serves the design-D1 single-source asset raw (text/html, one String body - the
 * String return passes the GlobalResponseAdvice through unwrapped), identical for
 * every print outlet.
 *
 * @author birdbro
 */
@Api(tags = "打印模板")
@PreAuthorize("hasAuthority('setting:printTemp:list')")
@RestController
@RequestMapping("/api/v1/setting/print-templates")
public class PrintTemplateController {

    private final PrintTemplateService printTemplateService;

    public PrintTemplateController(PrintTemplateService printTemplateService) {
        this.printTemplateService = printTemplateService;
    }

    /** The live templates with their bound exam-type ids. */
    @ApiOperation("打印模板列表")
    @GetMapping
    public List<PrintTemplateVO> list() {
        return printTemplateService.list();
    }

    /** One template's detail (row + bindings + full config). */
    @ApiOperation("打印模板详情")
    @PreAuthorize("hasAuthority('setting:printTemp:get')")
    @GetMapping("/{id}")
    public PrintTemplateVO get(@PathVariable Integer id) {
        return printTemplateService.get(id);
    }

    /** Creates a template (never default); returns the new id. */
    @Log(title = "打印模板", type = "新增")
    @ApiOperation("创建打印模板")
    @PreAuthorize("hasAuthority('setting:printTemp:save')")
    @PostMapping
    public Integer save(@Valid @RequestBody PrintTemplateSaveRequest request) {
        return printTemplateService.save(request);
    }

    /** Full-replace update (name/title/config/enable; the default flag not here). */
    @Log(title = "打印模板", type = "修改")
    @ApiOperation("打印模板全量更新")
    @PreAuthorize("hasAuthority('setting:printTemp:update')")
    @PutMapping("/{id}")
    public Boolean update(@PathVariable Integer id,
            @Valid @RequestBody PrintTemplateUpdateRequest request) {
        return printTemplateService.update(id, request);
    }

    /** Soft delete + unbind the template's exam-type rows. */
    @Log(title = "打印模板", type = "删除")
    @ApiOperation("逻辑删除打印模板（并解绑）")
    @PreAuthorize("hasAuthority('setting:printTemp:delete')")
    @DeleteMapping("/{id}")
    public Boolean delete(@PathVariable Integer id) {
        return printTemplateService.delete(id);
    }

    /** Full-replace exam-type binding (uniqueness per type; conflict names the holder). */
    @Log(title = "打印模板", type = "绑定")
    @ApiOperation("全替换检查类型绑定")
    @PreAuthorize("hasAuthority('setting:printTemp:bind')")
    @PutMapping("/{id}/bindings")
    public Boolean replaceBindings(@PathVariable Integer id,
            @Valid @RequestBody BindingReplaceRequest request) {
        return printTemplateService.replaceBindings(id, request);
    }

    /** The atomic default switch (exactly one live default afterwards). */
    @Log(title = "打印模板", type = "修改")
    @ApiOperation("设为默认模板")
    @PreAuthorize("hasAuthority('setting:printTemp:update')")
    @PutMapping("/{id}/default")
    public Boolean setDefault(@PathVariable Integer id) {
        return printTemplateService.setDefault(id);
    }

    /** The self-contained renderer asset (design D1 single source; raw text/html). */
    @ApiOperation("打印渲染器资产")
    @PreAuthorize("hasAuthority('setting:printTemp:renderer')")
    @GetMapping(value = "/renderer", produces = MediaType.TEXT_HTML_VALUE)
    public String renderer() {
        return printTemplateService.rendererAsset();
    }
}
