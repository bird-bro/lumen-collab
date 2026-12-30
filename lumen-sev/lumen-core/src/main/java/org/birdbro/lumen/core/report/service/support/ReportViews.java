package org.birdbro.lumen.core.report.service.support;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import cn.hutool.core.bean.BeanUtil;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;

import org.birdbro.common.core.R;
import org.birdbro.lumen.core.report.entity.CaptureFile;
import org.birdbro.lumen.core.report.entity.ReportImage;
import org.birdbro.lumen.core.report.entity.ReportCriticalValue;
import org.birdbro.lumen.core.report.entity.ReportInstance;
import org.birdbro.lumen.core.report.mapper.CaptureFileMapper;
import org.birdbro.lumen.core.report.mapper.ReportCriticalValueMapper;
import org.birdbro.lumen.core.report.mapper.ReportImageMapper;
import org.birdbro.lumen.feign.system.SystemUserApi;
import org.birdbro.lumen.feign.system.UserInternalSummary;
import org.birdbro.lumen.core.report.dto.CaptureFileItem;
import org.birdbro.lumen.core.report.dto.ReportImageItem;
import org.birdbro.lumen.core.report.dto.ReportLesionTagSnapshot;
import org.birdbro.lumen.core.report.dto.ReportCriticalValueView;
import org.birdbro.lumen.core.report.dto.ReportInstanceView;

/**
 * The instance-view assembly (us-report-workflow-sev batch 3 - extracted from the
 * batch-2 lifecycle impl's private {@code toView} so the batch-3 read/image responses
 * carry the IDENTICAL face; one source of truth for the shape the web consumes). The
 * entity &rarr; view copy rides the house idiom; the two child lists assemble
 * explicitly: the paste list numberNo ASCENDING (ruling #5 - the paper strip and the
 * side panel's one data source), the pool rows in creation order.
 *
 * <p>Record-doctor/report-doctor names resolve through the system directory in the
 * resolver-aware overload (us-report-record-doctor-sev task 2.2); the original
 * three-argument assembly stays for byte-compatible callers.</p>
 *
 * @author birdbro
 */
public final class ReportViews {

    private ReportViews() {
    }

    /**
     * Assembles the instance view (content / mirrored token / lock pair / sign pair /
     * paste list numberNo ascending / staging pool) without directory-name resolution.
     * Kept for the pre-record-doctor call shape; production assembly now uses the
     * resolver-aware overload.
     */
    public static ReportInstanceView assemble(ReportInstance instance,
            ReportImageMapper reportImageMapper, CaptureFileMapper captureFileMapper) {
        return assemble(instance, reportImageMapper, captureFileMapper, null);
    }

    /**
     * Assembles the instance view AND resolves the record/report doctor display names
     * in ONE batched directory read (us-report-record-doctor-sev task 2.2). An absent
     * resolver, outage, or missing/deleted uid leaves the name null - the honest degraded
     * face, never a fabricated identity.
     */
    public static ReportInstanceView assemble(ReportInstance instance,
            ReportImageMapper reportImageMapper, CaptureFileMapper captureFileMapper,
            SystemUserApi users) {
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
                        .lesionTag(image.getLesionTagName() == null ? null
                                : ReportLesionTagSnapshot.builder()
                                        .tagName(image.getLesionTagName())
                                        .tagColor(image.getLesionTagColor())
                                        .coordX(image.getLesionCoordX())
                                        .coordY(image.getLesionCoordY())
                                        .build())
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
        Map<Integer, UserInternalSummary> usersById = resolveUsers(instance, users);
        view.setRecordByName(name(usersById, instance.getRecordBy()));
        view.setSignedByName(name(usersById, instance.getSignedBy()));
        return view;
    }

    /**
     * Assembles the same resolver-aware instance face and overlays the live
     * critical-value event (us-report-critical-value-sev). The original resolver-aware
     * overload remains unchanged; this additive face lets the critical-value responses
     * and reads share the instance assembly without every caller pre-reading the event.
     */
    public static ReportInstanceView assemble(ReportInstance instance,
            ReportImageMapper reportImageMapper, CaptureFileMapper captureFileMapper,
            SystemUserApi users, ReportCriticalValue criticalValue) {
        ReportInstanceView view = assemble(instance, reportImageMapper, captureFileMapper, users);
        if (criticalValue != null) {
            view.setCriticalValue(ReportCriticalValueView.builder()
                    .id(criticalValue.getId())
                    .criticalText(criticalValue.getCriticalText())
                    .status(criticalValue.getStatus())
                    .reportedBy(criticalValue.getReportedBy())
                    .reportedAt(criticalValue.getReportedAt())
                    .confirmedBy(criticalValue.getConfirmedBy())
                    .confirmedAt(criticalValue.getConfirmedAt())
                    .cancelledBy(criticalValue.getCancelledBy())
                    .cancelledAt(criticalValue.getCancelledAt())
                    .build());
        }
        return view;
    }

    /**
     * Assembles the resolver-aware instance face and resolves the live critical event
     * centrally (us-report-critical-value-sev). The original overload stays unchanged;
     * every ordinary lifecycle/read path uses this additive mapper-aware overload so a
     * refresh or order switch does not lose the persisted event.
     */
    public static ReportInstanceView assemble(ReportInstance instance,
            ReportImageMapper reportImageMapper, CaptureFileMapper captureFileMapper,
            SystemUserApi users, ReportCriticalValueMapper criticalValues) {
        ReportCriticalValue criticalValue = (criticalValues == null || instance.getId() == null)
                ? null : criticalValues.selectLiveByReportId(instance.getId());
        return assemble(instance, reportImageMapper, captureFileMapper, users, criticalValue);
    }

    /** One batched directory read for the instance's doctor uids; outage -> empty map. */
    private static Map<Integer, UserInternalSummary> resolveUsers(ReportInstance instance,
            SystemUserApi users) {
        Set<Integer> uids = java.util.stream.Stream
                .of(instance.getRecordBy(), instance.getSignedBy())
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (users == null || uids.isEmpty()) {
            return Collections.emptyMap();
        }
        try {
            R<List<UserInternalSummary>> answer = users.listInternalByIds(
                    java.util.stream.Stream.of(instance.getRecordBy(), instance.getSignedBy())
                            .filter(Objects::nonNull)
                            .distinct()
                            .collect(Collectors.toList()));
            if (answer == null || answer.getData() == null) {
                return Collections.emptyMap();
            }
            return answer.getData().stream()
                    .filter(user -> user != null && user.getId() != null)
                    .collect(Collectors.toMap(UserInternalSummary::getId,
                            Function.identity(), (left, right) -> left));
        }
        catch (RuntimeException outage) {
            return Collections.emptyMap();
        }
    }

    private static String name(Map<Integer, UserInternalSummary> usersById, Integer uid) {
        UserInternalSummary user = uid == null ? null : usersById.get(uid);
        return user == null ? null : user.getName();
    }
}
