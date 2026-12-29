package org.birdbro.lumen.core.report.service.impl;

import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import cn.hutool.core.io.FileUtil;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import org.birdbro.common.enums.ExceptionEnum;
import org.birdbro.common.exception.BusinessException;
import org.birdbro.common.utils.FileUtils;

import org.birdbro.lumen.core.exam.entity.ExamOrder;
import org.birdbro.lumen.core.exam.mapper.ExamOrderMapper;
import org.birdbro.lumen.core.report.entity.CaptureFile;
import org.birdbro.lumen.core.report.entity.ReportImage;
import org.birdbro.lumen.core.report.mapper.CaptureFileMapper;
import org.birdbro.lumen.core.report.mapper.ReportImageMapper;
import org.birdbro.lumen.core.report.mapper.ReportInstanceMapper;

import org.birdbro.lumen.core.report.dto.CaptureFileItem;
import org.birdbro.lumen.core.report.service.CaptureService;
import org.birdbro.lumen.core.report.service.support.ReportImageNumbering;

/**
 * The capture staging pool glue (us-report-workflow-sev batch 3, task 3.1): thin over
 * the kernel mappers and the shared storage utility - the upload persists the pool row
 * on the org-logo-upload convention (CommonController's D4 validation shape: non-empty
 * file, extension whitelist, every rejection A0400; the BUSINESS size cap is NOT
 * carried over - the endpoint's contract pins no cap, the transport ceiling
 * {@code spring.servlet.multipart.max-file-size} guards the service), the list rides
 * the entity-CRUD route, the delete cascades pasted images with the hole-free
 * renumber in ONE transaction. NOTHING here reads or checks {@code exam_report_document.lock_*} -
 * the 免锁旁路 iron rule (the row-lock serialization in the delete is a transactional
 * DB lock, never a report-lock check).
 *
 * @author birdbro
 */
@Service
public class CaptureServiceImpl implements CaptureService {

    /** URL-path prefix persisted as the stored value (read back under /profile/**). */
    @Value("${upload.capture}")
    private String capturePrefix;

    /** Disk root of the upload tree - completed into WebMvcConfig's /profile/** locations. */
    @Value("${upload.home}")
    private String uploadHome;

    /** Accepted extensions, decided case-insensitively on the original filename. */
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("png", "jpg", "jpeg", "webm");

    private final CaptureFileMapper captureFileMapper;

    /**
     * The order operation-log writer (user ruling 2026-12-08: the full-lifecycle
     * log). Additive DI (the house never-modify rule) - the documented
     * LogController precedent.
     */
    @org.springframework.beans.factory.annotation.Autowired
    private org.birdbro.lumen.core.exam.mapper.OrderOperationLogMapper orderOperationLogMapper;
    private final ReportImageMapper reportImageMapper;
    private final ReportInstanceMapper reportInstanceMapper;
    private final ExamOrderMapper examOrderMapper;

    public CaptureServiceImpl(CaptureFileMapper captureFileMapper,
            ReportImageMapper reportImageMapper, ReportInstanceMapper reportInstanceMapper,
            ExamOrderMapper examOrderMapper) {
        this.captureFileMapper = captureFileMapper;
        this.reportImageMapper = reportImageMapper;
        this.reportInstanceMapper = reportInstanceMapper;
        this.examOrderMapper = examOrderMapper;
    }

    @Override
    public CaptureFileItem upload(Integer orderId, MultipartFile file) {
        return upload(orderId, null, file);
    }

    @Override
    public CaptureFileItem upload(Integer orderId, String uploadId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400, "文件不能为空");
        }
        ExamOrder order = examOrderMapper.selectById(orderId);
        if (order == null || Integer.valueOf(1).equals(order.getDeleted())) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "检查单不存在: " + orderId);
        }
        String retryId = uploadId == null || uploadId.isBlank() ? null : uploadId.trim();
        if (retryId != null && retryId.length() > 64) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400, "上传标识过长");
        }
        if (retryId != null) {
            CaptureFile existing = captureFileMapper.selectOne(new LambdaQueryWrapper<CaptureFile>()
                    .eq(CaptureFile::getOrderId, orderId)
                    .eq(CaptureFile::getUploadId, retryId)
                    .last("LIMIT 1"));
            if (existing != null) {
                return toItem(existing);
            }
        }
        String extension = FileUtil.extName(file.getOriginalFilename());
        if (extension == null || !ALLOWED_EXTENSIONS.contains(extension.toLowerCase(Locale.ROOT))) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "仅支持 png/jpg 图片或 webm 视频");
        }

        String path;
        try {
            path = FileUtils.uploadFile(file, capturePrefix + File.separator
                    + new SimpleDateFormat("yyyy/MM/dd").format(new Date()), uploadHome);
        } catch (IOException e) {
            throw new BusinessException(ExceptionEnum.ERROR_B0001,
                    "上传文件失败: " + e.getMessage(), e);
        }
        if (path == null) {
            // FileUtils guards a blank-extension filename; the whitelist above already
            // rejected it, so this is a defensive line, not a reachable rule.
            throw new BusinessException(ExceptionEnum.ERROR_A0400, "文件不能为空");
        }
        CaptureFile capture = CaptureFile.builder()
                .orderId(orderId)
                .url(path)
                .mime(mimeOf(extension))
                .fileName(file.getOriginalFilename())
                .uploadId(retryId)
                .build();
        try {
            captureFileMapper.insert(capture);
        } catch (DuplicateKeyException e) {
            // Two concurrent retries share one client Blob key; the partial unique index
            // makes the first inserted row authoritative.
            CaptureFile existing = captureFileMapper.selectOne(new LambdaQueryWrapper<CaptureFile>()
                    .eq(CaptureFile::getOrderId, orderId)
                    .eq(CaptureFile::getUploadId, retryId)
                    .last("LIMIT 1"));
            if (existing == null) {
                throw e;
            }
            return toItem(existing);
        }
        logOperation(orderId, null, "CAPTURE", file.getOriginalFilename());
        return toItem(capture);
    }

    @Override
    public List<CaptureFileItem> listByOrder(Integer orderId) {
        return captureFileMapper.selectList(new LambdaQueryWrapper<CaptureFile>()
                        .eq(CaptureFile::getOrderId, orderId)
                        .orderByAsc(CaptureFile::getId))
                .stream().map(this::toItem).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void delete(Integer captureFileId) {
        CaptureFile capture = captureFileMapper.selectById(captureFileId);
        if (capture == null) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "采图不存在: " + captureFileId);
        }
        // serialize the numbering mutations against paste/unpin/reorder - a DB row lock
        // inside THIS transaction, never a report-lock CHECK (免锁旁路); NULL when the
        // order carries no report row (nothing pasted, nothing to serialize either)
        reportInstanceMapper.selectOrderIdForUpdate(capture.getOrderId());
        List<ReportImage> pasted = reportImageMapper.selectList(
                new LambdaQueryWrapper<ReportImage>()
                        .eq(ReportImage::getCaptureFileId, captureFileId));
        List<Integer> affectedReports = pasted.stream()
                .map(ReportImage::getReportId)
                .distinct()
                .collect(Collectors.toList());
        reportImageMapper.hardDeleteByCaptureFileId(captureFileId);
        captureFileMapper.hardDeleteById(captureFileId);
        for (Integer reportId : affectedReports) {
            ReportImageNumbering.renumberCompacted(reportImageMapper, reportId);
        }
        logOperation(capture.getOrderId(), null, "DELETE_CAPTURE", null);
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


    /** The extension &rarr; mime mapping (the endpoint's accepted set). */
    private static String mimeOf(String extension) {
        if ("webm".equalsIgnoreCase(extension)) {
            return "video/webm";
        }
        return "png".equalsIgnoreCase(extension) ? "image/png" : "image/jpeg";
    }

    private CaptureFileItem toItem(CaptureFile capture) {
        return CaptureFileItem.builder()
                .id(capture.getId())
                .url(capture.getUrl())
                .mime(capture.getMime())
                .fileName(capture.getFileName())
                .uploadId(capture.getUploadId())
                .build();
    }
}
