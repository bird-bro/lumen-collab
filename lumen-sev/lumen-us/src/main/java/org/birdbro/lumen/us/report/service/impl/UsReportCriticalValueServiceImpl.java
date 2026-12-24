package org.birdbro.lumen.us.report.service.impl;

import java.util.Date;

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

import org.birdbro.lumen.us.report.dto.ReportCriticalValueRequest;
import org.birdbro.lumen.us.report.dto.ReportInstanceView;
import org.birdbro.lumen.us.report.service.UsReportCriticalValueService;
import org.birdbro.lumen.us.report.service.support.UsReportViews;

/**
 * The critical-value closed loop (us-report-critical-value-sev): one live event per
 * report, REPORTED -> CONFIRMED, with the doctor-entered text snapshotted at report time.
 * The report-row lock serializes replacement/confirmation; conditional SQL is the
 * second line of defense.
 *
 * @author birdbro
 */
@Service
public class UsReportCriticalValueServiceImpl implements UsReportCriticalValueService {

    private final ReportCriticalValueMapper criticalValueMapper;
    private final ReportInstanceMapper reportInstanceMapper;
    private final ReportImageMapper reportImageMapper;
    private final CaptureFileMapper captureFileMapper;
    private final ExamOrderMapper examOrderMapper;
    private final OrderOperationLogMapper orderOperationLogMapper;

    @org.springframework.beans.factory.annotation.Autowired
    private SystemUserApi systemUserApi;

    public UsReportCriticalValueServiceImpl(ReportCriticalValueMapper criticalValueMapper,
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
        Integer operatorUid = SecurityUtils.getUserId();
        ReportInstance instance = lockReport(orderId, operatorUid);
        assertOrderActionable(orderId);
        String criticalText = request == null
                ? null : StrUtil.trimToNull(request.getCriticalText());
        if (criticalText == null) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400, "请填写危急值");
        }
        ReportCriticalValue live = criticalValueMapper.selectLiveByOrderId(orderId);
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
        return buildView(orderId);
    }

    @Override
    @Transactional
    public ReportInstanceView confirm(Integer orderId) {
        Integer operatorUid = SecurityUtils.getUserId();
        ReportInstance instance = lockReport(orderId, operatorUid);
        assertOrderActionable(orderId);
        int confirmed = criticalValueMapper.confirmLiveReported(instance.getId(), operatorUid);
        if (confirmed == 0) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400, "没有待确认的危急值");
        }
        ReportCriticalValue live = criticalValueMapper.selectLiveByOrderId(orderId);
        logOperation(orderId, instance.getId(), "CRITICAL_CONFIRM",
                "确认危急值: " + (live == null ? "" : live.getCriticalText()));
        return buildView(orderId);
    }

    @Override
    @Transactional
    public ReportInstanceView cancel(Integer orderId) {
        Integer operatorUid = SecurityUtils.getUserId();
        ReportInstance instance = lockReport(orderId, operatorUid);
        assertOrderActionable(orderId);
        ReportCriticalValue live = criticalValueMapper.selectLiveByOrderId(orderId);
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
        return buildView(orderId);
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

    private ReportInstanceView buildView(Integer orderId) {
        ReportInstance instance = reportInstanceMapper.selectOne(
                new LambdaQueryWrapper<ReportInstance>()
                        .eq(ReportInstance::getOrderId, orderId));
        if (instance == null) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "报告实例不存在: order " + orderId);
        }
        ReportCriticalValue live = criticalValueMapper.selectLiveByOrderId(orderId);
        return UsReportViews.assemble(instance, reportImageMapper, captureFileMapper,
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
}
