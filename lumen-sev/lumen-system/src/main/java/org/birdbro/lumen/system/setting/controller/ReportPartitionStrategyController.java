package org.birdbro.lumen.system.setting.controller;

import java.util.List;

import javax.validation.Valid;

import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;

import org.birdbro.common.annotation.Log;

import org.birdbro.lumen.system.setting.dto.PartitionStrategyUpsertRequest;
import org.birdbro.lumen.system.setting.entity.ReportPartitionStrategy;
import org.birdbro.lumen.system.setting.service.ReportPartitionStrategyService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Report partition strategy endpoints (report-partition-sev task 2.2): the 登记设置
 * page's 报告划分 switch column source. Class gate = the list perm
 * ({@code setting:partition:list}); the flip pins the update perm. The switch
 * semantics (MERGE upsert / SPLIT delete) live in the service - the console surface
 * is a thin pass-through.
 *
 * @author birdbro
 */
@Api(tags = "报告划分策略")
@PreAuthorize("hasAuthority('setting:partition:list')")
@RestController
@RequestMapping("/api/v1/setting/partition-strategies")
public class ReportPartitionStrategyController {

    private final ReportPartitionStrategyService service;

    public ReportPartitionStrategyController(ReportPartitionStrategyService service) {
        this.service = service;
    }

    /** Every live row ordered by modality - rows exist for MERGE modalities only. */
    @ApiOperation("报告划分策略全量列表（无行模态即拆分缺省）")
    @GetMapping
    public List<ReportPartitionStrategy> list() {
        return service.listAll();
    }

    /** The switch flip: MERGE_ALL upserts the row, SPLIT_ALL deletes it. */
    @Log(title = "报告划分策略", type = "修改")
    @ApiOperation("报告划分开关（MERGE_ALL 落行 / SPLIT_ALL 删行）")
    @PreAuthorize("hasAuthority('setting:partition:update')") // button-perm pin
    @PutMapping("/{modality}")
    public void upsert(@PathVariable("modality") String modality,
            @Valid @RequestBody PartitionStrategyUpsertRequest request) {
        service.upsertSwitch(modality, request.getStrategy());
    }
}
