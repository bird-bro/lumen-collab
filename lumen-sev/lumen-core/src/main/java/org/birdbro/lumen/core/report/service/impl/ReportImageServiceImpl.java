package org.birdbro.lumen.core.report.service.impl;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import cn.hutool.core.collection.CollUtil;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.birdbro.common.enums.ExceptionEnum;
import org.birdbro.common.exception.BusinessException;
import org.birdbro.common.utils.SecurityUtils;

import org.birdbro.lumen.core.exam.entity.ExamOrderStatus;
import org.birdbro.lumen.core.report.entity.CaptureFile;
import org.birdbro.lumen.core.report.entity.ReportImage;
import org.birdbro.lumen.core.report.entity.ReportInstance;
import org.birdbro.lumen.core.report.mapper.CaptureFileMapper;
import org.birdbro.lumen.core.report.mapper.ReportImageMapper;
import org.birdbro.lumen.core.report.mapper.ReportInstanceMapper;

import org.birdbro.lumen.core.report.dto.ReportInstanceView;
import org.birdbro.lumen.core.report.dto.ReportImagePasteRequest;
import org.birdbro.lumen.core.report.dto.ReportLesionTagSnapshot;
import org.birdbro.lumen.core.report.service.ReportImageService;
import org.birdbro.lumen.core.report.service.support.ReportImageNumbering;
import org.birdbro.lumen.core.report.service.support.ReportRefusals;
import org.birdbro.lumen.core.report.service.support.ReportViews;

/**
 * The report image glue (us-report-workflow-sev batch 3, tasks 3.2-3.4): thin over the
 * kernel mappers - the paste idempotence pair is the (capture_file_id, report_id)
 * live-row partial unique index, RACE SAFETY rides the kernel FOR UPDATE row lock
 * (twin pastes serialize; the second reads the winner's row and answers the no-op -
 * the review Important#2: a unique-violation catch would be dead AND abort the
 * transaction), the unpin/cascade removals are the kernel hard-deletes followed by
 * the hole-free renumber, the reorder is the submitted sequence written back 1..N in
 * one transaction. Every method takes the serialization row lock FIRST and reads the
 * owner+stage predicate (the batch-2 report-write guard family - a signed report
 * never mutates its paste set) AFTER it - facts read after the grab, the batch-2
 * discipline (review Important#1's check-then-act closure).
 *
 * @author birdbro
 */
@Service
public class ReportImageServiceImpl implements ReportImageService {

    private final ReportInstanceMapper reportInstanceMapper;
    private final ReportImageMapper reportImageMapper;
    private final CaptureFileMapper captureFileMapper;

    /** The order operation-log writer (user ruling 2026-12-08: the full-lifecycle log). */
    private final org.birdbro.lumen.core.exam.mapper.OrderOperationLogMapper orderOperationLogMapper;
    /** The doctor display-name resolver for image-response instance views. */
    private final org.birdbro.lumen.feign.system.SystemUserApi systemUserApi;
    /** The live critical-value projection source. */
    private final org.birdbro.lumen.core.report.mapper.ReportCriticalValueMapper criticalValueMapper;

    public ReportImageServiceImpl(ReportInstanceMapper reportInstanceMapper,
            ReportImageMapper reportImageMapper, CaptureFileMapper captureFileMapper,
            org.birdbro.lumen.core.exam.mapper.OrderOperationLogMapper orderOperationLogMapper,
            org.birdbro.lumen.feign.system.SystemUserApi systemUserApi,
            org.birdbro.lumen.core.report.mapper.ReportCriticalValueMapper criticalValueMapper) {
        this.reportInstanceMapper = reportInstanceMapper;
        this.reportImageMapper = reportImageMapper;
        this.captureFileMapper = captureFileMapper;
        this.orderOperationLogMapper = orderOperationLogMapper;
        this.systemUserApi = systemUserApi;
        this.criticalValueMapper = criticalValueMapper;
    }

    @Override
    @Transactional
    public ReportInstanceView paste(Integer orderId, Integer captureFileId) {
        return paste(orderId, singleRowId(orderId), captureFileId, null);
    }

    @Override
    @Transactional
    public ReportInstanceView paste(Integer orderId, ReportImagePasteRequest request) {
        return paste(orderId, request == null ? null : request.getCaptureFileId(),
                request == null ? null : request.getLesionTag());
    }

    @Override
    @Transactional
    public ReportInstanceView paste(Integer orderId, Integer captureFileId,
            ReportLesionTagSnapshot tag) {
        return paste(orderId, singleRowId(orderId), captureFileId, tag);
    }

    @Override
    @Transactional
    public ReportInstanceView paste(Integer orderId, Integer repId, Integer captureFileId,
            ReportLesionTagSnapshot tag) {
        Integer operatorUid = SecurityUtils.getUserId();
        Integer rowRepId = repId;
        // the serialization row lock FIRST (the batch-2 discipline: facts read after
        // the grab) - the owner+stage guard re-reads AFTER it, so a paste in flight
        // across a concurrent same-owner submit sees the completed report and refuses
        // (never a 200 mutation of a signed report's paste set); the lock also
        // serializes twin pastes, so the second reads the winner's row and no-ops
        reportInstanceMapper.selectReportIdForUpdate(rowRepId);
        ReportInstance instance = requireOwnerInDiagnosisRow(rowRepId, operatorUid, "贴图");
        CaptureFile capture = captureFileMapper.selectById(captureFileId);
        if (capture == null) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "采图不存在: " + captureFileId);
        }
        if (!orderId.equals(capture.getOrderId())) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "采图不属于该检查单: capture " + captureFileId);
        }
        if (capture.getMime() == null || !capture.getMime().startsWith("image/")) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400, "视频不参与报告贴图");
        }
        List<ReportImage> existing = reportImageMapper.selectList(
                new LambdaQueryWrapper<ReportImage>()
                        .eq(ReportImage::getReportId, instance.getId())
                        .eq(ReportImage::getCaptureFileId, captureFileId));
        String pasteDetail = null;
        if (existing.isEmpty()) {
            Integer numberNo = ReportImageNumbering.nextNumberNo(reportImageMapper,
                    instance.getId());
            ReportImage image = ReportImage.builder()
                    .reportId(instance.getId())
                    .captureFileId(captureFileId)
                    .url(capture.getUrl())
                    .numberNo(numberNo)
                    .lesionTagName(tag == null ? null : tag.getTagName())
                    .lesionTagColor(tag == null ? null : tag.getTagColor())
                    .lesionCoordX(tag == null ? null : tag.getCoordX())
                    .lesionCoordY(tag == null ? null : tag.getCoordY())
                    .build();
            reportImageMapper.insert(image);
            pasteDetail = "贴入第 " + numberNo + " 张报告图";
        }
        logOperation(orderId, instance.getId(), "PASTE", pasteDetail);
        return viewOf(instance);
    }

    @Override
    @Transactional
    public ReportInstanceView unpin(Integer orderId, Integer imageId) {
        return unpin(orderId, singleRowId(orderId), imageId);
    }

    @Override
    @Transactional
    public ReportInstanceView unpin(Integer orderId, Integer repId, Integer imageId) {
        Integer operatorUid = SecurityUtils.getUserId();
        // the serialization row lock FIRST (facts read after the grab - 同 paste)
        reportInstanceMapper.selectReportIdForUpdate(repId);
        ReportInstance instance = requireOwnerInDiagnosisRow(repId, operatorUid, "取消贴图");
        ReportImage image = reportImageMapper.selectById(imageId);
        if (image == null || !instance.getId().equals(image.getReportId())) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "贴图不存在: " + imageId);
        }
        // ONLY the image row - the staged source file stays in the pool
        reportImageMapper.hardDeleteById(imageId);
        ReportImageNumbering.renumberCompacted(reportImageMapper, instance.getId());
        logOperation(orderId, instance.getId(), "UNPIN",
                "移除原第 " + image.getNumberNo() + " 张报告图");
        return viewOf(instance);
    }

    @Override
    @Transactional
    public ReportInstanceView updateTag(Integer orderId, Integer imageId,
            ReportLesionTagSnapshot tag) {
        return updateTag(orderId, singleRowId(orderId), imageId, tag);
    }

    @Override
    @Transactional
    public ReportInstanceView updateTag(Integer orderId, Integer repId, Integer imageId,
            ReportLesionTagSnapshot tag) {
        Integer operatorUid = SecurityUtils.getUserId();
        reportInstanceMapper.selectReportIdForUpdate(repId);
        ReportInstance instance = requireOwnerInDiagnosisRow(repId, operatorUid, "改选标签");
        ReportImage image = reportImageMapper.selectById(imageId);
        if (image == null || !instance.getId().equals(image.getReportId())) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "贴图不存在: " + imageId);
        }
        reportImageMapper.update(null, new LambdaUpdateWrapper<ReportImage>()
                .eq(ReportImage::getId, imageId)
                .set(ReportImage::getLesionTagName, tag == null ? null : tag.getTagName())
                .set(ReportImage::getLesionTagColor, tag == null ? null : tag.getTagColor())
                .set(ReportImage::getLesionCoordX, tag == null ? null : tag.getCoordX())
                .set(ReportImage::getLesionCoordY, tag == null ? null : tag.getCoordY()));
        return viewOf(instance);
    }

    @Override
    @Transactional
    public ReportInstanceView reorder(Integer orderId, List<Integer> imageIds) {
        return reorder(orderId, singleRowId(orderId), imageIds);
    }

    @Override
    @Transactional
    public ReportInstanceView reorder(Integer orderId, Integer repId, List<Integer> imageIds) {
        Integer operatorUid = SecurityUtils.getUserId();
        // the serialization row lock FIRST (facts read after the grab - 同 paste)
        reportInstanceMapper.selectReportIdForUpdate(repId);
        ReportInstance instance = requireOwnerInDiagnosisRow(repId, operatorUid, "图片排序");
        if (CollUtil.isEmpty(imageIds)) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400, "排序序列不能为空");
        }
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
        logOperation(orderId, instance.getId(), "REORDER",
                "调整 " + live.size() + " 张贴图顺序");
        return viewOf(instance);
    }

    // ------------------------------------------------------------------ internals

    /** The operation-log writer (the full-lifecycle ruling, 2026-12-08): append-only,
     * the insert joins the caller transaction - a refusal never leaves a row. */
    private void logOperation(Integer orderId, Integer reportId, String action, String detail) {
        orderOperationLogMapper.insert(org.birdbro.lumen.core.exam.entity.OrderOperationLog.builder()
                .orderId(orderId)
                .reportId(reportId)
                .action(action)
                .detail(detail)
                .operateTime(new java.util.Date())
                .build());
    }


    /**
     * The report-write guard: the instance must exist and the caller must hold the
     * enter lock with the order IN_DIAGNOSIS - the batch-2 predicate family; the
     * refusals carry the shared conflict shapes (missing instance / foreign owner /
     * wrong stage).
     */
    private ReportInstance requireOwnerInDiagnosisRow(Integer repId, Integer operatorUid,
            String action) {
        ReportInstance instance = reportInstanceMapper.selectOne(
                new LambdaQueryWrapper<ReportInstance>()
                        .eq(ReportInstance::getReportId, repId));
        if (instance == null) {
            throw ReportRefusals.missingInstance(repId);
        }
        boolean ownerInDiagnosis = operatorUid.equals(instance.getLockOwnerUid())
                && ExamOrderStatus.IN_DIAGNOSIS.name().equals(instance.getStatus());
        if (!ownerInDiagnosis) {
            throw ReportRefusals.conflict(instance, operatorUid, action);
        }
        return instance;
    }

    /** The response face: the shared view assembly (paste list numberNo ascending). */
    private ReportInstanceView viewOf(ReportInstance instance) {
        return ReportViews.assemble(instance, reportImageMapper, captureFileMapper,
                systemUserApi, criticalValueMapper);
    }

    /**
     * The legacy single-row delegate anchor (report-partition 4.4): the order-keyed
     * image forms address THE one report row - a multi-row order must carry the repId
     * (A0400, never an implicit first-row guess).
     */
    private Integer singleRowId(Integer orderId) {
        List<Integer> ids = reportInstanceMapper.selectList(
                        new LambdaQueryWrapper<ReportInstance>()
                                .eq(ReportInstance::getOrderId, orderId)
                                .eq(ReportInstance::getDeleted, 0)
                                .orderByAsc(ReportInstance::getReportId))
                .stream().map(ReportInstance::getReportId)
                .collect(Collectors.toList());
        if (ids.size() > 1) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "多报告检查单必须携带 repId（报告划分后一单多报告）: " + orderId);
        }
        if (ids.isEmpty()) {
            throw ReportRefusals.missingInstance(orderId);
        }
        return ids.get(0);
    }
}
