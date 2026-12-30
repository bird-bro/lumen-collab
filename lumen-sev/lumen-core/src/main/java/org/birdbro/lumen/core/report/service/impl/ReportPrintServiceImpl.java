package org.birdbro.lumen.core.report.service.impl;

import java.util.Date;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.birdbro.common.core.R;
import org.birdbro.common.enums.ExceptionEnum;
import org.birdbro.common.exception.BusinessException;
import org.birdbro.common.utils.SecurityUtils;

import org.birdbro.lumen.core.exam.entity.ExamOrder;
import org.birdbro.lumen.core.exam.entity.ExamOrderStatus;
import org.birdbro.lumen.core.exam.entity.ExamItemRef;
import org.birdbro.lumen.core.exam.entity.OrderOperationLog;
import org.birdbro.lumen.core.exam.mapper.ExamOrderMapper;
import org.birdbro.lumen.core.exam.mapper.OrderOperationLogMapper;
import org.birdbro.lumen.core.exam.service.ExamOrderStateMachineService;
import org.birdbro.lumen.core.report.entity.ReportInstance;
import org.birdbro.lumen.core.report.entity.ReportPdfVersion;
import org.birdbro.lumen.core.report.entity.ReportPrintLog;
import org.birdbro.lumen.core.report.mapper.CaptureFileMapper;
import org.birdbro.lumen.core.report.mapper.ReportCriticalValueMapper;
import org.birdbro.lumen.core.report.mapper.ReportImageMapper;
import org.birdbro.lumen.core.report.mapper.ReportInstanceMapper;
import org.birdbro.lumen.core.report.mapper.ReportPrintLogMapper;
import org.birdbro.lumen.core.report.service.ReportContentValidator;
import org.birdbro.lumen.feign.system.PrintTemplateResolved;
import org.birdbro.lumen.feign.system.SettingPrintTemplateApi;
import org.birdbro.lumen.feign.system.SystemRoomApi;
import org.birdbro.lumen.feign.system.SystemUserApi;
import org.birdbro.lumen.core.report.dto.ReportPrintLogView;
import org.birdbro.lumen.core.report.dto.ReportPrintReport;
import org.birdbro.lumen.core.report.dto.ReportPrintView;
import org.birdbro.lumen.core.report.service.ReportLifecycleService;
import org.birdbro.lumen.core.report.service.ReportPrintService;
import org.birdbro.lumen.core.report.service.support.ReportPrintData;
import org.birdbro.lumen.core.report.service.support.ReportRefusals;
import org.birdbro.lumen.core.report.service.ReportApplyDeptResolver;

/**
 * {@link ReportPrintService} implementation (report-print-template batch 3;
 * report-pdf-at-complete re-homes the archive): thin - the template resolution rides
 * the internal Feign read, the state change rides the kernel machine, the print-data
 * assembly rides the shared {@link ReportPrintData}; this service composes them per
 * operator request. The print action runs ONE transaction (log row + machine
 * transition + instance mirror + operation log land together or not at all); a
 * 诊断中 input is the COMPOUND 完成-and-print verb (design D3): the lifecycle submit
 * (sign + version row) joins this transaction first, then the print flip. The PDF
 * archive rides the sign event (the lifecycle's after-commit hook), NOT the print -
 * a signed report's content is frozen, so prints reuse the existing archive.
 *
 * <p>The resolve is read INSIDE the transaction on purpose: the log row's template id
 * is a contract column, and the direct-URL local call is bounded by the Sentinel
 * fallback (the same trade the sign path makes with its mapper reads). A degraded
 * answer records a NULL template id and proceeds - the print never depends on the
 * template service.</p>
 *
 * @author birdbro
 */
@Service
public class ReportPrintServiceImpl implements ReportPrintService {

    private final ReportInstanceMapper reportInstanceMapper;
    private final ReportPrintLogMapper reportPrintLogMapper;
    private final ExamOrderMapper examOrderMapper;
    private final ExamOrderStateMachineService examOrderStateMachineService;
    private final ReportContentValidator reportContentValidator;
    private final SettingPrintTemplateApi settingPrintTemplateApi;
    private final SystemUserApi systemUserApi;
    private final SystemRoomApi systemRoomApi;
    private final ReportImageMapper reportImageMapper;
    private final CaptureFileMapper captureFileMapper;
    private final ReportApplyDeptResolver applyDeptResolver;

    /** The operation-log writer (the full-lifecycle ruling, 2026-12-08): PRINT joins
     *  the register/enter/draft/submit family on the order timeline. */
    @Autowired
    private OrderOperationLogMapper orderOperationLogMapper;

    /** The critical-value event reader (us-report-critical-value-sev) - ADDITIVE-DI
     *  field form: the print constructor stays byte-identical. */
    @Autowired
    private ReportCriticalValueMapper criticalValueMapper;

    /**
     * The compound-print sign arm (report-pdf-at-complete, design D3). Field-injected
     * ADDITIVE-DI form: the lifecycle submit joins THIS transaction (sign + version
     * row + release + SUBMIT op log) before the print flip - the constructor stays
     * byte-identical (the documented LogController precedent). One direction only:
     * the lifecycle never injects the print service.
     */
    @Autowired
    private ReportLifecycleService reportLifecycleService;

    public ReportPrintServiceImpl(ReportInstanceMapper reportInstanceMapper,
            ReportPrintLogMapper reportPrintLogMapper, ExamOrderMapper examOrderMapper,
            ExamOrderStateMachineService examOrderStateMachineService,
            ReportContentValidator reportContentValidator,
            SettingPrintTemplateApi settingPrintTemplateApi, SystemUserApi systemUserApi,
            SystemRoomApi systemRoomApi, ReportImageMapper reportImageMapper,
            CaptureFileMapper captureFileMapper, ObjectProvider<ReportApplyDeptResolver> applyDeptResolverProvider) {
        this.reportInstanceMapper = reportInstanceMapper;
        this.reportPrintLogMapper = reportPrintLogMapper;
        this.examOrderMapper = examOrderMapper;
        this.examOrderStateMachineService = examOrderStateMachineService;
        this.reportContentValidator = reportContentValidator;
        this.settingPrintTemplateApi = settingPrintTemplateApi;
        this.systemUserApi = systemUserApi;
        this.systemRoomApi = systemRoomApi;
        this.reportImageMapper = reportImageMapper;
        this.captureFileMapper = captureFileMapper;
        this.applyDeptResolver = applyDeptResolverProvider.getIfAvailable();
    }

    @Override
    @Transactional(readOnly = true)
    public ReportPrintView printView(Integer orderId) {
        return printView(orderId, singleRowId(orderId));
    }

    @Override
    public ReportPrintView printView(Integer orderId, Integer repId) {
        ReportInstance instance = readInstanceRowOrNull(repId);
        if (instance == null) {
            throw ReportRefusals.missingInstance(orderId);
        }
        // the ALL-STATE read (user ruling 2026-12-10: 预览 checks the print look in
        // EVERY status and changes nothing - the signed guard is retired)
        ExamOrder order = requireOrder(orderId);
        PrintTemplateResolved template = resolveTemplate(order);
        return buildView(order, instance, template, new Date());
    }

    @Override
    @Transactional
    public ReportPrintView print(Integer orderId) {
        return print(orderId, singleRowId(orderId));
    }

    @Override
    public ReportPrintView print(Integer orderId, Integer repId) {
        Integer operatorUid = SecurityUtils.getUserId();
        ReportInstance instance = readInstanceRowOrNull(repId);
        if (instance == null) {
            throw ReportRefusals.missingInstance(orderId);
        }
        // the COMPOUND verb (design D3): a 诊断中 print = sign first - the lifecycle
        // submit joins this transaction (CAS lock-owner check, machine COMPLETED,
        // release, SUBMIT op log, PDF-version row carrying the COMPOUND_PRINT trigger)
        if (ExamOrderStatus.IN_DIAGNOSIS.name().equals(instance.getStatus())) {
            // the empty-findings gate (user ruling 2026-12-10): the compound verb
            // signs, so a blank 所见 refuses BEFORE any state change
            if (instance.getContent() == null
                    || StrUtil.isBlank(instance.getContent().getFindingsText())) {
                throw new BusinessException(ExceptionEnum.ERROR_A0400,
                        "打印失败：影像学所见为空，请先书写所见");
            }
            reportLifecycleService.submit(orderId, repId,
                    ReportPdfVersion.TRIGGER_COMPOUND_PRINT);
            instance = readInstanceRowOrNull(repId);
        }
        if (!ExamOrderStatus.COMPLETED.name().equals(instance.getStatus())
                && !ExamOrderStatus.PRINTED.name().equals(instance.getStatus())) {
            throw ReportRefusals.notSigned(instance, "打印");
        }
        ExamOrder order = requireOrder(orderId);
        // the FIRST print rides the kernel machine (the PRINTED token already exists);
        // a reprint (already PRINTED) appends its log row with NO transition
        if (ExamOrderStatus.COMPLETED.name().equals(instance.getStatus())) {
            examOrderStateMachineService.transition(orderId, ExamOrderStatus.PRINTED, null);
            if (reportInstanceMapper.markPrintedRow(repId) == 0) {
                // the instance moved under us (a concurrent recall) - the machine's own
                // read-guard shape: the refusal rolls the whole transaction back
                throw new BusinessException(ExceptionEnum.ERROR_A0400,
                        "报告状态已变化，打印无效: " + orderId);
            }
        }
        PrintTemplateResolved template = resolveTemplate(order);
        Date printTime = new Date();
        ReportPrintLog logRow = ReportPrintLog.builder()
                .reportId(instance.getId())
                .templateId(template == null ? null : template.getId())
                .printBy(operatorUid)
                .printTime(printTime)
                .build();
        reportPrintLogMapper.insert(logRow);
        orderOperationLogMapper.insert(OrderOperationLog.builder()
                .orderId(orderId)
                .reportId(instance.getId())
                .action("PRINT")
                .operateTime(printTime)
                .build());
        return buildView(order, readInstanceRowOrNull(repId), template, printTime);
    }

    @Override
    @Transactional(readOnly = true)
    public ReportPrintLogView latestLog(Integer orderId) {
        ReportInstance instance = readInstanceRowOrNull(singleRowId(orderId));
        if (instance == null) {
            return null;
        }
        ReportPrintLog log = reportPrintLogMapper.selectOne(new LambdaQueryWrapper<ReportPrintLog>()
                .eq(ReportPrintLog::getReportId, instance.getId())
                .orderByDesc(ReportPrintLog::getId)
                .last("LIMIT 1"));
        if (log == null) {
            return null;
        }
        return ReportPrintLogView.builder()
                .pdfUrl(log.getPdfUrl())
                .archiveStatus(log.getArchiveStatus())
                .printTime(log.getPrintTime())
                .build();
    }

    // ------------------------------------------------------------------ internals

    private ExamOrder requireOrder(Integer orderId) {
        ExamOrder order = examOrderMapper.selectById(orderId);
        if (order == null || Integer.valueOf(1).equals(order.getDeleted())) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "检查单不存在: " + orderId);
        }
        return order;
    }

    /** The internal resolve read (degraded answer = null template, never a guess).
     *  The exam-type token rides the order's exam items (dict-1024 modality VALUE,
     *  V65 re-anchor); a token-less order falls to the default template. */
    private PrintTemplateResolved resolveTemplate(ExamOrder order) {
        String modality = null;
        if (CollUtil.isNotEmpty(order.getExamItems())) {
            for (ExamItemRef item : order.getExamItems()) {
                if (StrUtil.isNotBlank(item.getModality())) {
                    modality = item.getModality();
                    break;
                }
            }
        }
        R<PrintTemplateResolved> answer = settingPrintTemplateApi.resolveInternal(modality);
        return answer == null ? null : answer.getData();
    }

    /** The {@code {template, report}} payload assembly (the shared static face).
     *  申请科室 rides the US registration extension (degraded read - a missing
     *  ext row or a failing read never breaks the print). */
    private ReportPrintView buildView(ExamOrder order, ReportInstance instance,
            PrintTemplateResolved template, Date printTime) {
        ReportPrintReport report = ReportPrintData.assemble(order, instance,
                reportContentValidator, systemUserApi, systemRoomApi, reportImageMapper,
                captureFileMapper, applyDept(order.getId()), printTime,
                criticalValueMapper.selectLiveByOrderId(order.getId()));
        return ReportPrintView.builder()
                .orderId(order.getId())
                .reportId(instance.getId())
                .status(instance.getStatus())
                .repTempId(instance.getRepTempId())
                .template(template)
                .report(report)
                .build();
    }

    private ReportInstance readInstanceRowOrNull(Integer repId) {
        return reportInstanceMapper.selectOne(new LambdaQueryWrapper<ReportInstance>()
                .eq(ReportInstance::getReportId, repId));
    }

    /**
     * The legacy single-row delegate anchor (report-partition 4.4): the order-keyed
     * print forms address THE one report row - a multi-row order must carry the repId.
     */
    private Integer singleRowId(Integer orderId) {
        java.util.List<Integer> ids = reportInstanceMapper.selectList(
                        new LambdaQueryWrapper<ReportInstance>()
                                .eq(ReportInstance::getOrderId, orderId)
                                .eq(ReportInstance::getDeleted, 0)
                                .orderByAsc(ReportInstance::getReportId))
                .stream().map(ReportInstance::getReportId)
                .collect(java.util.stream.Collectors.toList());
        if (ids.size() > 1) {
            throw new org.birdbro.common.exception.BusinessException(
                    org.birdbro.common.enums.ExceptionEnum.ERROR_A0400,
                    "多报告检查单必须携带 repId（报告划分后一单多报告）: " + orderId);
        }
        if (ids.isEmpty()) {
            throw new org.birdbro.common.exception.BusinessException(
                    org.birdbro.common.enums.ExceptionEnum.ERROR_A0400,
                    "检查单无报告行: " + orderId);
        }
        return ids.get(0);
    }

    /** The host-supplied 申请科室 resolver (degraded read = null). */
    private String applyDept(Integer orderId) {
        return applyDeptResolver == null ? null : applyDeptResolver.applyDept(orderId);
    }
}
