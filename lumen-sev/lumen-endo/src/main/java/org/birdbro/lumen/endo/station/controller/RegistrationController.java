package org.birdbro.lumen.endo.station.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;

import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;

import org.birdbro.lumen.feign.patient.PatientLookupResult;
import org.birdbro.lumen.feign.patient.PatientResolveOrRegisterRequest;
import org.birdbro.lumen.core.exam.entity.ExamOrderStatus;
import org.birdbro.lumen.core.station.dto.RegistrationAmendRequest;
import org.birdbro.lumen.core.station.dto.RegistrationCancelRequest;
import org.birdbro.lumen.core.station.dto.RegistrationCreateRequest;
import org.birdbro.lumen.core.station.dto.RegistrationCreateResult;
import org.birdbro.lumen.core.station.dto.RegistrationOrderPageQuery;
import org.birdbro.lumen.core.station.dto.RegistrationOrderView;
import org.birdbro.lumen.core.station.dto.SlotOptionsView;
import org.birdbro.lumen.core.station.service.RegistrationOrderService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * ENDO registration HTTP surface over the kernel. The create and amend bodies carry
 * no ENDO extension block in this stage.
 *
 * @author birdbro
 */
@Api(tags = "ENDO 登记台")
@RestController
@RequestMapping("/api/v1/endo")
public class RegistrationController {

    private final RegistrationOrderService registrationOrderService;

    public RegistrationController(RegistrationOrderService registrationOrderService) {
        this.registrationOrderService = registrationOrderService;
    }

    @ApiOperation("患者解析透传（仅查询：精确/候选/无，无建档副作用）")
    @PreAuthorize("hasAuthority('endo:order:create')")
    @PostMapping("/patients/resolve")
    public PatientLookupResult resolve(@RequestBody PatientResolveOrRegisterRequest query) {
        return registrationOrderService.resolveLookup(query);
    }

    @ApiOperation("新建登记单（现场或预约预登记；无扩展块）")
    @PreAuthorize("hasAuthority('endo:order:create')")
    @PostMapping("/orders")
    public RegistrationCreateResult create(@RequestBody RegistrationCreateRequest request) {
        return registrationOrderService.create(request);
    }

    @ApiOperation("登记单分页查询")
    @PreAuthorize("hasAuthority('endo:order:list')")
    @GetMapping("/orders")
    public IPage<RegistrationOrderView> page(RegistrationOrderPageQuery query) {
        return registrationOrderService.page(query);
    }

    @ApiOperation("状态计数（同一过滤集减状态条件，六态零填充）")
    @PreAuthorize("hasAuthority('endo:order:list')")
    @GetMapping("/orders/status-counts")
    public java.util.Map<String, Long> statusCounts(RegistrationOrderPageQuery query) {
        return registrationOrderService.statusCounts(query);
    }

    @ApiOperation("预约时段选项（配置档位 × 粒度 + 实时余量）")
    @PreAuthorize("hasAnyAuthority('endo:order:create', 'setting:slot:list')")
    @GetMapping("/orders/slot-options")
    public SlotOptionsView slotOptions(@RequestParam String date,
            @RequestParam String modality) {
        return registrationOrderService.slotOptions(date, modality);
    }

    @ApiOperation("取消登记单（六态机单一落点：已登记/检查中/诊断中 → 已取消）")
    @PreAuthorize("hasAuthority('endo:order:cancel')")
    @PostMapping("/orders/{id}/cancel")
    public ExamOrderStatus cancel(@PathVariable Integer id,
            @RequestBody(required = false) RegistrationCancelRequest request) {
        return registrationOrderService.cancel(id, request == null ? null : request.getReason());
    }

    @ApiOperation("修改登记单（仅已登记可改：检查项目/检查室/预约时段/急诊）")
    @PreAuthorize("hasAuthority('endo:order:update')")
    @PutMapping("/orders/{id}")
    public RegistrationOrderView amend(@PathVariable Integer id,
            @RequestBody RegistrationAmendRequest request) {
        return registrationOrderService.amendOrder(id, request);
    }
}
