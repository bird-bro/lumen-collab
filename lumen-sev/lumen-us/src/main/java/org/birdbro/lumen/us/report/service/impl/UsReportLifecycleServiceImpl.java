package org.birdbro.lumen.us.report.service.impl;

import java.util.Date;
import java.util.List;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.birdbro.common.enums.ExceptionEnum;
import org.birdbro.common.exception.BusinessException;
import org.birdbro.common.utils.SecurityUtils;

import org.birdbro.lumen.core.exam.entity.ExamOrder;
import org.birdbro.lumen.core.exam.entity.ExamOrderStatus;
import org.birdbro.lumen.core.exam.entity.ExamExecution;
import org.birdbro.lumen.core.exam.mapper.ExamExecutionMapper;
import org.birdbro.lumen.core.exam.mapper.ExamOrderMapper;
import org.birdbro.lumen.core.report.entity.ReportContent;
import org.birdbro.lumen.core.report.entity.ReportInstance;
import org.birdbro.lumen.core.report.entity.ReportMeasure;
import org.birdbro.lumen.core.report.entity.ReportSection;
import org.birdbro.lumen.core.report.mapper.CaptureFileMapper;
import org.birdbro.lumen.core.report.mapper.ReportImageMapper;
import org.birdbro.lumen.core.report.mapper.ReportInstanceMapper;
import org.birdbro.lumen.core.report.service.ReportContentValidator;
import org.birdbro.lumen.core.exam.service.ExamOrderStateMachineService;

import org.birdbro.lumen.us.report.dto.ReportDraftResult;
import org.birdbro.lumen.us.report.dto.ReportInstanceView;
import org.birdbro.lumen.us.report.service.UsReportLifecycleService;
import org.birdbro.lumen.us.report.service.support.UsReportRefusals;
import org.birdbro.lumen.us.report.service.support.UsReportViews;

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
public class UsReportLifecycleServiceImpl implements UsReportLifecycleService {

    private final ReportInstanceMapper reportInstanceMapper;
    private final ReportImageMapper reportImageMapper;
    private final CaptureFileMapper captureFileMapper;
    private final ExamOrderMapper examOrderMapper;
    private final ExamExecutionMapper examExecutionMapper;
    private final ExamOrderStateMachineService examOrderStateMachineService;
    private final ReportContentValidator reportContentValidator;
    private final ObjectMapper objectMapper;

    public UsReportLifecycleServiceImpl(ReportInstanceMapper reportInstanceMapper,
            ReportImageMapper reportImageMapper, CaptureFileMapper captureFileMapper,
            ExamOrderMapper examOrderMapper, ExamExecutionMapper examExecutionMapper,
            ExamOrderStateMachineService examOrderStateMachineService,
            ReportContentValidator reportContentValidator,
            ObjectMapper objectMapper) {
        this.reportInstanceMapper = reportInstanceMapper;
        this.reportImageMapper = reportImageMapper;
        this.captureFileMapper = captureFileMapper;
        this.examOrderMapper = examOrderMapper;
        this.examExecutionMapper = examExecutionMapper;
        this.examOrderStateMachineService = examOrderStateMachineService;
        this.reportContentValidator = reportContentValidator;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional
    public ReportInstanceView enter(Integer orderId) {
        Integer operatorUid = currentUid();
        int acquired = reportInstanceMapper.acquireEnterLock(orderId, operatorUid,
                serialize(emptySkeleton()));
        if (acquired == 0) {
            throw lockConflict(orderId, operatorUid, "进入报告");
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
        return buildView(orderId);
    }

    @Override
    @Transactional
    public ReportDraftResult saveDraft(Integer orderId, ReportContent content) {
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
        ReportInstance prior = readInstanceOrNull(orderId);
        if (prior != null) {
            stored = prior.getContent();
        }
        int saved = reportInstanceMapper.saveDraftLocked(orderId, operatorUid,
                serialize(content));
        if (saved == 0) {
            throw lockConflict(orderId, operatorUid, "保存草稿");
        }
        ReportInstanceView view = buildView(orderId);
        return ReportDraftResult.builder()
                .report(view)
                .overRangeFlags(reportContentValidator.computeOverRangeFlags(content,
                        flagAnchor(stored, content)))
                .build();
    }

    @Override
    @Transactional
    public ReportInstanceView submit(Integer orderId) {
        Integer operatorUid = currentUid();
        int signed = reportInstanceMapper.signOnSubmit(orderId, operatorUid);
        if (signed == 0) {
            throw lockConflict(orderId, operatorUid, "提交报告");
        }
        examOrderStateMachineService.transition(orderId, ExamOrderStatus.COMPLETED, null);
        return buildView(orderId);
    }

    @Override
    @Transactional
    public ReportInstanceView abandon(Integer orderId) {
        Integer operatorUid = currentUid();
        int released = reportInstanceMapper.releaseOnAbandon(orderId, operatorUid);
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
        return buildView(orderId);
    }

    // ------------------------------------------------------------------ internals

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
     * {@link UsReportRefusals} shapes since batch 3 (the image writes answer the
     * IDENTICAL family; one source of truth for the response face).
     */
    private BusinessException lockConflict(Integer orderId, Integer callerUid,
            String action) {
        ReportInstance instance = readInstanceOrNull(orderId);
        if (instance == null) {
            return UsReportRefusals.missingInstance(orderId);
        }
        return UsReportRefusals.conflict(instance, callerUid, action);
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
     * {@link UsReportRefusals} promise - review Minor#3's shape alignment).
     */
    @Override
    @Transactional(readOnly = true)
    public ReportInstanceView readInstance(Integer orderId) {
        ReportInstance instance = readInstanceOrNull(orderId);
        if (instance == null) {
            throw UsReportRefusals.missingInstance(orderId);
        }
        return toView(instance);
    }

    private ReportInstance readInstanceOrNull(Integer orderId) {
        return reportInstanceMapper.selectOne(new LambdaQueryWrapper<ReportInstance>()
                .eq(ReportInstance::getOrderId, orderId));
    }

    private ReportInstanceView buildView(Integer orderId) {
        ReportInstance instance = readInstanceOrNull(orderId);
        if (instance == null) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "报告实例不存在: order " + orderId);
        }
        return toView(instance);
    }

    /**
     * The entity &rarr; view assembly - delegated to the shared
     * {@link UsReportViews#assemble} since batch 3 (the read/paste/unpin/reorder
     * responses carry the IDENTICAL face; the pool list order is now the explicit
     * creation order, id ascending).
     */
    private ReportInstanceView toView(ReportInstance instance) {
        return UsReportViews.assemble(instance, reportImageMapper, captureFileMapper);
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
