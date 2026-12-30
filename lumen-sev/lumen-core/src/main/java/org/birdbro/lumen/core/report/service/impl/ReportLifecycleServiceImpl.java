package org.birdbro.lumen.core.report.service.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.Date;
import java.util.Map;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import org.birdbro.common.enums.ExceptionEnum;
import org.birdbro.common.exception.BusinessException;
import org.birdbro.common.utils.SecurityUtils;

import org.birdbro.lumen.core.exam.entity.ExamOrder;
import org.birdbro.lumen.core.exam.entity.ExamOrderStatus;
import org.birdbro.lumen.core.exam.entity.ExamReport;
import org.birdbro.lumen.core.exam.entity.ExamReportStatus;
import org.birdbro.lumen.core.exam.entity.ExamExecution;
import org.birdbro.lumen.core.exam.entity.OperationFieldChange;
import org.birdbro.lumen.core.exam.entity.OrderOperationLog;
import org.birdbro.lumen.core.exam.mapper.ExamExecutionMapper;
import org.birdbro.lumen.core.exam.mapper.ExamOrderMapper;
import org.birdbro.lumen.core.exam.mapper.ExamReportMapper;
import org.birdbro.lumen.core.exam.mapper.OrderOperationLogMapper;
import org.birdbro.lumen.core.report.entity.ReportContent;
import org.birdbro.lumen.core.report.entity.ReportInstance;
import org.birdbro.lumen.core.report.entity.ReportMeasure;
import org.birdbro.lumen.core.report.entity.ReportPdfVersion;
import org.birdbro.lumen.core.report.entity.ReportSection;
import org.birdbro.lumen.core.report.mapper.CaptureFileMapper;
import org.birdbro.lumen.core.report.mapper.ReportImageMapper;
import org.birdbro.lumen.core.report.mapper.ReportInstanceMapper;
import org.birdbro.lumen.core.report.service.ReportContentValidator;
import org.birdbro.lumen.core.exam.service.ExamOrderStateMachineService;

import org.birdbro.lumen.core.report.dto.ReportBundleView;
import org.birdbro.lumen.core.report.dto.OrderOperationItem;
import org.birdbro.lumen.core.report.dto.RecordDoctorOption;
import org.birdbro.lumen.core.report.dto.ReportDraftResult;
import org.birdbro.lumen.core.report.dto.ReportInstanceView;
import org.birdbro.lumen.core.report.service.ReportLifecycleService;
import org.birdbro.lumen.core.report.service.support.ReportRefusals;
import org.birdbro.lumen.core.report.service.support.ReportViews;

/**
 * The US report lifecycle glue (us-report-workflow-sev batch 2, tasks 2.1-2.6): thin -
 * the lock/stage mechanics live in the kernel mapper's conditional SQL, the token
 * transitions in the kernel state machine, the content checks in the kernel validator;
 * this service composes them per operator request, resolves the ACTING OPERATOR from
 * the security context (the JWT principal - the lock owner uid), and shapes the
 * responses. Every lifecycle method runs in ONE transaction (the lock pair, the order
 * token and the sign stamps land together or not at all).
 *
 * <p>Decision notes carried on the interface javadoc (design 1/2/3): the enter upsert
 * merges instance creation with the lock grab; draft/submit/abandon validate through
 * the owner-only arm (stage-pinned to IN_DIAGNOSIS) so the free-lock arm can never
 * complete or reopen a report; abandon's backward edge is the ONE sanctioned order
 * write outside the state machine (read-guard-updateById, the machine's own mechanics,
 * same transaction); the enter skeleton is the EMPTY content document (content sections
 * 空值 - sections ride the client-driven template apply, ruling #9) so the instance
 * never depends on the template Feign read.</p>
 *
 * @author birdbro
 */
@Service
public class ReportLifecycleServiceImpl implements ReportLifecycleService {

    private final ReportInstanceMapper reportInstanceMapper;
    private final ReportImageMapper reportImageMapper;
    private final CaptureFileMapper captureFileMapper;
    private final ExamOrderMapper examOrderMapper;
    private final ExamExecutionMapper examExecutionMapper;
    private final ExamOrderStateMachineService examOrderStateMachineService;
    private final ReportContentValidator reportContentValidator;
    private final ObjectMapper objectMapper;

    /** The order operation-log writer (user ruling 2026-12-08: the full-lifecycle
     *  log - 登记/进报告/草稿/签署/放弃 all leave rows). */
    private final OrderOperationLogMapper orderOperationLogMapper;
    private final org.birdbro.lumen.feign.system.SystemUserApi systemUserApi;

    /** The PDF-version writer: the version row inserts INSIDE the sign transaction;
     *  the archive pipeline runs AFTER COMMIT and never rolls the sign back. */
    private final org.birdbro.lumen.core.report.mapper.ReportPdfVersionMapper reportPdfVersionMapper;

    /** The after-commit archive queue target - {@code @Lazy} breaks the ctor cycle
     *  lifecycle &rarr; pdf-archive &rarr; print &rarr; lifecycle. */
    private final org.birdbro.lumen.core.report.service.ReportPdfArchiveService pdfArchiveService;

    /** The live critical-value projection source. */
    private final org.birdbro.lumen.core.report.mapper.ReportCriticalValueMapper criticalValueMapper;

    /** Additive DI (the documented LogController precedent): the partition reads the
     *  kernel status rows for the aggregated completion + the abandon/snapshot guards. */
    @org.springframework.beans.factory.annotation.Autowired
    private ExamReportMapper examReportMapper;

    public ReportLifecycleServiceImpl(ReportInstanceMapper reportInstanceMapper,
            ReportImageMapper reportImageMapper, CaptureFileMapper captureFileMapper,
            ExamOrderMapper examOrderMapper, ExamExecutionMapper examExecutionMapper,
            ExamOrderStateMachineService examOrderStateMachineService,
            ReportContentValidator reportContentValidator,
            ObjectMapper objectMapper,
            OrderOperationLogMapper orderOperationLogMapper,
            org.birdbro.lumen.feign.system.SystemUserApi systemUserApi,
            org.birdbro.lumen.core.report.mapper.ReportPdfVersionMapper reportPdfVersionMapper,
            @org.springframework.context.annotation.Lazy
            org.birdbro.lumen.core.report.service.ReportPdfArchiveService pdfArchiveService,
            org.birdbro.lumen.core.report.mapper.ReportCriticalValueMapper criticalValueMapper) {
        this.reportInstanceMapper = reportInstanceMapper;
        this.reportImageMapper = reportImageMapper;
        this.captureFileMapper = captureFileMapper;
        this.examOrderMapper = examOrderMapper;
        this.examExecutionMapper = examExecutionMapper;
        this.examOrderStateMachineService = examOrderStateMachineService;
        this.reportContentValidator = reportContentValidator;
        this.objectMapper = objectMapper;
        this.orderOperationLogMapper = orderOperationLogMapper;
        this.systemUserApi = systemUserApi;
        this.reportPdfVersionMapper = reportPdfVersionMapper;
        this.pdfArchiveService = pdfArchiveService;
        this.criticalValueMapper = criticalValueMapper;
    }

    @Override
    @Transactional
    public ReportBundleView enter(Integer orderId) {
        Integer operatorUid = currentUid();
        // the signed pre-read (user ruling 2026-12-08: entering a COMPLETED/PRINTED
        // report is a VIEW - the status never moves, the lock pair never grabs; the
        // explicit 修改报告 reopen verb owns the recall)
        ExamOrder preRead = examOrderMapper.selectById(orderId);
        if (preRead == null || Integer.valueOf(1).equals(preRead.getDeleted())) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "检查单不存在: " + orderId);
        }
        if (preRead.getStatus() == ExamOrderStatus.COMPLETED
                || preRead.getStatus() == ExamOrderStatus.PRINTED) {
            logOperation(orderId, null, "ENTER", null);
            return buildBundle(orderId);
        }
        // the per-row grab (report-partition task 4): the order-level enter acquires
        // EVERY row's skeleton + lock - a foreign lock on ANY row refuses the enter
        // (the whole-order work session, one operator)
        for (ExamReport row : statusRows(orderId)) {
            int acquired;
            try {
                acquired = reportInstanceMapper.acquireEnterLockRow(row.getId(), orderId,
                        operatorUid, serialize(emptySkeleton()),
                        objectMapper.writeValueAsString(row.getItemIds() == null
                                ? java.util.Collections.emptyList() : row.getItemIds()));
            } catch (JsonProcessingException e) {
                throw new BusinessException(ExceptionEnum.ERROR_B0001,
                        "报告划分序列化失败: " + e.getMessage(), e);
            }
            if (acquired == 0) {
                throw lockConflict(orderId, operatorUid, "进入报告");
            }
        }
        // the order fact reads AFTER the grab hardens (the grab is the enter
        // serialization point): the pre-grab state can be stale - a same-owner
        // concurrent submit can complete the order while this enter waits on the lock
        // row. The moved-past states refuse through the machine VERBATIM (A0400, its
        // own re-read is authoritative) and the throw rolls the whole transaction
        // back, the grabbed lock included.
        ExamOrder order = examOrderMapper.selectById(orderId);
        if (order == null || Integer.valueOf(1).equals(order.getDeleted())) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "检查单不存在: " + orderId);
        }
        if (order.getStatus() != ExamOrderStatus.IN_DIAGNOSIS) {
            examOrderStateMachineService.transition(orderId, ExamOrderStatus.IN_DIAGNOSIS,
                    null);
            stampExamStartIfAbsent(orderId);
        }
        // the operation log (user ruling 2026-12-08): every entry leaves a row
        logOperation(orderId, null, "ENTER", null);
        return buildBundle(orderId);
    }

    @Override
    @Transactional
    public ReportBundleView reopen(Integer orderId) {
        Integer operatorUid = currentUid();
        // the EXPLICIT signed recall (user ruling 2026-12-08: 已诊断/已打印可重开修改,
        // doctors fix typos - but the flip is a deliberate verb, never an enter side
        // effect): the machine's recall edge flips the token, the grab pins the
        // caller's lock, the REOPEN row carries the previous signed status
        ExamOrder order = examOrderMapper.selectById(orderId);
        if (order == null || Integer.valueOf(1).equals(order.getDeleted())) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "检查单不存在: " + orderId);
        }
        ExamOrderStatus prevStatus = order.getStatus();
        if (prevStatus != ExamOrderStatus.COMPLETED
                && prevStatus != ExamOrderStatus.PRINTED) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "仅已诊断/已打印的报告可重开修改");
        }
        examOrderStateMachineService.transition(orderId, ExamOrderStatus.IN_DIAGNOSIS, null);
        // the grab rides the SIGNED-row shape (the enter's own grab refuses signed
        // rows - only this verb may grab them; the machine flip landed above, so the
        // instance mirror follows HERE)
        int grabbed = reportInstanceMapper.grabOnReopen(orderId, operatorUid);
        if (grabbed == 0) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "报告实例不存在或状态已变化: " + orderId);
        }
        // detail is user-facing: the prior status reads in Chinese, never a raw enum token
        logOperation(orderId, null, "REOPEN",
                prevStatus == ExamOrderStatus.COMPLETED ? "已诊断" : "已打印",
                null, null);
        return buildBundle(orderId);
    }

    @Override
    @Transactional
    public ReportDraftResult saveDraft(Integer orderId, ReportContent content) {
        return saveDraft(orderId, requireSingleRowId(orderId), content);
    }

    @Override
    @Transactional
    public ReportDraftResult saveDraft(Integer orderId, Integer repId, ReportContent content) {
        Integer operatorUid = currentUid();
        // the version pin FIRST - an unknown version refuses and persists nothing
        // (specs/exam-report "Unknown content version is rejected")
        reportContentValidator.assertContentVersion(content);
        // the flags anchor read BEFORE the write (batch 4 task 4.1 - the flags 归源
        // alignment, batch2-review Minor#3): the verdicts source the SERVER-HELD copy
        // - the PREVIOUS save's stored normals (on the honest path, the server-served
        // template skeleton's, echoed verbatim), never the freshly-submitted ones, so
        // a tampered echo cannot manufacture the CURRENT save's verdicts. The anchor
        // TRAILS one save behind (the persisted jsonb is verbatim): a tampered save's
        // own normals converge into the anchor from the next same-structure save
        // onward. The anchor rides the validator's ANCHOR overload - the submitted
        // document is never mutated, so the verbatim-persistence contract is
        // independent of the call order below.
        ReportContent stored = null;
        ReportInstance prior = readInstanceRowOrNull(repId);
        if (prior != null) {
            stored = prior.getContent();
        }
        int saved = reportInstanceMapper.saveDraftRowLocked(repId, operatorUid,
                serialize(content));
        if (saved == 0) {
            throw lockConflict(orderId, operatorUid, "保存草稿");
        }
        // the applied-writing-template anchor (report-print-template batch 3, spec
        // scenario "Applied template id is recorded for print resolution"): the
        // request's optional field rides the draft's owner+stage predicate - null-safe
        // omission (a save without an applied template never touches the column),
        // re-applying overwrites with the latest id
        if (content.getRepTempId() != null) {
            reportInstanceMapper.recordAppliedTemplateRow(repId, operatorUid,
                    content.getRepTempId());
        }
        List<OperationFieldChange> draftChanges = OperationDiffs.diffReportContent(stored, content);
        logOperation(orderId, repId, "SAVE_DRAFT",
                OperationDiffs.summarizeChanges("修改内容", draftChanges),
                draftChanges, null);
        ReportInstanceView view = buildRowView(repId);
        return ReportDraftResult.builder()
                .report(view)
                .overRangeFlags(reportContentValidator.computeOverRangeFlags(content,
                        flagAnchor(stored, content)))
                .build();
    }

    @Override
    @Transactional
    public ReportInstanceView submit(Integer orderId) {
        return submit(orderId, requireSingleRowId(orderId), ReportPdfVersion.TRIGGER_SUBMIT);
    }

    @Override
    @Transactional
    public ReportInstanceView submit(Integer orderId, String triggerSource) {
        return submit(orderId, requireSingleRowId(orderId), triggerSource);
    }

    @Override
    @Transactional
    public ReportInstanceView submit(Integer orderId, Integer repId) {
        return submit(orderId, repId, ReportPdfVersion.TRIGGER_SUBMIT);
    }

    @Override
    @Transactional
    public ReportInstanceView submit(Integer orderId, Integer repId, String triggerSource) {
        Integer operatorUid = currentUid();
        int signed = reportInstanceMapper.signOnSubmitRowWithRecordDoctor(repId, operatorUid);
        if (signed == 0) {
            throw lockConflict(orderId, operatorUid, "提交报告");
        }
        // the kernel 已出 fact (report-partition task 4): the status row's ISSUED lands
        // here - the cancel-refusal and snapshot-refresh guards read THIS status
        examReportMapper.markIssued(repId);
        // the aggregated 完成报告 edge (report-partition 2026-12-30): the ORDER flips
        // COMPLETED only when the last unsigned row signs - the remaining tabs keep
        // the order 诊断中
        Integer unsigned = Math.toIntExact(examReportMapper.selectCount(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<ExamReport>()
                        .eq(ExamReport::getOrderId, orderId)
                        .ne(ExamReport::getStatus, ExamReportStatus.ISSUED)
                        .eq(ExamReport::getDeleted, 0)));
        if (unsigned == 0) {
            examOrderStateMachineService.transition(orderId, ExamOrderStatus.COMPLETED, null);
        }
        // the row's lock release on the sign landing (user ruling 2026-12-08, the
        // RCP-aligned status-keyed lock): the OTHER rows keep the held lock while the
        // operator works on
        reportInstanceMapper.releaseOnSubmitRow(repId, operatorUid);
        ReportInstance signedInstance = readInstanceRowOrNull(repId);
        ReportContent signedContent = signedInstance == null ? null : signedInstance.getContent();
        OrderOperationLog priorAnchor = orderOperationLogMapper.selectOne(
                new LambdaQueryWrapper<OrderOperationLog>()
                        .eq(OrderOperationLog::getOrderId, orderId)
                        .isNotNull(OrderOperationLog::getSnapshot)
                        .orderByDesc(OrderOperationLog::getId)
                        .last("LIMIT 1"));
        List<OperationFieldChange> signChanges = null;
        String signDetail = null;
        if (priorAnchor != null && priorAnchor.getSnapshot() != null) {
            signChanges = OperationDiffs.diffReportContent(priorAnchor.getSnapshot(), signedContent);
            signDetail = signChanges != null
                    ? OperationDiffs.summarizeChanges("重开后修改", signChanges)
                    : "重开签发（报告内容未变更）";
        }
        logOperation(orderId, signedInstance == null ? null : signedInstance.getId(),
                "SUBMIT", signDetail, signChanges, signedContent);
        // the versioned PDF archive (report-pdf-at-complete, design D1/D2): the
        // PENDING row inserts INSIDE the sign transaction (the report lock is held -
        // no concurrent sign exists on the instance); the pipeline runs AFTER COMMIT
        // on the background worker (2026-12-10: the sign/compound-print response
        // never waits for the render chain). Prior versions are immutable history.
        if (signedInstance != null) {
            Date signTime = new Date();
            ReportPdfVersion prior = reportPdfVersionMapper.selectOne(
                    new LambdaQueryWrapper<ReportPdfVersion>()
                            .eq(ReportPdfVersion::getReportId, signedInstance.getId())
                            .orderByDesc(ReportPdfVersion::getVersion)
                            .last("LIMIT 1"));
            ReportPdfVersion versionRow = ReportPdfVersion.builder()
                    .reportId(signedInstance.getId())
                    .version((prior == null ? 0 : prior.getVersion()) + 1)
                    .archiveStatus(ReportPdfVersion.ARCHIVE_PENDING)
                    .triggerSource(triggerSource)
                    .generatedBy(operatorUid)
                    .generatedTime(signTime)
                    .build();
            reportPdfVersionMapper.insert(versionRow);
            Integer versionId = versionRow.getId();
            if (TransactionSynchronizationManager.isSynchronizationActive()) {
                TransactionSynchronizationManager.registerSynchronization(
                        new TransactionSynchronization() {
                            @Override
                            public void afterCommit() {
                                pdfArchiveService.archiveAsync(orderId, versionId);
                            }
                        });
            }
        }
        return buildRowView(repId);
    }

    @Override
    @Transactional
    public ReportBundleView abandon(Integer orderId) {
        Integer operatorUid = currentUid();
        // the any-ISSUED abandon guard (report-partition 2026-12-30): a partially
        // signed order is past the abandon boundary - the remaining rows complete
        // through re-enter + submit
        Integer issued = Math.toIntExact(examReportMapper.selectCount(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<ExamReport>()
                        .eq(ExamReport::getOrderId, orderId)
                        .eq(ExamReport::getStatus, ExamReportStatus.ISSUED)
                        .eq(ExamReport::getDeleted, 0)));
        if (issued > 0) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "已有已出报告，放弃无效（请完成剩余报告）: " + orderId);
        }
        int released = reportInstanceMapper.releaseOnAbandonClearingRecordDoctor(orderId, operatorUid);
        if (released == 0) {
            throw lockConflict(orderId, operatorUid, "放弃报告");
        }
        // the ONE sanctioned backward edge (design decision 2: 放弃回 REGISTERED) - the
        // state machine's forward-only table cannot express IN_DIAGNOSIS → REGISTERED,
        // so the lifecycle writes the token directly with the machine's own
        // read-guard-updateById mechanics, inside the SAME transaction as the release
        // (a diverged order throws here and rolls the release back)
        ExamOrder order = examOrderMapper.selectById(orderId);
        if (order == null || order.getStatus() != ExamOrderStatus.IN_DIAGNOSIS) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "检查单不在诊断中，放弃无效: " + orderId);
        }
        ExamOrder patch = new ExamOrder();
        patch.setId(orderId);
        patch.setStatus(ExamOrderStatus.REGISTERED);
        // null-ignoring update touches ONLY the status (the machine's own shape)
        examOrderMapper.updateById(patch);
        logOperation(orderId, null, "ABANDON", null);
        return buildBundle(orderId);
    }

    // ------------------------------------------------------------------ internals

    /** The operation-log writer (the full-lifecycle ruling, 2026-12-08): append-only,
     * the insert joins the caller's transaction (a refusal rolls the row back - a
     * refused operation never leaves a log line). */
    private void logOperation(Integer orderId, Integer reportId, String action, String detail) {
        logOperation(orderId, reportId, action, detail, null, null);
    }

    private void logOperation(Integer orderId, Integer reportId, String action, String detail,
            List<OperationFieldChange> changes, ReportContent snapshot) {
        orderOperationLogMapper.insert(OrderOperationLog.builder()
                .orderId(orderId)
                .reportId(reportId)
                .action(action)
                .detail(detail)
                .changes(changes == null || changes.isEmpty() ? null : changes)
                .snapshot(snapshot)
                .operateTime(new Date())
                .build());
    }

    @Override
    public List<RecordDoctorOption> listRecordDoctorOptions() {
        org.birdbro.common.core.R<List<org.birdbro.lumen.feign.system.UserInternalSummary>>
                answer = systemUserApi.listInternalEnabled();
        if (answer == null || answer.getData() == null) {
            return java.util.Collections.emptyList();
        }
        return answer.getData().stream()
                .filter(java.util.Objects::nonNull)
                .map(user -> RecordDoctorOption.builder()
                        .uid(user.getId())
                        .name(user.getName())
                        .build())
                .collect(java.util.stream.Collectors.toList());
    }

    @Override
    @Transactional
    public ReportInstanceView updateRecordDoctor(Integer orderId, Integer recordBy) {
        return updateRecordDoctor(orderId, requireSingleRowId(orderId), recordBy);
    }

    @Override
    @Transactional
    public ReportInstanceView updateRecordDoctor(Integer orderId, Integer repId,
            Integer recordBy) {
        Integer operatorUid = currentUid();
        ReportInstance instance = readInstanceRowOrNull(repId);
        if (instance == null) {
            throw ReportRefusals.missingInstance(orderId);
        }
        boolean ownerInDiagnosis = operatorUid.equals(instance.getLockOwnerUid())
                && ExamOrderStatus.IN_DIAGNOSIS.name().equals(instance.getStatus());
        if (!ownerInDiagnosis) {
            throw ReportRefusals.conflict(instance, operatorUid, "选择记录医生");
        }
        if (recordBy.equals(instance.getRecordBy())) {
            return buildRowView(repId);
        }
        assertRecordDoctorEnabled(recordBy);
        int selected = reportInstanceMapper.setRecordDoctorRowLocked(repId, operatorUid,
                recordBy);
        if (selected == 0) {
            throw lockConflict(orderId, operatorUid, "选择记录医生");
        }
        Map<Integer, String> names = doctorNames(java.util.stream.Stream
                .of(instance.getRecordBy(), recordBy)
                .collect(java.util.stream.Collectors.toList()));
        String before = instance.getRecordBy() == null
                ? null : names.get(instance.getRecordBy());
        String after = names.get(recordBy);
        List<OperationFieldChange> changes = java.util.Collections.singletonList(
                OperationFieldChange.builder()
                        .field("记录医生")
                        .before(before)
                        .after(after)
                        .build());
        logOperation(orderId, repId, "SET_RECORD_DOCTOR",
                "记录医生 " + (before == null ? "未选择" : before)
                        + " → " + (after == null ? String.valueOf(recordBy) : after),
                changes, null);
        return buildRowView(repId);
    }

    @Override
    public List<OrderOperationItem> listOperations(Integer orderId) {
        List<OrderOperationLog> logs = orderOperationLogMapper.selectList(
                new LambdaQueryWrapper<OrderOperationLog>()
                        .eq(OrderOperationLog::getOrderId, orderId)
                        .orderByDesc(OrderOperationLog::getOperateTime)
                        .orderByDesc(OrderOperationLog::getId));
        // the operator display names resolve through the system user directory - ONE
        // batched call for the row set's DISTINCT uid set (the registrar-name join
        // precedent); the degraded bands leave the names null, never a guess
        List<Integer> uids = logs.stream()
                .map(OrderOperationLog::getCreateBy)
                .filter(java.util.Objects::nonNull)
                .distinct()
                .collect(java.util.stream.Collectors.toList());
        Map<Integer, String> nameByUid = java.util.Collections.emptyMap();
        if (!uids.isEmpty()) {
            org.birdbro.common.core.R<List<org.birdbro.lumen.feign.system.UserInternalSummary>> answer =
                    systemUserApi.listInternalByIds(uids);
            if (answer != null && answer.getData() != null) {
                nameByUid = answer.getData().stream().collect(java.util.stream.Collectors.toMap(
                        org.birdbro.lumen.feign.system.UserInternalSummary::getId,
                        org.birdbro.lumen.feign.system.UserInternalSummary::getName,
                        (first, second) -> first));
            }
        }
        Map<Integer, String> names = nameByUid;
        return logs.stream()
                .map((log) -> OrderOperationItem.builder()
                        .id(log.getId())
                        .action(log.getAction())
                        .detail(log.getDetail())
                        .changes(log.getChanges())
                        .operatorName(log.getCreateBy() == null
                                ? null : names.get(log.getCreateBy()))
                        .operateTime(log.getOperateTime())
                        .build())
                .collect(java.util.stream.Collectors.toList());
    }

    /**
     * The flag-source anchor (us-report-workflow-sev batch 4, task 4.1 - the batch-2
     * transitional implementation's 归源对齐, design decision 3's 读模板 normals):
     * the over-range verdicts ride the SERVER-HELD copy - the PREVIOUS save's stored
     * document's normals (on the honest path, the server-served template skeleton's,
     * echoed verbatim) - whenever the stored structure still matches the submission
     * positionally (section count + section names + per-section measure counts +
     * measure labels - the template-owned structure riding verbatim), so a client
     * echoing tampered normals cannot manufacture the CURRENT save's verdicts. On any
     * structure drift (the first save after the empty enter skeleton, a re-applied
     * template - ruling #9's client-driven rebuild, including a same-shape template
     * swap) the submitted normals ARE the new anchor - the newly merged skeleton's
     * normals came from the server's own apply read.
     *
     * <p>The anchor TRAILS the document one save behind (the persisted jsonb is
     * verbatim): a tampered save that persists converges into the anchor from the
     * NEXT same-structure save onward - the defense is against the current
     * submission manufacturing its own verdicts, not a permanent template pin. The
     * honest client echoes the skeleton verbatim on every save, so the verdicts are
     * byte-identical to the pre-alignment behavior on every honest path - only drift
     * overrides. The anchor rides the kernel validator's ANCHOR overload (positions
     * beyond the anchor's shape fall back to the document's own normals); the
     * submitted document is never mutated here, so the verbatim-persistence contract
     * is independent of the save's call order.</p>
     */
    private ReportContent flagAnchor(ReportContent stored, ReportContent submitted) {
        if (!sameStructure(stored, submitted)) {
            return submitted;
        }
        return stored;
    }

    /** Positional structure equality: section count + names + measure counts + labels. */
    private boolean sameStructure(ReportContent stored, ReportContent submitted) {
        if (stored == null || stored.getSections() == null
                || submitted == null || submitted.getSections() == null
                || stored.getSections().size() != submitted.getSections().size()) {
            return false;
        }
        for (int s = 0; s < stored.getSections().size(); s++) {
            ReportSection storedSection = stored.getSections().get(s);
            ReportSection submittedSection = submitted.getSections().get(s);
            if (storedSection == null || submittedSection == null
                    || !java.util.Objects.equals(storedSection.getName(),
                            submittedSection.getName())) {
                return false;
            }
            List<ReportMeasure> storedMeasures = storedSection.getMeasures();
            List<ReportMeasure> submittedMeasures = submittedSection.getMeasures();
            int storedSize = storedMeasures == null ? 0 : storedMeasures.size();
            int submittedSize = submittedMeasures == null ? 0 : submittedMeasures.size();
            if (storedSize != submittedSize) {
                return false;
            }
            for (int m = 0; m < storedSize; m++) {
                ReportMeasure storedMeasure = storedMeasures.get(m);
                ReportMeasure submittedMeasure = submittedMeasures.get(m);
                if (storedMeasure == null || submittedMeasure == null
                        || !java.util.Objects.equals(storedMeasure.getLabel(),
                                submittedMeasure.getLabel())) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * The acting operator uid - the JWT principal (the same identity the audit fill
     * bridges into USER-HEADER). The security chain guarantees a principal past the
     * perm gate; {@code getUserId} asserts it explicitly (A0301) as belt-and-braces.
     */
    private Integer currentUid() {
        return SecurityUtils.getUserId();
    }

    /**
     * The empty enter skeleton: {@code {version:1, sections:[]}} - the sections stay
     * EMPTY (content sections 空值); the applied template's sections arrive through the
     * client-driven apply (ruling #9), never a server-side build.
     */
    private ReportContent emptySkeleton() {
        return ReportContent.builder().version(1)
                .sections(new java.util.ArrayList<>()).build();
    }

    /**
     * The lock-conflict refusal (the brief's 2.2 shape) - delegated to the shared
     * {@link ReportRefusals} shapes since batch 3 (the image writes answer the
     * IDENTICAL family; one source of truth for the response face).
     */
    /** The picker's fail-closed validation: only an enabled directory row may persist. */
    private void assertRecordDoctorEnabled(Integer recordBy) {
        org.birdbro.common.core.R<List<org.birdbro.lumen.feign.system.UserInternalSummary>>
                answer = systemUserApi.listInternalEnabled();
        boolean enabled = answer != null && answer.getData() != null
                && answer.getData().stream().anyMatch(user -> user != null
                        && recordBy.equals(user.getId()));
        if (!enabled) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "记录医生不存在或未启用: " + recordBy);
        }
    }

    /** One batched doctor-name read; an outage answers null names, never a guess. */
    private Map<Integer, String> doctorNames(List<Integer> uids) {
        List<Integer> live = uids.stream()
                .filter(java.util.Objects::nonNull)
                .distinct()
                .collect(java.util.stream.Collectors.toList());
        if (live.isEmpty()) {
            return java.util.Collections.emptyMap();
        }
        try {
            org.birdbro.common.core.R<List<org.birdbro.lumen.feign.system.UserInternalSummary>>
                    answer = systemUserApi.listInternalByIds(live);
            if (answer == null || answer.getData() == null) {
                return java.util.Collections.emptyMap();
            }
            return answer.getData().stream()
                    .filter(user -> user != null && user.getId() != null)
                    .collect(java.util.stream.Collectors.toMap(
                            org.birdbro.lumen.feign.system.UserInternalSummary::getId,
                            org.birdbro.lumen.feign.system.UserInternalSummary::getName,
                            (first, second) -> first));
        }
        catch (RuntimeException outage) {
            return java.util.Collections.emptyMap();
        }
    }

    private BusinessException lockConflict(Integer orderId, Integer callerUid,
            String action) {
        // the conflict face carries the FIRST live row (any row's owner identity is
        // the order-level conflict shape under the partition)
        ReportInstance instance = reportInstanceMapper.selectOne(
                new LambdaQueryWrapper<ReportInstance>()
                        .eq(ReportInstance::getOrderId, orderId)
                        .orderByAsc(ReportInstance::getId)
                        .last("LIMIT 1"));
        if (instance == null) {
            return ReportRefusals.missingInstance(orderId);
        }
        return ReportRefusals.conflict(instance, callerUid, action);
    }

    /**
     * The exam-start moment stamp (EIS 首次进报告页置位 同构): the FIRST enter writes the
     * enter moment to the order aggregate's 1:1 execution member ({@code
     * exam_execution.start_time} - the kernel's 检查开始 home); a pre-existing moment
     * (the exam physically started, MPPS IN PROGRESS) stays untouched.
     */
    private void stampExamStartIfAbsent(Integer orderId) {
        ExamExecution execution = examExecutionMapper.selectOne(
                new LambdaQueryWrapper<ExamExecution>()
                        .eq(ExamExecution::getOrderId, orderId));
        if (execution == null || execution.getStartTime() != null) {
            return;
        }
        ExamExecution patch = new ExamExecution();
        patch.setId(execution.getId());
        patch.setStartTime(new Date());
        // null-ignoring update touches ONLY the start moment (+ the audit fills)
        examExecutionMapper.updateById(patch);
    }

    /**
     * READ (task 3.1b): the coordination contract's 读实例 row - the same view the
     * lifecycle actions return, read with NO lock side effects at ANY status. A
     * never-entered order refuses with the A0440 missing-instance shape (the shared
     * {@link ReportRefusals} promise - review Minor#3's shape alignment).
     */
    @Override
    @Transactional(readOnly = true)
    public ReportInstanceView readInstance(Integer orderId) {
        return readInstance(orderId, requireSingleRowId(orderId));
    }

    @Override
    @Transactional(readOnly = true)
    public ReportInstanceView readInstance(Integer orderId, Integer repId) {
        ReportInstance instance = readInstanceRowOrNull(repId);
        if (instance == null) {
            throw ReportRefusals.missingInstance(orderId);
        }
        return toView(instance);
    }

    @Override
    @Transactional(readOnly = true)
    public ReportBundleView readBundle(Integer orderId) {
        return buildBundle(orderId);
    }

    // ------------------------------------------------- partition helpers (task 4)

    /** The order's live status rows, id ascending (the partition's stable tab order). */
    private List<ExamReport> statusRows(Integer orderId) {
        return examReportMapper.selectList(new LambdaQueryWrapper<ExamReport>()
                .eq(ExamReport::getOrderId, orderId)
                .eq(ExamReport::getDeleted, 0)
                .orderByAsc(ExamReport::getId));
    }

    /**
     * The legacy single-row delegate anchor: the orderId-keyed forms address THE one
     * report row - a multi-row order must carry the repId (A0400, never an implicit
     * first-row guess).
     */
    private Integer requireSingleRowId(Integer orderId) {
        List<ExamReport> rows = statusRows(orderId);
        if (rows.size() > 1) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "多报告检查单必须携带 repId（报告划分后一单多报告）: " + orderId);
        }
        if (rows.isEmpty()) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "检查单无报告行: " + orderId);
        }
        return rows.get(0).getId();
    }

    /** The row's document (content + lock pair), or null when never entered. */
    private ReportInstance readInstanceRowOrNull(Integer repId) {
        return reportInstanceMapper.selectOne(new LambdaQueryWrapper<ReportInstance>()
                .eq(ReportInstance::getReportId, repId));
    }

    /** The ROW view (content + paste list numberNo ascending + pool). */
    private ReportInstanceView buildRowView(Integer repId) {
        ReportInstance instance = readInstanceRowOrNull(repId);
        if (instance == null) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "报告实例不存在: report " + repId);
        }
        return toView(instance);
    }

    /**
     * The BUNDLE view - one instance view per status row, id ascending. A never-entered
     * row (no document row yet) surfaces as a SYNTHESIZED skeleton view (read-only -
     * the real document row lands on the enter grab; the split/merge responses and the
     * workbench refresh need every tab present even before the first enter).
     */
    private ReportBundleView buildBundle(Integer orderId) {
        List<ReportInstanceView> instances = new ArrayList<>();
        for (ExamReport row : statusRows(orderId)) {
            ReportInstance instance = readInstanceRowOrNull(row.getId());
            if (instance == null) {
                instance = ReportInstance.builder()
                        .orderId(orderId)
                        .reportId(row.getId())
                        .itemIds(row.getItemIds())
                        .content(emptySkeleton())
                        .status(ExamOrderStatus.REGISTERED.name())
                        .build();
            }
            instances.add(toView(instance));
        }
        return ReportBundleView.builder()
                .orderId(orderId)
                .instances(instances)
                .build();
    }

    /**
     * The entity &rarr; view assembly - delegated to the shared
     * {@link ReportViews#assemble} since batch 3 (the read/paste/unpin/reorder
     * responses carry the IDENTICAL face; the pool list order is now the explicit
     * creation order, id ascending).
     */
    private ReportInstanceView toView(ReportInstance instance) {
        return ReportViews.assemble(instance, reportImageMapper, captureFileMapper,
                systemUserApi, criticalValueMapper);
    }

    /** Serializes the content document through the app mapper (the NON_NULL face). */
    private String serialize(ReportContent content) {
        try {
            return objectMapper.writeValueAsString(content);
        } catch (JsonProcessingException e) {
            throw new BusinessException(ExceptionEnum.ERROR_B0001,
                    "报告内容序列化失败: " + e.getMessage(), e);
        }
    }
}
