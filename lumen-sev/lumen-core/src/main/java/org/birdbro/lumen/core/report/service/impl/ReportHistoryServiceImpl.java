package org.birdbro.lumen.core.report.service.impl;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.birdbro.common.core.R;
import org.birdbro.common.enums.ExceptionEnum;
import org.birdbro.common.exception.BusinessException;

import org.birdbro.lumen.core.exam.entity.ExamOrder;
import org.birdbro.lumen.core.exam.entity.ExamOrderStatus;
import org.birdbro.lumen.core.exam.entity.ExamItemRef;
import org.birdbro.lumen.core.exam.entity.PatientSnapshot;
import org.birdbro.lumen.core.report.entity.ReportImage;
import org.birdbro.lumen.core.report.entity.ReportInstance;
import org.birdbro.lumen.core.report.mapper.ReportImageMapper;
import org.birdbro.lumen.core.report.mapper.ReportInstanceMapper;
import org.birdbro.lumen.core.exam.mapper.ExamOrderMapper;

import org.birdbro.lumen.feign.system.SystemUserApi;
import org.birdbro.lumen.feign.system.UserInternalSummary;

import org.birdbro.lumen.core.report.dto.ReportHistoryDetail;
import org.birdbro.lumen.core.report.dto.ReportHistoryItem;
import org.birdbro.lumen.core.report.dto.ReportImageItem;
import org.birdbro.lumen.core.report.service.ReportHistoryService;

/**
 * The cross-order history read impl (us-report-workflow-sev batch 4, tasks 4.2-4.4;
 * design decision 6): a READ-ONLY join of the kernel {@code exam_report_document} rows to their
 * ORDER aggregates - the reports resolve by the order-id set (the unique order anchor
 * index), the scope resolves on {@code exam_order} (the V1 {@code patient_uid} index
 * for the own mode; the V64 snapshot-name expression index for the same-name mode);
 * no lock is consulted and no row is written anywhere. The patient identity and the
 * exam item come from the order's exam-time snapshots (the kernel's own jsonb - never a
 * copied patient row); the 报告医生 display name batch-resolves through the system
 * user directory seam - ONE call for the whole list's distinct signed-by uid set, a
 * directory failure degrading to null names (the registrar-column precedent).
 *
 * @author birdbro
 */
@Service
public class ReportHistoryServiceImpl implements ReportHistoryService {

    private final ReportInstanceMapper reportInstanceMapper;
    private final ReportImageMapper reportImageMapper;
    private final ExamOrderMapper examOrderMapper;
    private final SystemUserApi systemUserApi;

    public ReportHistoryServiceImpl(ReportInstanceMapper reportInstanceMapper,
            ReportImageMapper reportImageMapper, ExamOrderMapper examOrderMapper,
            SystemUserApi systemUserApi) {
        this.reportInstanceMapper = reportInstanceMapper;
        this.reportImageMapper = reportImageMapper;
        this.examOrderMapper = examOrderMapper;
        this.systemUserApi = systemUserApi;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReportHistoryItem> listHistory(Integer patUid, String name) {
        return listHistory(patUid, name, null, null);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReportHistoryItem> listHistory(Integer patUid, String name,
            LocalDate bookingStart, LocalDate bookingEnd) {
        // the query mode: a name present switches to the same-name OTHER-patients mode
        // (the caller's patUid rides as the self exclusion when supplied); otherwise a
        // patUid present lists the patient's own reports; neither scope refuses
        boolean sameNameMode = StrUtil.isNotBlank(name);
        if (!sameNameMode && patUid == null) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "历史查询缺少范围（patUid 或 name 必填其一）");
        }
        // the window rides only when BOTH days are present (a lone one-sided date
        // never filters); the day window expands to exactly [00:00:00, 23:59:59] -
        // never LocalTime.MAX - in the zone booking_time stores in
        boolean windowed = bookingStart != null && bookingEnd != null;
        Date windowStart = windowed
                ? Date.from(bookingStart.atStartOfDay(ZoneId.systemDefault()).toInstant()) : null;
        Date windowEnd = windowed
                ? Date.from(bookingEnd.atTime(23, 59, 59).atZone(ZoneId.systemDefault()).toInstant())
                : null;
        List<ExamOrder> orders = sameNameMode
                ? selectSameNameOrders(patUid, name, windowStart, windowEnd)
                : selectOwnOrders(patUid, windowStart, windowEnd);
        if (orders.isEmpty()) {
            return Collections.emptyList();
        }
        List<Integer> orderIds = orders.stream().map(ExamOrder::getId)
                .collect(Collectors.toList());
        // the COMPLETED reports of those orders, newest first (诊断时刻 = the submit
        // moment descending; the id breaks ties deterministically)
        List<ReportInstance> instances = reportInstanceMapper.selectList(
                new LambdaQueryWrapper<ReportInstance>()
                        .in(ReportInstance::getOrderId, orderIds)
                        .eq(ReportInstance::getStatus, ExamOrderStatus.COMPLETED.name())
                        .orderByDesc(ReportInstance::getSignedAt)
                        .orderByDesc(ReportInstance::getId));
        if (instances.isEmpty()) {
            return Collections.emptyList();
        }
        Map<Integer, ExamOrder> orderById = orders.stream()
                .collect(Collectors.toMap(ExamOrder::getId, Function.identity(),
                        (first, second) -> first));
        Map<Integer, String> doctorNameByUid = resolveDoctorNames(instances);
        List<ReportHistoryItem> items = new ArrayList<>(instances.size());
        for (ReportInstance instance : instances) {
            ExamOrder order = orderById.get(instance.getOrderId());
            if (order == null) {
                continue;
            }
            PatientSnapshot snapshot = order.getPatientSnapshot();
            items.add(ReportHistoryItem.builder()
                    .reportId(instance.getId())
                    .orderId(order.getId())
                    .patUid(order.getPatientUid())
                    .patientName(snapshot == null ? null : snapshot.getName())
                    .gender(snapshot == null ? null : snapshot.getGender())
                    .patId(snapshot == null ? null : snapshot.getPatId())
                    .examItemName(examItemNames(order))
                    .signedBy(instance.getSignedBy())
                    .signedByName(instance.getSignedBy() == null ? null
                            : doctorNameByUid.get(instance.getSignedBy()))
                    .signedAt(instance.getSignedAt())
                    .accessionNo(order.getAccessionNo())
                    .bookingTime(order.getBookingTime())
                    .build());
        }
        return items;
    }

    @Override
    @Transactional(readOnly = true)
    public ReportHistoryDetail readDetail(Integer reportId) {
        // the not-found shape first (A0400 naming the missing row), then the
        // COMPLETED-only rule (the history compare reads signed reports only)
        ReportInstance instance = reportInstanceMapper.selectById(reportId);
        if (instance == null) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "历史报告不存在: " + reportId);
        }
        if (!ExamOrderStatus.COMPLETED.name().equals(instance.getStatus())) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "历史报告仅已诊断（COMPLETED）可读: " + reportId);
        }
        return ReportHistoryDetail.builder()
                .reportId(instance.getId())
                .orderId(instance.getOrderId())
                .content(instance.getContent())
                .images(reportImageMapper.selectList(new LambdaQueryWrapper<ReportImage>()
                        .eq(ReportImage::getReportId, instance.getId())
                        .orderByAsc(ReportImage::getNumberNo))
                        .stream()
                        .map(image -> ReportImageItem.builder()
                                .id(image.getId())
                                .captureFileId(image.getCaptureFileId())
                                .url(image.getUrl())
                                .numberNo(image.getNumberNo())
                                .build())
                        .collect(Collectors.toList()))
                .build();
    }

    // ------------------------------------------------------------------ internals

    /**
     * The patient's own live orders (any modality - no modality filter, the V1 index)
     * under the optional booking window (mode-agnostic with the same-name filter).
     */
    private List<ExamOrder> selectOwnOrders(Integer patUid, Date windowStart,
            Date windowEnd) {
        LambdaQueryWrapper<ExamOrder> wrapper = new LambdaQueryWrapper<ExamOrder>()
                .eq(ExamOrder::getPatientUid, patUid);
        applyBookingWindow(wrapper, windowStart, windowEnd);
        return examOrderMapper.selectList(wrapper);
    }

    /**
     * The same-name OTHER patients' live orders: the snapshot-name equality filter (the
     * V64 expression index) with the caller's uid excluded when supplied (the scenario's
     * 排除本人 contract - the web drawer always supplies it), under the same optional
     * booking window.
     */
    private List<ExamOrder> selectSameNameOrders(Integer selfUid, String name,
            Date windowStart, Date windowEnd) {
        LambdaQueryWrapper<ExamOrder> wrapper = new LambdaQueryWrapper<ExamOrder>()
                .apply("patient_snapshot->>'name' = {0}", name);
        if (selfUid != null) {
            wrapper.ne(ExamOrder::getPatientUid, selfUid);
        }
        applyBookingWindow(wrapper, windowStart, windowEnd);
        return examOrderMapper.selectList(wrapper);
    }

    /** The window predicate on booking_time; a no-op when the window is absent. */
    private void applyBookingWindow(LambdaQueryWrapper<ExamOrder> wrapper,
            Date windowStart, Date windowEnd) {
        if (windowStart != null && windowEnd != null) {
            wrapper.between(ExamOrder::getBookingTime, windowStart, windowEnd);
        }
    }

    /**
     * The whole list's 报告医生 names in ONE batched directory read (the distinct
     * signed-by uid set; the registrar-column precedent). A null envelope or an empty
     * answer degrades to missing names - a display name is optional-for-correctness,
     * the row's signed_by uid stays the truth; the directory's own fallback degrades
     * to the honest empty list (no throw route exists in production, so no catch here).
     */
    private Map<Integer, String> resolveDoctorNames(List<ReportInstance> instances) {
        List<Integer> uids = instances.stream()
                .map(ReportInstance::getSignedBy)
                .filter(uid -> uid != null)
                .distinct()
                .collect(Collectors.toList());
        if (uids.isEmpty()) {
            return Collections.emptyMap();
        }
        R<List<UserInternalSummary>> answer = systemUserApi.listInternalByIds(uids);
        if (answer == null || CollUtil.isEmpty(answer.getData())) {
            return Collections.emptyMap();
        }
        return answer.getData().stream()
                .filter(summary -> summary != null && summary.getId() != null)
                .collect(Collectors.toMap(UserInternalSummary::getId,
                        UserInternalSummary::getName, (first, second) -> first));
    }

    /** The order's exam_items name snapshots, distinct, in order, joined 「、」. */
    private String examItemNames(ExamOrder order) {
        List<ExamItemRef> items = order.getExamItems();
        if (CollUtil.isEmpty(items)) {
            return null;
        }
        return items.stream()
                .filter(item -> item != null && StrUtil.isNotBlank(item.getItemName()))
                .map(ExamItemRef::getItemName)
                .distinct()
                .collect(Collectors.joining("、"));
    }
}
