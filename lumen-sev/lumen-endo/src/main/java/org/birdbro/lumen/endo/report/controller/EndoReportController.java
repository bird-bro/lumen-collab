package org.birdbro.lumen.endo.report.controller;

import java.time.LocalDate;
import java.util.List;

import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;

import javax.validation.Valid;

import org.birdbro.lumen.core.report.entity.ReportContent;

import org.birdbro.lumen.core.report.dto.OrderOperationItem;
import org.birdbro.lumen.core.report.dto.RecordDoctorOption;
import org.birdbro.lumen.core.report.dto.ReportCriticalValueRequest;
import org.birdbro.lumen.core.report.dto.ReportDraftResult;
import org.birdbro.lumen.core.report.dto.ReportCompareCandidate;
import org.birdbro.lumen.core.report.dto.ReportCompareCandidateQuery;
import org.birdbro.lumen.core.report.dto.ReportHistoryDetail;
import org.birdbro.lumen.core.report.dto.ReportHistoryItem;
import org.birdbro.lumen.core.report.dto.ReportImagePasteRequest;
import org.birdbro.lumen.core.report.dto.ReportImageTagRequest;
import org.birdbro.lumen.core.report.dto.ReportLesionTagSnapshot;
import org.birdbro.lumen.core.report.dto.ReportScopeDeviceRequest;
import org.birdbro.lumen.core.report.dto.ReportScopeDeviceResult;
import org.birdbro.lumen.core.report.dto.ReportSketchSnapshotResult;
import org.birdbro.lumen.core.report.dto.ReportBundleView;
import org.birdbro.lumen.core.report.dto.ReportInstanceView;
import org.birdbro.lumen.core.report.dto.ReportPdfVersionLatest;
import org.birdbro.lumen.core.report.dto.ReportPrintLogView;
import org.birdbro.lumen.core.report.dto.ReportPrintView;
import org.birdbro.lumen.core.report.dto.UpdateRecordDoctorRequest;
import com.baomidou.mybatisplus.core.metadata.IPage;

import org.birdbro.lumen.core.report.service.ReportCompareService;
import org.birdbro.lumen.core.report.service.ReportHistoryService;
import org.birdbro.lumen.core.report.service.ReportImageService;
import org.birdbro.lumen.core.report.service.ReportSpecialContentService;
import org.birdbro.lumen.core.report.service.ReportCriticalValueService;
import org.birdbro.lumen.core.report.service.ReportLifecycleService;
import org.birdbro.lumen.core.report.service.ReportPdfArchiveService;
import org.birdbro.lumen.core.report.service.ReportPrintService;
import org.birdbro.lumen.endo.report.dto.PathologyBackfillRequest;
import org.birdbro.lumen.endo.report.dto.PathologyFace;
import org.birdbro.lumen.endo.report.dto.PathologySaveRequest;
import org.birdbro.lumen.endo.report.service.PathologyService;
import org.birdbro.lumen.feign.system.SystemDeviceApi;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The US report lifecycle HTTP surface (us-report-workflow-sev batch 2, task 2.6;
 * specs/exam-report "Report Instance Lifecycle", coordination contract
 * {@code /api/v1/endo/reports/**}) - a THIN face over the lifecycle service: enter
 * (进页抢占锁 + 置 IN_DIAGNOSIS + 检查开始时刻), draft (the 5s autosave's full-content
 * PUT, over-range flags riding the response), submit (提交即签) and abandon (放弃回待
 * 诊断). The lock-conflict refusals surface the house A0440 conflict envelope carrying
 * the owner identity and the acquisition moment; the kernel machine's transition
 * refusals surface verbatim (A0400).
 *
 * <p>Perms: every action sits behind the {@code the host report perm family} family the us ledger V63
 * seeded (bound to the 诊断 page) via the framework security chain's method pins (the
 * {@code RegistrationController} precedent); tokenless requests answer the entry
 * point's "203" and an authenticated perm-less caller the A0301 deny envelope.</p>
 *
 * @author birdbro
 */
@Api(tags = "ENDO 报告")
@RestController
@RequestMapping("/api/v1/endo/reports")
public class EndoReportController {

    private final ReportLifecycleService usReportLifecycleService;

    /** Additive DI (the documented LogController precedent): the constructor stays
     *  byte-identical; the partition verbs ride a field. */
    @Autowired
    private org.birdbro.lumen.core.report.service.ReportPartitionService reportPartitionService;

    /**
     * The capture-pool/image surface service (us-report-workflow-sev batch 3) - the
     * ADDITIVE-DI field form (the LogController precedent): the batch-2 constructor
     * stays byte-identical.
     */
    @Autowired
    private ReportImageService usReportImageService;

    /**
     * The cross-order history-compare read service (us-report-workflow-sev batch 4,
     * tasks 4.2-4.4) - the ADDITIVE-DI field form (the LogController precedent): the
     * batch-2 constructor stays byte-identical.
     */
    @Autowired
    private ReportHistoryService usReportHistoryService;

    /**
     * The multi-report compare read service (us-multi-report-compare-sev) - the
     * ADDITIVE-DI field form: the existing constructor and history contract stay
     * byte-identical.
     */
    @Autowired
    private ReportCompareService usReportCompareService;

    /**
     * The print surface service (report-print-template batch 3, tasks 3.2/3.3) - the
     * ADDITIVE-DI field form (the LogController precedent): the batch-2 constructor
     * stays byte-identical.
     */
    @Autowired
    private ReportPrintService usReportPrintService;

    /**
     * The stage-D sketch/scope kernel seam - ADDITIVE-DI field form.
     */
    @Autowired
    private ReportSpecialContentService reportSpecialContentService;

    /**
     * The stage-D pathology extension service - ADDITIVE-DI field form.
     */
    @Autowired
    private PathologyService pathologyService;

    /**
     * The stage-D 镜号 options seam - ADDITIVE-DI field form.
     */
    @Autowired
    private SystemDeviceApi systemDeviceApi;

    /**
     * The PDF-version archive surface service (report-pdf-at-complete, task 3.2) -
     * the ADDITIVE-DI field form (the LogController precedent): the constructor stays
     * byte-identical.
     */
    @Autowired
    private ReportPdfArchiveService usReportPdfArchiveService;

    /**
     * The critical-value closed loop (us-report-critical-value-sev) - the ADDITIVE-DI
     * field form (the LogController precedent): the lifecycle constructor stays
     * byte-identical.
     */
    @Autowired
    private ReportCriticalValueService usReportCriticalValueService;

    public EndoReportController(ReportLifecycleService usReportLifecycleService) {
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
    @PreAuthorize("hasAuthority('endo:report:enter')")
    @PostMapping("/{orderId}/enter")
    public ReportBundleView enter(@PathVariable Integer orderId) {
        return usReportLifecycleService.enter(orderId);
    }

    /**
     * Reports the doctor-entered critical description (us-report-critical-value-sev): the
     * text is the only clinical content input; identities and timestamps resolve server-side.
     */
    @ApiOperation("上报危急值（手输描述，生成待确认事件）")
    @PreAuthorize("hasAuthority('endo:report:draft')")
    @PostMapping("/{orderId}/critical-value")
    public ReportInstanceView reportCriticalValue(@PathVariable Integer orderId,
            @Valid @RequestBody ReportCriticalValueRequest request) {
        return usReportCriticalValueService.report(orderId, request);
    }

    /**
     * Confirms the live critical-value event (us-report-critical-value-sev): the close
     * is an explicit verb, never a report submit side effect.
     */
    @ApiOperation("确认危急值（闭合已上报事件）")
    @PreAuthorize("hasAuthority('endo:report:enter')")
    @PostMapping("/{orderId}/critical-value/confirm")
    public ReportInstanceView confirmCriticalValue(@PathVariable Integer orderId) {
        return usReportCriticalValueService.confirm(orderId);
    }

    /**
     * Revokes the live critical-value event (us-report-critical-value-sev): both REPORTED
     * and CONFIRMED events can be cancelled; the cancellation remains an audit event.
     */
    @ApiOperation("撤销危急值（REPORTED/CONFIRMED 均可撤销）")
    @PreAuthorize("hasAuthority('endo:report:draft')")
    @PostMapping("/{orderId}/critical-value/cancel")
    public ReportInstanceView cancelCriticalValue(@PathVariable Integer orderId) {
        return usReportCriticalValueService.cancel(orderId);
    }

    /**
     * Saves the full content document (the 5s autosave's PUT): version-pinned, the
     * owner+stage-pinned write, the per-measure over-range verdicts riding the response
     * (flags only - never a blocker, rule #10).
     */
    @ApiOperation("保存草稿（content jsonb 全量提交；响应携逐测值超差标记）")
    @PreAuthorize("hasAuthority('endo:report:draft')")
    @PutMapping("/{orderId}/draft")
    public ReportDraftResult draft(@PathVariable Integer orderId,
            @RequestBody ReportContent content) {
        return usReportLifecycleService.saveDraft(orderId, content);
    }

    /**
     * The record-doctor picker source (us-report-record-doctor-sev task 2.3): the
     * workbench reads its own directory projection, never the console user-management
     * surface. Gated by the report page's enter perm.
     */
    @ApiOperation("记录医生选项（报告工作台启用用户目录）")
    @PreAuthorize("hasAuthority('endo:report:enter')")
    @GetMapping("/record-doctor-options")
    public List<RecordDoctorOption> recordDoctorOptions() {
        return usReportLifecycleService.listRecordDoctorOptions();
    }

    /**
     * Persists the explicit record doctor immediately (us-report-record-doctor-sev
     * task 2.3): owner + IN_DIAGNOSIS only, backend-valid uid, dedicated operation row.
     */
    @ApiOperation("选择记录医生（诊断中锁内立即可写，操作日志留痕）")
    @PreAuthorize("hasAuthority('endo:report:draft')")
    @PutMapping("/{orderId}/record-doctor")
    public ReportInstanceView recordDoctor(@PathVariable Integer orderId,
            @Valid @RequestBody UpdateRecordDoctorRequest request) {
        return usReportLifecycleService.updateRecordDoctor(orderId, request.getRecordBy());
    }

    /**
     * Submits (提交即签): the lock owner signs the report (报告医师 = the submitting
     * operator, 诊断时间 = the submit moment) and the order completes in one
     * transaction; a non-owner refuses with the lock-conflict shape.
     */
    @ApiOperation("提交报告（提交即签：报告医师=提交人、诊断时间=提交时刻，同事务完成检查单）")
    @PreAuthorize("hasAuthority('endo:report:submit')")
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
    @PreAuthorize("hasAuthority('endo:report:abandon')")
    @PostMapping("/{orderId}/abandon")
    public ReportBundleView abandon(@PathVariable Integer orderId) {
        return usReportLifecycleService.abandon(orderId);
    }

    /**
     * Reads the report instance (us-report-workflow-sev batch 3, task 3.1b - the
     * coordination contract's 读实例 row, the web stack's dependency face): content
     * document + paste list (numberNo ascending) + staging pool, with NO lock side
     * effects, readable at ANY status. Gated the host report-enter pin (the report page's own
     * data fetch; the V63 family carries no dedicated read node).
     */
    @ApiOperation("读取报告实例（content/贴图列表 numberNo 升序/临时池；无锁副作用，任何状态可读）")
    @PreAuthorize("hasAuthority('endo:report:enter')")
    @GetMapping("/{orderId}")
    public ReportInstanceView read(@PathVariable Integer orderId) {
        return usReportLifecycleService.readInstance(orderId);
    }

    /**
     * THE OPERATION LOG (user ruling 2026-12-08): the order's full-lifecycle operation
     * timeline (登记/修改/取消/进入/草稿/贴图/签署/重开/放弃/采集...), newest first -
     * the 操作记录 modal's feed. Gated the host report-enter pin (the report page's own surface).
     */
    @ApiOperation("操作记录（订单全生命周期时间线，operate_time 降序）")
    @PreAuthorize("hasAuthority('endo:report:enter')")
    @GetMapping("/{orderId}/operations")
    public java.util.List<OrderOperationItem> operations(@PathVariable Integer orderId) {
        return usReportLifecycleService.listOperations(orderId);
    }

    /**
     * THE EXPLICIT SIGNED RECALL (user ruling 2026-12-08): the 修改报告 verb - a
     * COMPLETED/PRINTED report re-opens into IN_DIAGNOSIS for correction, the caller
     * holds the lock, the REOPEN row lands on the operation log. Gated
     * the host report-enter pin (the report page's own surface).
     */
    @ApiOperation("修改报告（显式撤签重开：已诊断/已打印 → 诊断中，REOPEN 留痕）")
    @PreAuthorize("hasAuthority('endo:report:enter')")
    @PostMapping("/{orderId}/reopen")
    public ReportBundleView reopen(@PathVariable Integer orderId) {
        return usReportLifecycleService.reopen(orderId);
    }

    // ------------------------------------------------- partition verbs (report-partition task 5)

    /** SPLIT: expands the row into one row per item (pre-writing window only). */
    @PreAuthorize("hasAuthority('endo:report:enter')")
    @PostMapping("/{orderId}/split/{repId}")
    public ReportBundleView split(@PathVariable Integer orderId,
            @PathVariable Integer repId) {
        return reportPartitionService.split(orderId, repId);
    }

    /** MERGE: folds the absorbed rows into the kept row (pre-writing window only). */
    @PreAuthorize("hasAuthority('endo:report:enter')")
    @PostMapping("/{orderId}/merge")
    public ReportBundleView merge(@PathVariable Integer orderId,
            @javax.validation.Valid @org.springframework.web.bind.annotation.RequestBody
            org.birdbro.lumen.core.report.dto.PartitionMergeRequest request) {
        return reportPartitionService.merge(orderId, request.getRepId(),
                request.getAbsorbedRepIds());
    }

    // ------------------------------------------------- repId paths (report-partition 4.4)

    /** DRAFT ROW: the per-row autosave for the ACTIVE tab's row. */
    @PreAuthorize("hasAuthority('endo:report:draft')")
    @PutMapping("/{orderId}/draft/{repId}")
    public ReportDraftResult draftRow(@PathVariable Integer orderId,
            @PathVariable Integer repId,
            @RequestBody ReportContent content) {
        return usReportLifecycleService.saveDraft(orderId, repId, content);
    }

    /** CRITICAL VALUE ROW: the per-row report (the event lives on the ACTIVE tab's row). */
    @PreAuthorize("hasAuthority('endo:report:draft')")
    @PostMapping("/{orderId}/critical-value/{repId}")
    public ReportInstanceView reportCriticalValueRow(@PathVariable Integer orderId,
            @PathVariable Integer repId,
            @org.springframework.web.bind.annotation.RequestBody ReportCriticalValueRequest request) {
        return usReportCriticalValueService.report(orderId, repId, request);
    }

    @PreAuthorize("hasAuthority('endo:report:enter')")
    @PostMapping("/{orderId}/critical-value/{repId}/confirm")
    public ReportInstanceView confirmCriticalValueRow(@PathVariable Integer orderId,
            @PathVariable Integer repId) {
        return usReportCriticalValueService.confirm(orderId, repId);
    }

    @PreAuthorize("hasAuthority('endo:report:draft')")
    @PostMapping("/{orderId}/critical-value/{repId}/cancel")
    public ReportInstanceView cancelCriticalValueRow(@PathVariable Integer orderId,
            @PathVariable Integer repId) {
        return usReportCriticalValueService.cancel(orderId, repId);
    }

    /** RECORD DOCTOR ROW: the picker acts on the ACTIVE tab's row. */
    @PreAuthorize("hasAuthority('endo:report:draft')")
    @PutMapping("/{orderId}/record-doctor/{repId}")
    public ReportInstanceView updateRecordDoctorRow(@PathVariable Integer orderId,
            @PathVariable Integer repId,
            @Valid @RequestBody UpdateRecordDoctorRequest request) {
        return usReportLifecycleService.updateRecordDoctor(orderId, repId,
                request.getRecordBy());
    }

    /** SUBMIT ROW: signs ONE row; the order completes at the last unsigned row. */
    @PreAuthorize("hasAuthority('endo:report:submit')")
    @PostMapping("/{orderId}/submit/{repId}")
    public ReportInstanceView submitRow(@PathVariable Integer orderId,
            @PathVariable Integer repId) {
        return usReportLifecycleService.submit(orderId, repId);
    }

    /** IMAGE ROW: the paste/unpin/reorder family scoped to the ACTIVE tab's row. */
    @PreAuthorize("hasAuthority('endo:report:paste')")
    @PostMapping("/{orderId}/images/{repId}")
    public ReportInstanceView pasteRow(@PathVariable Integer orderId,
            @PathVariable Integer repId,
            @Valid @RequestBody ReportImagePasteRequest request) {
        return usReportImageService.paste(orderId, repId,
                request == null ? null : request.getCaptureFileId(),
                request == null ? null : request.getLesionTag());
    }

    @PreAuthorize("hasAuthority('endo:report:paste')")
    @org.springframework.web.bind.annotation.DeleteMapping("/{orderId}/images/{repId}/{imageId}")
    public ReportInstanceView unpinRow(@PathVariable Integer orderId,
            @PathVariable Integer repId, @PathVariable Integer imageId) {
        return usReportImageService.unpin(orderId, repId, imageId);
    }

    @PreAuthorize("hasAuthority('endo:report:order')")
    @PutMapping("/{orderId}/images/{repId}/order")
    public ReportInstanceView reorderRow(@PathVariable Integer orderId,
            @PathVariable Integer repId,
            @org.springframework.web.bind.annotation.RequestBody java.util.List<Integer> imageIds) {
        return usReportImageService.reorder(orderId, repId, imageIds);
    }

    /** PRINT VIEW ROW: the per-row print preview for the ACTIVE tab's signed row. */
    @PreAuthorize("hasAuthority('endo:report:enter')")
    @GetMapping("/{orderId}/print-view/{repId}")
    public ReportPrintView printViewRow(@PathVariable Integer orderId,
            @PathVariable Integer repId) {
        return usReportPrintService.printView(orderId, repId);
    }

    /** PRINT ROW: the compound 完成-and-print for the ACTIVE tab's row. */
    @PreAuthorize("hasAuthority('endo:report:enter')")
    @PostMapping("/{orderId}/print/{repId}")
    public ReportPrintView printRow(@PathVariable Integer orderId,
            @PathVariable Integer repId) {
        return usReportPrintService.print(orderId, repId);
    }

    /** PDF ROW: the row's latest version state (by STATUS repId). */
    @PreAuthorize("hasAuthority('endo:report:enter')")
    @GetMapping("/{orderId}/pdf-archive/latest/{repId}")
    public org.birdbro.lumen.core.report.dto.ReportPdfVersionLatest latestPdfVersionRow(
            @PathVariable Integer orderId, @PathVariable Integer repId) {
        return usReportPdfArchiveService.latestVersionRow(repId);
    }

    @PreAuthorize("hasAuthority('endo:report:enter')")
    @GetMapping("/{orderId}/print-log/latest/{repId}")
    public org.birdbro.lumen.core.report.dto.ReportPdfVersionLatest latestLogRow(
            @PathVariable Integer orderId, @PathVariable Integer repId) {
        return usReportPdfArchiveService.latestVersionRow(repId);
    }

    /**
     * Pastes a staged pool file onto the report (us-report-workflow-sev batch 3, task
     * 3.2): idempotent per the (staging-file, report) pair - the duplicate paste is a
     * no-op returning the existing image, never a 4xx; the new image appends at
     * max(numberNo)+1. The caller must hold the enter lock with the order
     * IN_DIAGNOSIS (the report-write guard family).
     */
    @ApiOperation("贴图（从临时池贴入；(capture_file_id, report) 幂等，重复贴图返回既有行）")
    @PreAuthorize("hasAuthority('endo:report:paste')")
    @PostMapping("/{orderId}/images")
    public ReportInstanceView paste(@PathVariable Integer orderId,
            @RequestBody ReportImagePasteRequest request) {
        return usReportImageService.paste(orderId, request);
    }

    /**
     * Stores the composited body-map snapshot in ONE multipart call (stage D).
     */
    @ApiOperation("上传部位示意图快照")
    @PreAuthorize("hasAuthority('endo:report:draft')")
    @PostMapping("/{orderId}/sketch-snapshot")
    public ReportSketchSnapshotResult uploadSketch(@PathVariable Integer orderId,
            @RequestPart("file") MultipartFile file) {
        return reportSpecialContentService.uploadSketch(orderId, file);
    }

    /**
     * Sets or clears the report's 镜号 snapshot (stage D).
     */
    @ApiOperation("设置/清除镜号")
    @PreAuthorize("hasAuthority('endo:report:draft')")
    @PutMapping("/{orderId}/scope-device")
    public ReportScopeDeviceResult setScopeDevice(@PathVariable Integer orderId,
            @RequestBody ReportScopeDeviceRequest request) {
        Integer deviceId = request == null ? null : request.getDeviceId();
        return reportSpecialContentService.setScopeDevice(orderId, deviceId);
    }

    /**
     * Re-selects or clears a pasted image's lesion-tag snapshot (stage D).
     */
    @ApiOperation("改选贴图标签")
    @PreAuthorize("hasAuthority('endo:report:draft')")
    @PutMapping("/{orderId}/images/{imageId}/tag")
    public ReportInstanceView updateImageTag(@PathVariable Integer orderId,
            @PathVariable Integer imageId,
            @RequestBody(required = false) ReportImageTagRequest request) {
        ReportLesionTagSnapshot tag = request == null ? null : request.getLesionTag();
        return usReportImageService.updateTag(orderId, imageId, tag);
    }

    /**
     * Lists the live ENDO device options for 镜号 through the internal seam; report
     * operators need no console device permission.
     */
    @ApiOperation("镜号设备选项（ENDO 类型；报告读权限门控）")
    @PreAuthorize("hasAuthority('endo:report:enter')")
    @GetMapping("/{orderId}/scope-device/options")
    public java.util.List<org.birdbro.lumen.feign.system.DeviceInternalDetail> scopeDeviceOptions(
            @PathVariable Integer orderId) {
        var answer = systemDeviceApi.listInternalEndo();
        return answer == null || answer.getData() == null
                ? java.util.List.of() : answer.getData();
    }

    /**
     * Reads the pathology face without creating the 1:1 row (stage D).
     */
    @ApiOperation("读取病理信息")
    @PreAuthorize("hasAuthority('endo:report:pathology')")
    @GetMapping("/{orderId}/pathology")
    public PathologyFace readPathology(@PathVariable Integer orderId) {
        return pathologyService.read(orderId);
    }

    /**
     * Saves the full pathology record during 诊断中 (stage D).
     */
    @ApiOperation("保存病理信息")
    @PreAuthorize("hasAuthority('endo:report:pathology')")
    @PutMapping("/{orderId}/pathology")
    public PathologyFace savePathology(@PathVariable Integer orderId,
            @RequestBody PathologySaveRequest request) {
        return pathologyService.save(orderId, request);
    }

    /**
     * Saves only the post-sign result section and re-archives the PDF (stage D).
     */
    @ApiOperation("病理回填")
    @PreAuthorize("hasAuthority('endo:report:backfill')")
    @PutMapping("/{orderId}/pathology/backfill")
    public PathologyFace backfillPathology(@PathVariable Integer orderId,
            @RequestBody PathologyBackfillRequest request) {
        return pathologyService.backfill(orderId, request);
    }

    /**
     * Unpins one pasted image (us-report-workflow-sev batch 3, task 3.3): removes the
     * image row ONLY - the staged pool file survives; the remaining images renumber
     * 1..N without gaps.
     */
    @ApiOperation("取消贴图（只删贴图行，池文件保留；剩余贴图重排补洞）")
    @PreAuthorize("hasAuthority('endo:report:paste')")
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
    @PreAuthorize("hasAuthority('endo:report:order')")
    @PutMapping("/{orderId}/images/order")
    public ReportInstanceView reorder(@PathVariable Integer orderId,
            @RequestBody List<Integer> imageIds) {
        return usReportImageService.reorder(orderId, imageIds);
    }

    /**
     * The cross-order history-compare read (us-report-workflow-sev batch 4, tasks
     * 4.2/4.3; specs/exam-report "Cross-Order History Read"): {@code name} present →
     * the SAME-NAME OTHER patients' COMPLETED reports (the current patient's own
     * excluded via {@code patUid}); otherwise {@code patUid} → that patient's ALL
     * COMPLETED reports (any modality order the patient owns). Newest diagnosed
     * first; every row carries the compare-drawer list fields (patient identity, exam
     * item, 报告医生, 诊断时刻, 检查号) plus the order's 检查时间 (bookingTime). LOCK-FREE
     * (a pure read - no lock check, no state side effects).
     *
     * <p>The optional booking window (us-same-name-date-query 1.1, wire-compatible in
     * place): both {@code bookingStart}/{@code bookingEnd} ({@code yyyy-MM-dd}) bound
     * the rows to the order's booking_time within
     * {@code [start 00:00:00, end 23:59:59]} inclusive, whichever mode the request
     * takes; absent or one-sided dates leave the result unbounded. Invalid formats
     * fail param binding into the framework's standard error shape.</p>
     */
    @ApiOperation("历史对比读取（patUid=本人已诊断报告 / name=同名他人已诊断报告，最新在前；"
            + "bookingStart/bookingEnd=检查时间窗 yyyy-MM-dd，选填）")
    @PreAuthorize("hasAuthority('endo:report:history')")
    @GetMapping("/history")
    public List<ReportHistoryItem> history(
            @RequestParam(required = false) Integer patUid,
            @RequestParam(required = false) String name,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate bookingStart,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate bookingEnd) {
        return usReportHistoryService.listHistory(patUid, name, bookingStart, bookingEnd);
    }

    /**
     * The picked history report's detail (us-report-workflow-sev batch 4, task 4.4):
     * the COMPLETED report's content document + paste list (numberNo ascending) with
     * NO lock surface and NO state side effects; a missing or non-COMPLETED report
     * refuses the not-found shape.
     */
    @ApiOperation("历史报告详情（content + 贴图列表 numberNo 升序；无锁无状态副作用）")
    @PreAuthorize("hasAuthority('endo:report:history')")
    @GetMapping("/history/{reportId}")
    public ReportHistoryDetail historyDetail(@PathVariable Integer reportId) {
        return usReportHistoryService.readDetail(reportId);
    }

    /**
     * The multi-report compare candidates (us-multi-report-compare-sev): paged signed
     * reports across patients/orders for the 多人对比 picker. READ-ONLY and gated by the
     * same compare-read permission as the history surface.
     */
    @ApiOperation("多人对比候选（跨患者已签发报告分页搜索；无锁无状态副作用）")
    @PreAuthorize("hasAuthority('endo:report:history')")
    @GetMapping("/compare/candidates")
    public IPage<ReportCompareCandidate> compareCandidates(ReportCompareCandidateQuery query) {
        return usReportCompareService.search(query);
    }

    /**
     * The picked multi-report compare detail (us-multi-report-compare-sev): one signed
     * report's content/images with NO lock surface and NO state side effects.
     */
    @ApiOperation("多人对比报告详情（COMPLETED/PRINTED content + 贴图；无锁无状态副作用）")
    @PreAuthorize("hasAuthority('endo:report:history')")
    @GetMapping("/compare/{reportId}")
    public ReportHistoryDetail compareDetail(@PathVariable Integer reportId) {
        return usReportCompareService.readDetail(reportId);
    }

    /**
     * The PRINT VIEW (report-print-template batch 3, task 3.2; specs/exam-report
     * "Report Print Action and Archive"): the resolved template config + the full
     * report print data (patient strip fields, content, over-range flags, images in
     * numberNo sequence, signing fields) for a signed report - the renderer iframe's
     * data handoff. NO log row, NO status change. Unsigned/missing reports refuse
     * (the shared refusal family).
     */
    @ApiOperation("打印预览（解析模板配置+完整打印数据；无任何副作用）")
    @PreAuthorize("hasAuthority('endo:report:enter')")
    @GetMapping("/{orderId}/print-view")
    public ReportPrintView printView(@PathVariable Integer orderId) {
        return usReportPrintService.printView(orderId);
    }

    /**
     * The PRINT ACTION (report-print-template batch 3, task 3.3; report-pdf-at-complete
     * design D3): accepts a 诊断中 report as the COMPOUND 完成-and-print verb (the
     * lifecycle submit joins the transaction - sign + version row + release - then the
     * print flip) and a signed report as the plain print (log row + COMPLETED →
     * PRINTED, no new version - signed content is frozen). The PDF archive rides the
     * sign event, NOT the print.
     */
    @ApiOperation("打印（诊断中=完成并打印一事务；已签发=COMPLETED→PRINTED+打印日志；归档随签发）")
    @PreAuthorize("hasAuthority('endo:report:enter')")
    @PostMapping("/{orderId}/print")
    public ReportPrintView print(@PathVariable Integer orderId) {
        return usReportPrintService.print(orderId);
    }

    /**
     * The LATEST PRINT LOG read (report-print-template batch 6, task 6.1; specs/
     * exam-report "Report Print Action and Archive": the latest archive URL is
     * readable with the log): the print view toolbar's download entry reads the
     * newest row's pdf_url/archive face. No log row (or no instance) answers the
     * NULL carrier - the toolbar hides the entry on the honest absence.
     */
    @ApiOperation("最新打印日志（打印史可读；无行/无报告返回 null 载体）")
    @PreAuthorize("hasAuthority('endo:report:enter')")
    @GetMapping("/{orderId}/print-log/latest")
    public ReportPrintLogView latestPrintLog(@PathVariable Integer orderId) {
        return usReportPrintService.latestLog(orderId);
    }

    /**
     * The LATEST PDF VERSION read (report-pdf-at-complete, task 3.2; specs/exam-report
     * "Versioned PDF Archive"): the newest version row of ANY archive status - the
     * toolbar download entry's source. A PENDING newest row is the async render's
     * in-flight face (pdfUrl null - the client polls); a FAILED newest row answers no
     * url and never an older ARCHIVED substitute (user ruling 2026-12-10). No version
     * row (never signed) answers the NULL carrier - the entry hides on the honest
     * absence.
     */
    @ApiOperation("最新 PDF 版本（版本链最新任意状态行；PENDING/FAILED 携带 null url；无行返回 null 载体）")
    @PreAuthorize("hasAuthority('endo:report:enter')")
    @GetMapping("/{orderId}/pdf-archive/latest")
    public ReportPdfVersionLatest latestPdfVersion(@PathVariable Integer orderId) {
        return usReportPdfArchiveService.latestVersion(orderId);
    }
}
