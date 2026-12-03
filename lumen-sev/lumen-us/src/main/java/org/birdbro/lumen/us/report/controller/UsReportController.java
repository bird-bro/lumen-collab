package org.birdbro.lumen.us.report.controller;

import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;

import org.birdbro.lumen.core.report.entity.ReportContent;

import org.birdbro.lumen.us.report.dto.ReportDraftResult;
import org.birdbro.lumen.us.report.dto.ReportInstanceView;
import org.birdbro.lumen.us.report.service.UsReportLifecycleService;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The US report lifecycle HTTP surface (us-report-workflow-sev batch 2, task 2.6;
 * specs/exam-report "Report Instance Lifecycle", coordination contract
 * {@code /api/v1/us/reports/**}) - a THIN face over the lifecycle service: enter
 * (进页抢占锁 + 置 IN_DIAGNOSIS + 检查开始时刻), draft (the 5s autosave's full-content
 * PUT, over-range flags riding the response), submit (提交即签) and abandon (放弃回待
 * 诊断). The lock-conflict refusals surface the house A0440 conflict envelope carrying
 * the owner identity and the acquisition moment; the kernel machine's transition
 * refusals surface verbatim (A0400).
 *
 * <p>Perms: every action sits behind the {@code us:report:*} family the us ledger V63
 * seeded (bound to the 诊断 page) via the framework security chain's method pins (the
 * {@code RegistrationController} precedent); tokenless requests answer the entry
 * point's "203" and an authenticated perm-less caller the A0301 deny envelope.</p>
 *
 * @author birdbro
 */
@Api(tags = "US 报告")
@RestController
@RequestMapping("/api/v1/us/reports")
public class UsReportController {

    private final UsReportLifecycleService usReportLifecycleService;

    public UsReportController(UsReportLifecycleService usReportLifecycleService) {
        this.usReportLifecycleService = usReportLifecycleService;
    }

    /**
     * Enters the report surface for the order: acquires the single-owner lock (the
     * skeleton instance created in the same statement when absent) and moves the order
     * REGISTERED/IN_EXAM &rarr; IN_DIAGNOSIS with the exam-start moment stamped (首次进
     * 报告页置位). The owner's re-enter is idempotent; a second operator's enter refuses
     * with the lock-conflict shape carrying the owner identity and the acquisition
     * moment, the order token unchanged.
     */
    @ApiOperation("进入报告页（抢占锁，置诊断中，返回报告实例：content/贴图列表/临时池）")
    @PreAuthorize("hasAuthority('us:report:enter')")
    @PostMapping("/{orderId}/enter")
    public ReportInstanceView enter(@PathVariable Integer orderId) {
        return usReportLifecycleService.enter(orderId);
    }

    /**
     * Saves the full content document (the 5s autosave's PUT): version-pinned, the
     * owner+stage-pinned write, the per-measure over-range verdicts riding the response
     * (flags only - never a blocker, rule #10).
     */
    @ApiOperation("保存草稿（content jsonb 全量提交；响应携逐测值超差标记）")
    @PreAuthorize("hasAuthority('us:report:draft')")
    @PutMapping("/{orderId}/draft")
    public ReportDraftResult draft(@PathVariable Integer orderId,
            @RequestBody ReportContent content) {
        return usReportLifecycleService.saveDraft(orderId, content);
    }

    /**
     * Submits (提交即签): the lock owner signs the report (报告医师 = the submitting
     * operator, 诊断时间 = the submit moment) and the order completes in one
     * transaction; a non-owner refuses with the lock-conflict shape.
     */
    @ApiOperation("提交报告（提交即签：报告医师=提交人、诊断时间=提交时刻，同事务完成检查单）")
    @PreAuthorize("hasAuthority('us:report:submit')")
    @PostMapping("/{orderId}/submit")
    public ReportInstanceView submit(@PathVariable Integer orderId) {
        return usReportLifecycleService.submit(orderId);
    }

    /**
     * Abandons the report: releases the lock and returns the order to its 待诊断 token
     * REGISTERED; the report instance, the staging pool and the pasted images all
     * survive for the next enter.
     */
    @ApiOperation("放弃报告（清锁回待诊断；报告实例与临时池、贴图均保留）")
    @PreAuthorize("hasAuthority('us:report:abandon')")
    @PostMapping("/{orderId}/abandon")
    public ReportInstanceView abandon(@PathVariable Integer orderId) {
        return usReportLifecycleService.abandon(orderId);
    }
}
