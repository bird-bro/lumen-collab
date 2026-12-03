package org.birdbro.lumen.us.report.service.impl;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import cn.hutool.core.collection.CollUtil;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.dao.DuplicateKeyException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.birdbro.common.enums.ExceptionEnum;
import org.birdbro.common.exception.BusinessException;
import org.birdbro.common.utils.SecurityUtils;

import org.birdbro.lumen.core.entity.ExamOrderStatus;
import org.birdbro.lumen.core.report.entity.CaptureFile;
import org.birdbro.lumen.core.report.entity.ReportImage;
import org.birdbro.lumen.core.report.entity.ReportInstance;
import org.birdbro.lumen.core.report.mapper.CaptureFileMapper;
import org.birdbro.lumen.core.report.mapper.ReportImageMapper;
import org.birdbro.lumen.core.report.mapper.ReportInstanceMapper;

import org.birdbro.lumen.us.report.dto.ReportInstanceView;
import org.birdbro.lumen.us.report.service.UsReportImageService;
import org.birdbro.lumen.us.report.service.support.UsReportImageNumbering;
import org.birdbro.lumen.us.report.service.support.UsReportRefusals;
import org.birdbro.lumen.us.report.service.support.UsReportViews;

/**
 * The report image glue (us-report-workflow-sev batch 3, tasks 3.2-3.4): thin over the
 * kernel mappers - the idempotence pair is the live-row partial unique index (the
 * duplicate paste returns the existing row; the index is the RACE backstop, the
 * service check is the ordinary path), the unpin/cascade removals are the kernel
 * hard-deletes followed by the hole-free renumber, the reorder is the submitted
 * sequence written back 1..N in one transaction. Every method: the owner+stage
 * predicate (the batch-2 report-write guard family - a signed report never mutates
 * its paste set), the row-lock serialization (the kernel FOR UPDATE), and the shared
 * view assembly for the response.
 *
 * @author birdbro
 */
@Service
public class UsReportImageServiceImpl implements UsReportImageService {

    private final ReportInstanceMapper reportInstanceMapper;
    private final ReportImageMapper reportImageMapper;
    private final CaptureFileMapper captureFileMapper;

    public UsReportImageServiceImpl(ReportInstanceMapper reportInstanceMapper,
            ReportImageMapper reportImageMapper, CaptureFileMapper captureFileMapper) {
        this.reportInstanceMapper = reportInstanceMapper;
        this.reportImageMapper = reportImageMapper;
        this.captureFileMapper = captureFileMapper;
    }

    @Override
    @Transactional
    public ReportInstanceView paste(Integer orderId, Integer captureFileId) {
        Integer operatorUid = SecurityUtils.getUserId();
        ReportInstance instance = requireOwnerInDiagnosis(orderId, operatorUid, "贴图");
        // serialize the numbering (a twin paste cannot read the same max numberNo)
        reportInstanceMapper.selectOrderIdForUpdate(orderId);
        CaptureFile capture = captureFileMapper.selectById(captureFileId);
        if (capture == null) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "采图不存在: " + captureFileId);
        }
        if (!orderId.equals(capture.getOrderId())) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "采图不属于该检查单: capture " + captureFileId);
        }
        List<ReportImage> existing = reportImageMapper.selectList(
                new LambdaQueryWrapper<ReportImage>()
                        .eq(ReportImage::getReportId, instance.getId())
                        .eq(ReportImage::getCaptureFileId, captureFileId));
        if (existing.isEmpty()) {
            ReportImage image = ReportImage.builder()
                    .reportId(instance.getId())
                    .captureFileId(captureFileId)
                    .url(capture.getUrl())
                    .numberNo(UsReportImageNumbering.nextNumberNo(reportImageMapper,
                            instance.getId()))
                    .build();
            try {
                reportImageMapper.insert(image);
            } catch (DuplicateKeyException race) {
                // the (capture_file_id, report_id) live-row pair index is the
                // idempotence BACKSTOP - a concurrent twin paste won the race and its
                // row IS the answer (the read below returns it - still a no-op, non-4xx)
            }
        }
        return viewOf(instance);
    }

    @Override
    @Transactional
    public ReportInstanceView unpin(Integer orderId, Integer imageId) {
        Integer operatorUid = SecurityUtils.getUserId();
        ReportInstance instance = requireOwnerInDiagnosis(orderId, operatorUid, "取消贴图");
        // serialize the renumber (补洞) against concurrent paste/reorder/cascade
        reportInstanceMapper.selectOrderIdForUpdate(orderId);
        ReportImage image = reportImageMapper.selectById(imageId);
        if (image == null || !instance.getId().equals(image.getReportId())) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "贴图不存在: " + imageId);
        }
        // ONLY the image row - the staged source file stays in the pool
        reportImageMapper.hardDeleteById(imageId);
        UsReportImageNumbering.renumberCompacted(reportImageMapper, instance.getId());
        return viewOf(instance);
    }

    @Override
    @Transactional
    public ReportInstanceView reorder(Integer orderId, List<Integer> imageIds) {
        Integer operatorUid = SecurityUtils.getUserId();
        ReportInstance instance = requireOwnerInDiagnosis(orderId, operatorUid, "图片排序");
        if (CollUtil.isEmpty(imageIds)) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400, "排序序列不能为空");
        }
        // serialize the batch write-back against concurrent paste/unpin/cascade
        reportInstanceMapper.selectOrderIdForUpdate(orderId);
        List<ReportImage> live = reportImageMapper.selectList(
                new LambdaQueryWrapper<ReportImage>()
                        .eq(ReportImage::getReportId, instance.getId())
                        .orderByAsc(ReportImage::getNumberNo));
        Set<Integer> submitted = new HashSet<>(imageIds);
        Set<Integer> liveIds = live.stream()
                .map(ReportImage::getId)
                .collect(Collectors.toSet());
        if (submitted.size() != imageIds.size() || imageIds.size() != live.size()
                || !submitted.equals(liveIds)) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "排序序列必须恰好包含本报告的全部贴图（已贴 " + live.size() + " 张）");
        }
        Map<Integer, ReportImage> byId = live.stream()
                .collect(Collectors.toMap(ReportImage::getId, Function.identity()));
        for (int i = 0; i < imageIds.size(); i++) {
            Integer target = i + 1;
            ReportImage image = byId.get(imageIds.get(i));
            if (!target.equals(image.getNumberNo())) {
                ReportImage patch = new ReportImage();
                patch.setId(image.getId());
                patch.setNumberNo(target);
                reportImageMapper.updateById(patch);
            }
        }
        return viewOf(instance);
    }

    // ------------------------------------------------------------------ internals

    /**
     * The report-write guard: the instance must exist and the caller must hold the
     * enter lock with the order IN_DIAGNOSIS - the batch-2 predicate family; the
     * refusals carry the shared conflict shapes (missing instance / foreign owner /
     * wrong stage).
     */
    private ReportInstance requireOwnerInDiagnosis(Integer orderId, Integer operatorUid,
            String action) {
        ReportInstance instance = reportInstanceMapper.selectOne(
                new LambdaQueryWrapper<ReportInstance>()
                        .eq(ReportInstance::getOrderId, orderId));
        if (instance == null) {
            throw UsReportRefusals.missingInstance(orderId);
        }
        boolean ownerInDiagnosis = operatorUid.equals(instance.getLockOwnerUid())
                && ExamOrderStatus.IN_DIAGNOSIS.name().equals(instance.getStatus());
        if (!ownerInDiagnosis) {
            throw UsReportRefusals.conflict(instance, operatorUid, action);
        }
        return instance;
    }

    /** The response face: the shared view assembly (paste list numberNo ascending). */
    private ReportInstanceView viewOf(ReportInstance instance) {
        return UsReportViews.assemble(instance, reportImageMapper, captureFileMapper);
    }
}
