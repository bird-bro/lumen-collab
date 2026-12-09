package org.birdbro.lumen.us.report.service.impl;

import java.util.Date;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import org.birdbro.common.core.R;
import org.birdbro.common.enums.ExceptionEnum;
import org.birdbro.common.exception.BusinessException;
import org.birdbro.common.utils.SecurityUtils;

import org.birdbro.lumen.core.exam.entity.ExamOrder;
import org.birdbro.lumen.core.exam.entity.ExamOrderStatus;
import org.birdbro.lumen.core.exam.entity.OrderOperationLog;
import org.birdbro.lumen.core.exam.mapper.ExamOrderMapper;
import org.birdbro.lumen.core.exam.mapper.OrderOperationLogMapper;
import org.birdbro.lumen.core.exam.service.ExamOrderStateMachineService;
import org.birdbro.lumen.core.report.entity.ReportInstance;
import org.birdbro.lumen.core.report.entity.ReportPrintLog;
import org.birdbro.lumen.core.report.mapper.CaptureFileMapper;
import org.birdbro.lumen.core.report.mapper.ReportImageMapper;
import org.birdbro.lumen.core.report.mapper.ReportInstanceMapper;
import org.birdbro.lumen.core.report.mapper.ReportPrintLogMapper;
import org.birdbro.lumen.core.report.service.ReportContentValidator;
import org.birdbro.lumen.feign.system.PrintTemplateResolved;
import org.birdbro.lumen.feign.system.SettingPrintTemplateApi;
import org.birdbro.lumen.feign.system.SystemRoomApi;
import org.birdbro.lumen.feign.system.SystemUserApi;
import org.birdbro.lumen.us.report.dto.ReportPrintLogView;
import org.birdbro.lumen.us.report.dto.ReportPrintReport;
import org.birdbro.lumen.us.report.dto.ReportPrintView;
import org.birdbro.lumen.us.report.service.UsReportPrintArchiveService;
import org.birdbro.lumen.us.report.service.UsReportPrintService;
import org.birdbro.lumen.us.report.service.support.UsReportPrintData;
import org.birdbro.lumen.us.report.service.support.UsReportRefusals;

/**
 * {@link UsReportPrintService} implementation (report-print-template batch 3): thin -
 * the template resolution rides the internal Feign read, the state change rides the
 * kernel machine, the print-data assembly rides the shared {@link UsReportPrintData};
 * this service composes them per operator request. The print action runs ONE
 * transaction (log row + machine transition + instance mirror + operation log land
 * together or not at all) and queues the archive on an AFTER-COMMIT synchronization -
 * the hook runs outside the transaction, so a pipeline failure can never roll the
 * print back.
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
public class UsReportPrintServiceImpl implements UsReportPrintService {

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

    /** The operation-log writer (the full-lifecycle ruling, 2026-12-08): PRINT joins
     *  the register/enter/draft/submit family on the order timeline. */
    @Autowired
    private OrderOperationLogMapper orderOperationLogMapper;

    /**
     * The after-commit archive queue target (report-print-template batch 3, design
     * D5). Field-injected ADDITIVE-DI form: the archive reads back through this
     * service's print view, so the pair forms a cycle only a field can resolve (the
     * documented LogController precedent).
     */
    @Autowired
    private UsReportPrintArchiveService printArchiveService;

    public UsReportPrintServiceImpl(ReportInstanceMapper reportInstanceMapper,
            ReportPrintLogMapper reportPrintLogMapper, ExamOrderMapper examOrderMapper,
            ExamOrderStateMachineService examOrderStateMachineService,
            ReportContentValidator reportContentValidator,
            SettingPrintTemplateApi settingPrintTemplateApi, SystemUserApi systemUserApi,
            SystemRoomApi systemRoomApi, ReportImageMapper reportImageMapper,
            CaptureFileMapper captureFileMapper) {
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
    }

    @Override
    @Transactional(readOnly = true)
    public ReportPrintView printView(Integer orderId) {
        ReportInstance instance = signedInstance(orderId, "打印预览");
        ExamOrder order = requireOrder(orderId);
        PrintTemplateResolved template = resolveTemplate(instance.getRepTempId());
        return buildView(order, instance, template, new Date());
    }

    @Override
    @Transactional
    public ReportPrintView print(Integer orderId) {
        Integer operatorUid = SecurityUtils.getUserId();
        ReportInstance instance = signedInstance(orderId, "打印");
        ExamOrder order = requireOrder(orderId);
        // the FIRST print rides the kernel machine (the PRINTED token already exists);
        // a reprint (already PRINTED) appends its log row with NO transition
        if (ExamOrderStatus.COMPLETED.name().equals(instance.getStatus())) {
            examOrderStateMachineService.transition(orderId, ExamOrderStatus.PRINTED, null);
            if (reportInstanceMapper.markPrinted(orderId) == 0) {
                // the instance moved under us (a concurrent recall) - the machine's own
                // read-guard shape: the refusal rolls the whole transaction back
                throw new BusinessException(ExceptionEnum.ERROR_A0400,
                        "报告状态已变化，打印无效: " + orderId);
            }
        }
        PrintTemplateResolved template = resolveTemplate(instance.getRepTempId());
        Date printTime = new Date();
        ReportPrintLog logRow = ReportPrintLog.builder()
                .reportId(instance.getId())
                .templateId(template == null ? null : template.getId())
                .archiveStatus(ReportPrintLog.ARCHIVE_PENDING)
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
        // the archive queue rides the AFTER-COMMIT hook (design D5): never inside the
        // transaction - the pipeline (template + shell + sidecar) is runtime-optional
        Integer logId = logRow.getId();
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            printArchiveService.archive(orderId, logId);
                        }
                    });
        }
        return buildView(order, readInstanceOrNull(orderId), template, printTime);
    }

    @Override
    @Transactional(readOnly = true)
    public ReportPrintLogView latestLog(Integer orderId) {
        ReportInstance instance = readInstanceOrNull(orderId);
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

    /** The signed-instance guard: missing row refuses A0440, unsigned refuses A0400
     *  (no log row, no status change - the transaction never opened a write). */
    private ReportInstance signedInstance(Integer orderId, String action) {
        ReportInstance instance = readInstanceOrNull(orderId);
        if (instance == null) {
            throw UsReportRefusals.missingInstance(orderId);
        }
        if (!ExamOrderStatus.COMPLETED.name().equals(instance.getStatus())
                && !ExamOrderStatus.PRINTED.name().equals(instance.getStatus())) {
            throw UsReportRefusals.notSigned(instance, action);
        }
        return instance;
    }

    private ExamOrder requireOrder(Integer orderId) {
        ExamOrder order = examOrderMapper.selectById(orderId);
        if (order == null || Integer.valueOf(1).equals(order.getDeleted())) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "检查单不存在: " + orderId);
        }
        return order;
    }

    /** The internal resolve read (degraded answer = null template, never a guess). */
    private PrintTemplateResolved resolveTemplate(Integer repTempId) {
        R<PrintTemplateResolved> answer = settingPrintTemplateApi.resolveInternal(repTempId);
        return answer == null ? null : answer.getData();
    }

    /** The {@code {template, report}} payload assembly (the shared static face). */
    private ReportPrintView buildView(ExamOrder order, ReportInstance instance,
            PrintTemplateResolved template, Date printTime) {
        ReportPrintReport report = UsReportPrintData.assemble(order, instance,
                reportContentValidator, systemUserApi, systemRoomApi, reportImageMapper,
                captureFileMapper, printTime);
        return ReportPrintView.builder()
                .orderId(order.getId())
                .reportId(instance.getId())
                .status(instance.getStatus())
                .repTempId(instance.getRepTempId())
                .template(template)
                .report(report)
                .build();
    }

    private ReportInstance readInstanceOrNull(Integer orderId) {
        return reportInstanceMapper.selectOne(new LambdaQueryWrapper<ReportInstance>()
                .eq(ReportInstance::getOrderId, orderId));
    }
}
