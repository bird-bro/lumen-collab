package org.birdbro.lumen.us.report.service.support;

import java.util.List;
import java.util.stream.Collectors;

import cn.hutool.core.bean.BeanUtil;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;

import org.birdbro.lumen.core.report.entity.CaptureFile;
import org.birdbro.lumen.core.report.entity.ReportImage;
import org.birdbro.lumen.core.report.entity.ReportInstance;
import org.birdbro.lumen.core.report.mapper.CaptureFileMapper;
import org.birdbro.lumen.core.report.mapper.ReportImageMapper;

import org.birdbro.lumen.us.report.dto.CaptureFileItem;
import org.birdbro.lumen.us.report.dto.ReportImageItem;
import org.birdbro.lumen.us.report.dto.ReportInstanceView;

/**
 * The instance-view assembly (us-report-workflow-sev batch 3 - extracted from the
 * batch-2 lifecycle impl's private {@code toView} so the batch-3 read/image responses
 * carry the IDENTICAL face; one source of truth for the shape the web consumes). The
 * entity &rarr; view copy rides the house idiom; the two child lists assemble
 * explicitly: the paste list numberNo ASCENDING (ruling #5 - the paper strip and the
 * side panel's one data source), the pool rows in creation order.
 *
 * <p>Stateless collaborator living in {@code service/support/} per the
 * service-package layout rule; same-package javadoc links use the FQN.</p>
 *
 * @author birdbro
 */
public final class UsReportViews {

    private UsReportViews() {
    }

    /**
     * Assembles the instance view (content / mirrored token / lock pair / sign pair /
     * paste list numberNo ascending / staging pool) - the enter/submit/abandon/draft
     * AND the batch-3 read/paste/unpin/reorder responses all ride this one shape.
     */
    public static ReportInstanceView assemble(ReportInstance instance,
            ReportImageMapper reportImageMapper, CaptureFileMapper captureFileMapper) {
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
                        .eq(CaptureFile::getOrderId, instance.getOrderId())
                        .orderByAsc(CaptureFile::getId));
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
}
