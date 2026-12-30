package org.birdbro.lumen.system.setting.controller;

import java.util.Map;

import io.swagger.annotations.ApiOperation;

import org.birdbro.lumen.system.setting.service.ReportPartitionStrategyService;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The INTERNAL report partition strategy read (report-partition-sev task 2.3) - the
 * machine-facing map for department services' registration transactions (the kernel
 * strategy port resolves through this endpoint). Sits OUTSIDE the JWT permission
 * gates (the permit-all list) and behind the shared {@code X-Internal-Key}
 * interceptor (the {@code InternalExamItemController} family precedent - registered
 * by the NEW setting-domain {@code InternalPartitionStrategyApiWebConfig}); the
 * console strategy endpoints are UNTOUCHED and stay JWT + perm gated. Payloads ride
 * the unified envelope via the copied {@code GlobalResponseAdvice} (the {@code R<...>}
 * wire shape the Feign clients read).
 *
 * @author birdbro
 */
@RestController
@RequestMapping("/api/v1/setting/internal/partition-strategies")
public class InternalPartitionStrategyController {

    private final ReportPartitionStrategyService service;

    public InternalPartitionStrategyController(ReportPartitionStrategyService service) {
        this.service = service;
    }

    @ApiOperation("报告划分策略映射（内部服务专用，X-Internal-Key 门控；无行模态即拆分缺省）")
    @GetMapping
    public Map<String, String> strategyMap() {
        return service.strategyMap();
    }
}
