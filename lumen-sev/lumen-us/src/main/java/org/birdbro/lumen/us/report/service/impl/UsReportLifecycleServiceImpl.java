package org.birdbro.lumen.us.report.service.impl;

import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.date.DateUtil;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.birdbro.common.enums.ExceptionEnum;
import org.birdbro.common.exception.BusinessException;
import org.birdbro.common.utils.SecurityUtils;

import org.birdbro.lumen.core.entity.ExamOrder;
import org.birdbro.lumen.core.entity.ExamOrderStatus;
import org.birdbro.lumen.core.entity.ExamExecution;
import org.birdbro.lumen.core.mapper.ExamExecutionMapper;
import org.birdbro.lumen.core.mapper.ExamOrderMapper;
import org.birdbro.lumen.core.report.entity.CaptureFile;
import org.birdbro.lumen.core.report.entity.ReportContent;
import org.birdbro.lumen.core.report.entity.ReportImage;
import org.birdbro.lumen.core.report.entity.ReportInstance;
import org.birdbro.lumen.core.report.mapper.CaptureFileMapper;
import org.birdbro.lumen.core.report.mapper.ReportImageMapper;
import org.birdbro.lumen.core.report.mapper.ReportInstanceMapper;
import org.birdbro.lumen.core.report.service.ReportContentValidator;
import org.birdbro.lumen.core.service.ExamOrderStateMachineService;

import org.birdbro.lumen.us.report.dto.CaptureFileItem;
import org.birdbro.lumen.us.report.dto.ReportDraftResult;
import org.birdbro.lumen.us.report.dto.ReportImageItem;
import org.birdbro.lumen.us.report.dto.ReportInstanceView;
import org.birdbro.lumen.us.report.service.UsReportLifecycleService;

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
        int saved = reportInstanceMapper.saveDraftLocked(orderId, operatorUid,
                serialize(content));
        if (saved == 0) {
            throw lockConflict(orderId, operatorUid, "保存草稿");
        }
        ReportInstanceView view = buildView(orderId);
        return ReportDraftResult.builder()
                .report(view)
                .overRangeFlags(reportContentValidator.computeOverRangeFlags(content))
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
     * The lock-conflict refusal (the brief's 2.2 shape): the A0440 conflict code (the
     * errors-spec A-class family, no invented code) with the OWNER identity and the
     * lock acquisition moment in the message; data stays null (the copied envelope).
     * The zero-row causes are distinguished honestly: no instance (never entered), a
     * free lock (nothing to operate on in that stage), a foreign owner (the conflict
     * itself), or the report standing outside IN_DIAGNOSIS (e.g. the double submit).
     */
    private BusinessException lockConflict(Integer orderId, Integer callerUid,
            String action) {
        ReportInstance instance = readInstanceOrNull(orderId);
        if (instance == null) {
            return new BusinessException(ExceptionEnum.ERROR_A0440,
                    "报告实例不存在（请先进入报告页）: order " + orderId);
        }
        Integer owner = instance.getLockOwnerUid();
        if (owner == null) {
            return new BusinessException(ExceptionEnum.ERROR_A0440,
                    action + "失败：报告未被锁定且不在诊断中（当前状态 "
                            + instance.getStatus() + "）");
        }
        if (!owner.equals(callerUid)) {
            // STATUS-AWARE: a signed report is DONE - the refusal says 已签发不可重复
            // 操作 (nobody is writing it); the in-progress 编写 shape fits only the
            // live IN_DIAGNOSIS hold (review Minor-1)
            if (isSigned(instance.getStatus())) {
                return new BusinessException(ExceptionEnum.ERROR_A0440,
                        "报告已由操作员 " + owner + " 签发，不可重复操作");
            }
            return new BusinessException(ExceptionEnum.ERROR_A0440,
                    action + "失败：报告正被操作员 " + owner + " 编写（自 "
                            + DateUtil.formatDateTime(instance.getLockAt()) + "）");
        }
        return new BusinessException(ExceptionEnum.ERROR_A0440,
                action + "失败：报告不在诊断中（当前状态 " + instance.getStatus() + "）");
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
     * The signed terminal states (提交即签 chain): COMPLETED is the signed landing,
     * PRINTED its print advance - a foreign-owner refusal on either says the report is
     * already SIGNED, never that someone is writing it.
     */
    private static boolean isSigned(String status) {
        return ExamOrderStatus.COMPLETED.name().equals(status)
                || ExamOrderStatus.PRINTED.name().equals(status);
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
     * The entity &rarr; view assembly: same-name scalars + the typed content copy via
     * the house idiom; the two child lists assemble explicitly (paste list numberNo
     * ascending - ruling #5; pool rows in creation order).
     */
    private ReportInstanceView toView(ReportInstance instance) {
        ReportInstanceView view = new ReportInstanceView();
        BeanUtil.copyProperties(instance, view, true);
        List<ReportImage> images = reportImageMapper.selectList(
                new LambdaQueryWrapper<ReportImage>()
                        .eq(ReportImage::getReportId, instance.getId())
                        .orderByAsc(ReportImage::getNumberNo));
        view.setImages(images.stream()
                .map(image -> ReportImageItem.builder()
                        .id(image.getId())
                        .captureFileId(image.getCaptureFileId())
                        .url(image.getUrl())
                        .numberNo(image.getNumberNo())
                        .build())
                .collect(Collectors.toList()));
        List<CaptureFile> captures = captureFileMapper.selectList(
                new LambdaQueryWrapper<CaptureFile>()
                        .eq(CaptureFile::getOrderId, instance.getOrderId()));
        view.setCaptures(captures.stream()
                .map(file -> CaptureFileItem.builder()
                        .id(file.getId())
                        .url(file.getUrl())
                        .mime(file.getMime())
                        .fileName(file.getFileName())
                        .build())
                .collect(Collectors.toList()));
        return view;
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
