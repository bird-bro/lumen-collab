package org.birdbro.lumen.core.report.service.impl;

import java.util.Date;

import java.util.List;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.birdbro.common.enums.ExceptionEnum;
import org.birdbro.common.exception.BusinessException;
import org.birdbro.common.utils.SecurityUtils;

import org.birdbro.lumen.core.exam.entity.ExamOrder;
import org.birdbro.lumen.core.exam.entity.ExamOrderStatus;
import org.birdbro.lumen.core.exam.entity.OrderOperationLog;
import org.birdbro.lumen.core.exam.mapper.ExamOrderMapper;
import org.birdbro.lumen.core.exam.mapper.OrderOperationLogMapper;
import org.birdbro.lumen.core.report.entity.ReportCriticalValue;
import org.birdbro.lumen.core.report.entity.ReportInstance;
import org.birdbro.lumen.core.report.mapper.CaptureFileMapper;
import org.birdbro.lumen.core.report.mapper.ReportCriticalValueMapper;
import org.birdbro.lumen.core.report.mapper.ReportImageMapper;
import org.birdbro.lumen.core.report.mapper.ReportInstanceMapper;
import org.birdbro.lumen.feign.system.SystemUserApi;
import cn.hutool.core.util.StrUtil;

import org.birdbro.lumen.core.report.dto.ReportCriticalValueRequest;
import org.birdbro.lumen.core.report.dto.ReportInstanceView;
import org.birdbro.lumen.core.report.service.ReportCriticalValueService;
import org.birdbro.lumen.core.report.service.support.ReportViews;

/**
 * The critical-value closed loop (us-report-critical-value-sev): one live event per
 * report, REPORTED -> CONFIRMED, with the doctor-entered text snapshotted at report time.
 * The report-row lock serializes replacement/confirmation; conditional SQL is the
 * second line of defense.
 *
 * @author birdbro
 */
@Service
public class ReportCriticalValueServiceImpl implements ReportCriticalValueService {

    private final ReportCriticalValueMapper criticalValueMapper;
    private final ReportInstanceMapper reportInstanceMapper;
    private final ReportImageMapper reportImageMapper;
    private final CaptureFileMapper captureFileMapper;
    private final ExamOrderMapper examOrderMapper;
    private final OrderOperationLogMapper orderOperationLogMapper;

    @org.springframework.beans.factory.annotation.Autowired
    private SystemUserApi systemUserApi;

    public ReportCriticalValueServiceImpl(ReportCriticalValueMapper criticalValueMapper,
            ReportInstanceMapper reportInstanceMapper,
            ReportImageMapper reportImageMapper,
            CaptureFileMapper captureFileMapper,
            ExamOrderMapper examOrderMapper,
            OrderOperationLogMapper orderOperationLogMapper) {
        this.criticalValueMapper = criticalValueMapper;
        this.reportInstanceMapper = reportInstanceMapper;
        this.reportImageMapper = reportImageMapper;
        this.captureFileMapper = captureFileMapper;
        this.examOrderMapper = examOrderMapper;
        this.orderOperationLogMapper = orderOperationLogMapper;
    }

    @Override
    @Transactional
    public ReportInstanceView report(Integer orderId, ReportCriticalValueRequest request) {
        return report(orderId, singleDocumentRowId(orderId), request);
    }

    @Override
    @Transactional
    public ReportInstanceView report(Integer orderId, Integer repId,
            ReportCriticalValueRequest request) {
        Integer operatorUid = SecurityUtils.getUserId();
        ReportInstance instance = lockReportRow(repId, operatorUid);
        assertOrderActionable(orderId);
        String criticalText = request == null
                ? null : StrUtil.trimToNull(request.getCriticalText());
        if (criticalText == null) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400, "请填写危急值");
        }
        ReportCriticalValue live = criticalValueMapper.selectLiveByReportId(instance.getId());
        if (live != null && "CONFIRMED".equals(live.getStatus())) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400, "危急值已确认，不能再次上报");
        }
        // The live-row partial unique index allows one live row; superseding a pending
        // report keeps the old audit trail in soft-deleted history, not a UI overwrite.
        if (live != null) {
            criticalValueMapper.deleteLiveForReplacement(instance.getId(), operatorUid);
            logOperation(orderId, instance.getId(), "CRITICAL_REPLACE",
                    "更正危急值: " + live.getCriticalText());
        }
        Date now = new Date();
        ReportCriticalValue event = ReportCriticalValue.builder()
                .orderId(orderId)
                .reportId(instance.getId())
                .criticalText(criticalText)
                .status("REPORTED")
                .reportedBy(operatorUid)
                .reportedAt(now)
                .build();
        criticalValueMapper.insert(event);
        logOperation(orderId, instance.getId(), "CRITICAL_REPORT",
                "上报危急值: " + event.getCriticalText());
        return buildView(repId);
    }

    @Override
    @Transactional
    public ReportInstanceView confirm(Integer orderId) {
        return confirm(orderId, singleDocumentRowId(orderId));
    }

    @Override
    @Transactional
    public ReportInstanceView confirm(Integer orderId, Integer repId) {
        Integer operatorUid = SecurityUtils.getUserId();
        ReportInstance instance = lockReportRow(repId, operatorUid);
        assertOrderActionable(orderId);
        int confirmed = criticalValueMapper.confirmLiveReported(instance.getId(), operatorUid);
        if (confirmed == 0) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400, "没有待确认的危急值");
        }
        ReportCriticalValue live = criticalValueMapper.selectLiveByReportId(instance.getId());
        logOperation(orderId, instance.getId(), "CRITICAL_CONFIRM",
                "确认危急值: " + (live == null ? "" : live.getCriticalText()));
        return buildView(repId);
    }

    @Override
    @Transactional
    public ReportInstanceView cancel(Integer orderId) {
        return cancel(orderId, singleDocumentRowId(orderId));
    }

    @Override
    @Transactional
    public ReportInstanceView cancel(Integer orderId, Integer repId) {
        Integer operatorUid = SecurityUtils.getUserId();
        ReportInstance instance = lockReportRow(repId, operatorUid);
        assertOrderActionable(orderId);
        ReportCriticalValue live = criticalValueMapper.selectLiveByReportId(instance.getId());
        boolean cancellable = live != null
                && ("REPORTED".equals(live.getStatus())
                        || "CONFIRMED".equals(live.getStatus()));
        if (!cancellable) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400, "没有可撤销的危急值");
        }
        int cancelled = criticalValueMapper.cancelLive(instance.getId(), operatorUid);
        if (cancelled == 0) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400, "危急值状态已变化，撤销无效");
        }
        logOperation(orderId, instance.getId(), "CRITICAL_CANCEL",
                ("CONFIRMED".equals(live.getStatus()) ? "撤销已确认危急值: " : "撤销危急值: ")
                        + live.getCriticalText());
        return buildView(repId);
    }

    /** The serialization point: one report-row lock covers read/replacement/confirm. */
    private ReportInstance lockReport(Integer orderId, Integer operatorUid) {
        Integer reportId = reportInstanceMapper.selectOrderIdForUpdate(orderId);
        if (reportId == null) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "报告实例不存在: order " + orderId);
        }
        ReportInstance instance = reportInstanceMapper.selectById(reportId);
        if (instance == null || Integer.valueOf(1).equals(instance.getDeleted())) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "报告实例不存在: order " + orderId);
        }
        if ("IN_DIAGNOSIS".equals(instance.getStatus())
                && instance.getLockOwnerUid() != null
                && !instance.getLockOwnerUid().equals(operatorUid)) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400, "报告已被其他医生锁定");
        }
        return instance;
    }

    private void assertOrderActionable(Integer orderId) {
        ExamOrder order = examOrderMapper.selectById(orderId);
        if (order == null || Integer.valueOf(1).equals(order.getDeleted())) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400, "检查单不存在: " + orderId);
        }
        if (order.getStatus() == ExamOrderStatus.CANCELLED) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400, "已取消检查不能上报危急值");
        }
        if (order.getStatus() != ExamOrderStatus.IN_DIAGNOSIS
                && order.getStatus() != ExamOrderStatus.COMPLETED
                && order.getStatus() != ExamOrderStatus.PRINTED) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400, "当前检查状态不能上报危急值");
        }
    }

    private ReportInstanceView buildView(Integer repId) {
        ReportInstance instance = reportInstanceMapper.selectOne(
                new LambdaQueryWrapper<ReportInstance>()
                        .eq(ReportInstance::getReportId, repId));
        if (instance == null) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "报告实例不存在: report " + repId);
        }
        ReportCriticalValue live = criticalValueMapper.selectLiveByReportId(instance.getId());
        return ReportViews.assemble(instance, reportImageMapper, captureFileMapper,
                systemUserApi, live);
    }

    private void logOperation(Integer orderId, Integer reportId, String action, String detail) {
        orderOperationLogMapper.insert(OrderOperationLog.builder()
                .orderId(orderId)
                .reportId(reportId)
                .action(action)
                .detail(detail)
                .operateTime(new Date())
                .build());
    }

    /** The per-row serialization lock (report-partition 4.4). */
    private ReportInstance lockReportRow(Integer repId, Integer operatorUid) {
        Integer rowId = reportInstanceMapper.selectReportIdForUpdate(repId);
        if (rowId == null) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "报告实例不存在: report " + repId);
        }
        ReportInstance instance = reportInstanceMapper.selectById(rowId);
        if (instance == null || Integer.valueOf(1).equals(instance.getDeleted())) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "报告实例不存在: report " + repId);
        }
        if ("IN_DIAGNOSIS".equals(instance.getStatus())
                && instance.getLockOwnerUid() != null
                && !instance.getLockOwnerUid().equals(operatorUid)) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400, "报告已被其他医生锁定");
        }
        return instance;
    }

    /**
     * The legacy single-row delegate anchor (report-partition 4.4): the order-keyed
     * critical-value forms address THE one document row - a multi-row order must carry
     * the repId (A0400, never an implicit first-row guess).
     */
    private Integer singleDocumentRowId(Integer orderId) {
        List<Integer> ids = reportInstanceMapper.selectList(
                        new LambdaQueryWrapper<ReportInstance>()
                                .eq(ReportInstance::getOrderId, orderId)
                                .eq(ReportInstance::getDeleted, 0)
                                .orderByAsc(ReportInstance::getReportId))
                .stream().map(ReportInstance::getReportId)
                .collect(java.util.stream.Collectors.toList());
        if (ids.size() > 1) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "多报告检查单必须携带 repId（报告划分后一单多报告）: " + orderId);
        }
        if (ids.isEmpty()) {
            throw org.birdbro.lumen.core.report.service.support.ReportRefusals
                    .missingInstance(orderId);
        }
        return ids.get(0);
    }
}
