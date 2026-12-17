package org.birdbro.lumen.us.report.service.impl;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.birdbro.common.core.R;
import org.birdbro.common.enums.ExceptionEnum;
import org.birdbro.common.exception.BusinessException;

import org.birdbro.lumen.core.exam.entity.ExamOrderStatus;
import org.birdbro.lumen.core.report.entity.ReportImage;
import org.birdbro.lumen.core.report.entity.ReportInstance;
import org.birdbro.lumen.core.report.mapper.ReportImageMapper;
import org.birdbro.lumen.core.report.mapper.ReportInstanceMapper;
import org.birdbro.lumen.feign.system.SystemUserApi;
import org.birdbro.lumen.feign.system.UserInternalSummary;
import org.birdbro.lumen.us.report.dto.ReportCompareCandidate;
import org.birdbro.lumen.us.report.dto.ReportCompareCandidateQuery;
import org.birdbro.lumen.us.report.dto.ReportHistoryDetail;
import org.birdbro.lumen.us.report.dto.ReportImageItem;
import org.birdbro.lumen.us.report.mapper.UsReportCompareMapper;
import org.birdbro.lumen.us.report.service.UsReportCompareService;

/**
 * The multi-report compare read impl (us-multi-report-compare-sev): a paged signed-report
 * join plus a lock-free detail read. Signed means COMPLETED or PRINTED; reads never touch
 * locks, status, or state. The history service keeps its own narrower contract.
 *
 * @author birdbro
 */
@Service
public class UsReportCompareServiceImpl implements UsReportCompareService {

    private static final List<String> SIGNED_STATUSES = List.of(
            ExamOrderStatus.COMPLETED.name(), ExamOrderStatus.PRINTED.name());

    private final UsReportCompareMapper compareMapper;
    private final ReportInstanceMapper reportInstanceMapper;
    private final ReportImageMapper reportImageMapper;
    private final SystemUserApi systemUserApi;

    public UsReportCompareServiceImpl(UsReportCompareMapper compareMapper,
            ReportInstanceMapper reportInstanceMapper,
            ReportImageMapper reportImageMapper, SystemUserApi systemUserApi) {
        this.compareMapper = compareMapper;
        this.reportInstanceMapper = reportInstanceMapper;
        this.reportImageMapper = reportImageMapper;
        this.systemUserApi = systemUserApi;
    }

    @Override
    @Transactional(readOnly = true)
    public IPage<ReportCompareCandidate> search(ReportCompareCandidateQuery query) {
        ReportCompareCandidateQuery filters = query == null
                ? new ReportCompareCandidateQuery() : query;
        Date windowStart = bookingWindowStart(filters.getBookingStart(), filters.getBookingEnd());
        Date windowEnd = bookingWindowEnd(filters.getBookingStart(), filters.getBookingEnd());
        IPage<ReportCompareCandidate> page = compareMapper.selectCompareCandidates(
                new Page<>(filters.getPageNum(), filters.getPageSize()),
                StrUtil.blankToDefault(filters.getKeyword(), null),
                StrUtil.blankToDefault(filters.getExamItemName(), null),
                windowStart, windowEnd);
        resolveDoctorNames(page.getRecords());
        return page;
    }

    @Override
    @Transactional(readOnly = true)
    public ReportHistoryDetail readDetail(Integer reportId) {
        ReportInstance instance = reportInstanceMapper.selectById(reportId);
        if (instance == null) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "多人对比报告不存在: " + reportId);
        }
        if (!SIGNED_STATUSES.contains(instance.getStatus())) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "多人对比报告仅已签发（COMPLETED/PRINTED）可读: " + reportId);
        }
        return ReportHistoryDetail.builder()
                .reportId(instance.getId())
                .orderId(instance.getOrderId())
                .content(instance.getContent())
                .images(reportImageMapper.selectList(
                                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<ReportImage>()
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

    private Date bookingWindowStart(LocalDate start, LocalDate end) {
        return start != null && end != null
                ? Date.from(start.atStartOfDay(ZoneId.systemDefault()).toInstant()) : null;
    }

    private Date bookingWindowEnd(LocalDate start, LocalDate end) {
        return start != null && end != null
                ? Date.from(end.atTime(23, 59, 59).atZone(ZoneId.systemDefault()).toInstant())
                : null;
    }

    private void resolveDoctorNames(List<ReportCompareCandidate> candidates) {
        if (CollUtil.isEmpty(candidates)) {
            return;
        }
        List<Integer> uids = candidates.stream()
                .map(ReportCompareCandidate::getSignedBy)
                .filter(uid -> uid != null)
                .distinct()
                .collect(Collectors.toList());
        if (uids.isEmpty()) {
            return;
        }
        R<List<UserInternalSummary>> answer = systemUserApi.listInternalByIds(uids);
        if (answer == null || CollUtil.isEmpty(answer.getData())) {
            return;
        }
        Map<Integer, String> names = answer.getData().stream()
                .filter(summary -> summary != null && summary.getId() != null)
                .collect(Collectors.toMap(UserInternalSummary::getId,
                        UserInternalSummary::getName, (first, second) -> first));
        candidates.forEach(candidate -> candidate.setSignedByName(
                candidate.getSignedBy() == null ? null : names.get(candidate.getSignedBy())));
    }
}
