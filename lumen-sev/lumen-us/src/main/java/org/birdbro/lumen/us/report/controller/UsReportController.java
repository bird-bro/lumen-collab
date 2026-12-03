package org.birdbro.lumen.us.report.controller;

import java.util.List;

import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;

import org.birdbro.lumen.core.report.entity.ReportContent;

import org.birdbro.lumen.us.report.dto.ReportDraftResult;
import org.birdbro.lumen.us.report.dto.ReportImagePasteRequest;
import org.birdbro.lumen.us.report.dto.ReportInstanceView;
import org.birdbro.lumen.us.report.service.UsReportImageService;
import org.birdbro.lumen.us.report.service.UsReportLifecycleService;

import org.springframework.beans.factory.annotation.Autowired;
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

    /**
     * The capture-pool/image surface service (us-report-workflow-sev batch 3) - the
     * ADDITIVE-DI field form (the LogController precedent): the batch-2 constructor
     * stays byte-identical.
     */
    @Autowired
    private UsReportImageService usReportImageService;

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

    /**
     * Reads the report instance (us-report-workflow-sev batch 3, task 3.1b - the
     * coordination contract's 读实例 row, the web stack's dependency face): content
     * document + paste list (numberNo ascending) + staging pool, with NO lock side
     * effects, readable at ANY status. Gated us:report:enter (the report page's own
     * data fetch; the V63 family carries no dedicated read node).
     */
    @ApiOperation("读取报告实例（content/贴图列表 numberNo 升序/临时池；无锁副作用，任何状态可读）")
    @PreAuthorize("hasAuthority('us:report:enter')")
    @GetMapping("/{orderId}")
    public ReportInstanceView read(@PathVariable Integer orderId) {
        return usReportLifecycleService.readInstance(orderId);
    }

    /**
     * Pastes a staged pool file onto the report (us-report-workflow-sev batch 3, task
     * 3.2): idempotent per the (staging-file, report) pair - the duplicate paste is a
     * no-op returning the existing image, never a 4xx; the new image appends at
     * max(numberNo)+1. The caller must hold the enter lock with the order
     * IN_DIAGNOSIS (the report-write guard family).
     */
    @ApiOperation("贴图（从临时池贴入；(capture_file_id, report) 幂等，重复贴图返回既有行）")
    @PreAuthorize("hasAuthority('us:report:paste')")
    @PostMapping("/{orderId}/images")
    public ReportInstanceView paste(@PathVariable Integer orderId,
            @RequestBody ReportImagePasteRequest request) {
        return usReportImageService.paste(orderId, request.getCaptureFileId());
    }

    /**
     * Unpins one pasted image (us-report-workflow-sev batch 3, task 3.3): removes the
     * image row ONLY - the staged pool file survives; the remaining images renumber
     * 1..N without gaps.
     */
    @ApiOperation("取消贴图（只删贴图行，池文件保留；剩余贴图重排补洞）")
    @PreAuthorize("hasAuthority('us:report:paste')")
    @DeleteMapping("/{orderId}/images/{imageId}")
    public ReportInstanceView unpin(@PathVariable Integer orderId,
            @PathVariable Integer imageId) {
        return usReportImageService.unpin(orderId, imageId);
    }

    /**
     * Persists the drag-reorder batch (us-report-workflow-sev batch 3, task 3.4): the
     * submitted image-id list IS the new sequence - one transaction rewrites numberNo
     * 1..N in the submitted order, the next read returns the new order. The list must
     * cover exactly the report's current paste set.
     */
    @ApiOperation("拖拽重排（按提交顺序一事务回写 numberNo 1..N；读端按 numberNo 升序）")
    @PreAuthorize("hasAuthority('us:report:order')")
    @PutMapping("/{orderId}/images/order")
    public ReportInstanceView reorder(@PathVariable Integer orderId,
            @RequestBody List<Integer> imageIds) {
        return usReportImageService.reorder(orderId, imageIds);
    }
}
