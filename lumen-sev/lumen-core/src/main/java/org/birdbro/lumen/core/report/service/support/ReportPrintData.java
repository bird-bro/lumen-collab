package org.birdbro.lumen.core.report.service.support;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;

import org.birdbro.lumen.core.exam.entity.ExamItemRef;
import org.birdbro.lumen.core.exam.entity.ExamOrder;
import org.birdbro.lumen.core.exam.entity.PatientSnapshot;
import org.birdbro.lumen.core.report.dto.ReportOverRangeFlag;
import org.birdbro.lumen.core.report.entity.ReportContent;
import org.birdbro.lumen.core.report.entity.ReportImage;
import org.birdbro.lumen.core.report.entity.ReportCriticalValue;
import org.birdbro.lumen.core.report.entity.ReportInstance;
import org.birdbro.lumen.core.report.entity.ReportMeasure;
import org.birdbro.lumen.core.report.entity.ReportMeasureNormal;
import org.birdbro.lumen.core.report.entity.ReportSection;
import org.birdbro.lumen.core.report.mapper.CaptureFileMapper;
import org.birdbro.lumen.core.report.mapper.ReportImageMapper;
import org.birdbro.lumen.core.report.service.ReportContentValidator;
import org.birdbro.lumen.feign.system.RoomDetailDto;
import org.birdbro.lumen.feign.system.SystemRoomApi;
import org.birdbro.lumen.feign.system.SystemUserApi;
import org.birdbro.lumen.feign.system.UserInternalSummary;
import org.birdbro.lumen.core.report.dto.ReportPrintReport;

/**
 * The print-data assembly (report-print-template batch 3): ONE static source for the
 * renderer's {@code report} payload shared by the print view and the PDF archive -
 * the pipeline-spec rule that every outlet consumes the same data face. Patient-strip
 * fields ride the order aggregate (the exam-time snapshot, the accession, the room
 * directory read, the device snapshot, the item names); measures render the range
 * normals as TEXT and carry the validator's positional over-range verdicts; images
 * ride numberNo ascending (ruling #5). Absent sources ride null - the renderer's own
 * no-data rule (空值渲染空白), never a placeholder.
 *
 * <p>Stateless collaborator living in {@code service/support/} per the
 * service-package layout rule; same-package javadoc links use the FQN.</p>
 *
 * @author birdbro
 */
public final class ReportPrintData {

    private ReportPrintData() {
    }

    /**
     * Assembles the renderer's {@code report} payload for one signed report.
     *
     * @param order     the order aggregate (strip source)
     * @param instance  the report instance (content + sign pair)
     * @param validator the kernel over-range validator (flags only, rule #10)
     * @param users     the system user directory (报告医师 name; degraded null)
     * @param rooms     the room directory (检查室 name; degraded null)
     * @param imageMapper the paste-list mapper (numberNo ascending)
     * @param printTime the footer's 打印时间 (the calling action's moment)
     * @return the renderer-shaped payload
     */
    public static ReportPrintReport assemble(ExamOrder order, ReportInstance instance,
            ReportContentValidator validator, SystemUserApi users, SystemRoomApi rooms,
            ReportImageMapper imageMapper, CaptureFileMapper captureFileMapper,
            String applyDept, Date printTime) {
        ReportContent content = instance.getContent();
        ReportPrintReport report = ReportPrintReport.builder()
                .patientStrip(patientStrip(order, instance, rooms, applyDept))
                .content(ReportPrintReport.Content.builder()
                        .sections(sections(content, validator))
                        .findings(content == null ? null : content.getFindingsText())
                        .impression(content == null ? null : content.getImpression())
                        .build())
                .images(images(instance, imageMapper, captureFileMapper))
                .sketch(StrUtil.isBlank(instance.getSketchUrl()) ? null
                        : ReportPrintReport.Image.builder()
                                .url(instance.getSketchUrl())
                                .build())
                .signing(signing(order, instance, users))
                .printTime(stamp(printTime))
                .build();
        return report;
    }

    /**
     * Assembles the same renderer payload and resolves the critical marker from the
     * live event (us-report-critical-value-sev). The original signature stays unchanged;
     * print/archive callers use this additive overload to carry the snapshot.
     */
    public static ReportPrintReport assemble(ExamOrder order, ReportInstance instance,
            ReportContentValidator validator, SystemUserApi users, SystemRoomApi rooms,
            ReportImageMapper imageMapper, CaptureFileMapper captureFileMapper,
            String applyDept, Date printTime, ReportCriticalValue criticalValue) {
        ReportPrintReport report = assemble(order, instance, validator, users, rooms,
                imageMapper, captureFileMapper, applyDept, printTime);
        if (criticalValue == null || "CANCELLED".equals(criticalValue.getStatus())
                || criticalValue.getCriticalText() == null
                || criticalValue.getCriticalText().isBlank()) {
            return report;
        }
        String critical = criticalValue.getCriticalText();
        if ("CONFIRMED".equals(criticalValue.getStatus())) {
            critical = critical + " —— 已确认临床 " + stamp(criticalValue.getConfirmedAt());
        }
        report.setCritical(critical);
        return report;
    }

    /** The renderer's strip fields from the order aggregate (renderer keys verbatim). */
    private static Map<String, Object> patientStrip(ExamOrder order, ReportInstance instance,
            SystemRoomApi rooms, String applyDept) {
        PatientSnapshot snapshot = order.getPatientSnapshot();
        Map<String, Object> strip = new LinkedHashMap<>();
        strip.put("name", snapshot == null ? null : snapshot.getName());
        strip.put("gender", gender(snapshot == null ? null : snapshot.getGender()));
        strip.put("age", snapshot == null ? null : snapshot.getAge());
        strip.put("imgno", snapshot == null ? null : snapshot.getPatId());
        strip.put("accno", order.getAccessionNo());
        strip.put("cardno", snapshot == null ? null : snapshot.getCardNo());
        strip.put("admissionNumber", snapshot == null ? null : snapshot.getAdmissionNumber());
        strip.put("bedNumber", snapshot == null ? null : snapshot.getBedNumber());
        // 申请科室 rides the US registration extension (the HIS opening dept - the
        // reference's 送检单位 slot, user ruling 2026-12-09); 科室 has no v1 source
        strip.put("refunit", StrUtil.trimToNull(applyDept));
        strip.put("dept", null);
        strip.put("reportTime", stamp(instance == null ? null : instance.getSignedAt()));
        strip.put("room", roomName(order.getRoomId(), rooms));
        strip.put("device", order.getDeviceName());
        strip.put("applydoc", null);
        strip.put("diag", null);
        strip.put("examitem", examItemNames(order));
        // 检查时间 rides the worklist's D7 anchor (bookingTime else createTime)
        strip.put("examTime", stamp(order.getBookingTime() != null
                ? order.getBookingTime() : order.getCreateTime()));
        return strip;
    }

    /** The measure sections with the rendered range text + positional verdicts. */
    private static List<ReportPrintReport.Section> sections(ReportContent content,
            ReportContentValidator validator) {
        List<ReportSection> raw = content == null ? null : content.getSections();
        if (CollUtil.isEmpty(raw)) {
            return new ArrayList<>();
        }
        List<ReportOverRangeFlag> flags = validator.computeOverRangeFlags(content);
        Map<Long, Boolean> flagged = new LinkedHashMap<>();
        for (ReportOverRangeFlag flag : flags) {
            flagged.put(flagKey(flag.getSectionIndex(), flag.getMeasureIndex()),
                    flag.isOverRange());
        }
        List<ReportPrintReport.Section> sections = new ArrayList<>();
        for (int s = 0; s < raw.size(); s++) {
            ReportSection section = raw.get(s);
            if (section == null) {
                continue;
            }
            List<ReportMeasure> measures = section.getMeasures();
            List<ReportPrintReport.Measure> rows = new ArrayList<>();
            if (CollUtil.isNotEmpty(measures)) {
                for (int m = 0; m < measures.size(); m++) {
                    ReportMeasure measure = measures.get(m);
                    if (measure == null) {
                        continue;
                    }
                    boolean over = Boolean.TRUE.equals(flagged.get(flagKey(s, m)));
                    rows.add(ReportPrintReport.Measure.builder()
                            .name(StrUtil.blankToDefault(measure.getLabel(),
                                    measure.getCode()))
                            .value(measure.getValue())
                            .unit(measure.getUnit())
                            .normal(normalText(measure.getNormal()))
                            .overRange(over)
                            .direction(direction(measure, over))
                            .build());
                }
            }
            sections.add(ReportPrintReport.Section.builder()
                    .name(section.getName()).measures(rows).build());
        }
        return sections;
    }

    /** The paste list, numberNo ascending, url face (the archive adds dataUri). */
    private static List<ReportPrintReport.Image> images(ReportInstance instance,
            ReportImageMapper imageMapper, CaptureFileMapper captureFileMapper) {
        List<ReportImage> rows = imageMapper.selectList(
                new LambdaQueryWrapper<ReportImage>()
                        .eq(ReportImage::getReportId, instance.getId())
                        .orderByAsc(ReportImage::getNumberNo));
        List<ReportPrintReport.Image> images = new ArrayList<>();
        for (ReportImage row : rows) {
            images.add(ReportPrintReport.Image.builder()
                    .numberNo(row.getNumberNo())
                    .captureFileId(row.getCaptureFileId())
                    .url(row.getUrl())
                    .build());
        }
        return images;
    }

    /**
     * The pendant's signing fields (the configurator's selectable candidates:
     * 报告医生/记录医生/检查医生/审核医生/报告时间/检查时间/审核时间). 检查医生
     * (exam-performer domain pending) /审核医生+审核时间 (no audit chain) ride null -
     * 空值渲染空白; 记录医生 rides the explicit picker (submit falls back to the operator);
     * 检查时间 rides the worklist's D7 anchor (bookingTime else createTime).
     */
    private static Map<String, Object> signing(ExamOrder order, ReportInstance instance,
            SystemUserApi users) {
        Map<String, Object> signing = new LinkedHashMap<>();
        UserInternalSummary signer = userSummary(instance.getSignedBy(), users);
        UserInternalSummary recorder = userSummary(instance.getRecordBy(), users);
        signing.put("reportDoctor", signer == null ? null : signer.getName());
        // the report-signature image path (renders the handwritten sign strip;
        // null degrades to the plain name text - the reference-report ruling)
        signing.put("reportDoctorSig", signer == null ? null : signer.getSignature());
        signing.put("recordDoctor", recorder == null ? null : recorder.getName());
        signing.put("recordDoctorSig", recorder == null ? null : recorder.getSignature());
        signing.put("examDoctor", null);
        signing.put("examDoctorSig", null);
        signing.put("auditDoctor", null);
        signing.put("auditDoctorSig", null);
        signing.put("reportTime", stamp(instance.getSignedAt()));
        Date examTime = order.getBookingTime() != null
                ? order.getBookingTime() : order.getCreateTime();
        signing.put("examTime", stamp(examTime));
        signing.put("auditTime", null);
        return signing;
    }

    /** The payload's date-time face: a raw Date serializes as an epoch number
     *  and the paper prints digits - the render contract carries FORMATTED
     *  strings ("yyyy-MM-dd HH:mm:ss", Hutool formatDateTime). */
    private static String stamp(Date date) {
        return date == null ? null : cn.hutool.core.date.DateUtil.formatDateTime(date);
    }

    /** The degraded 报告医师 name read (a directory outage answers null, never a guess). */
    private static UserInternalSummary userSummary(Integer uid, SystemUserApi users) {
        if (uid == null) {
            return null;
        }
        try {
            org.birdbro.common.core.R<List<UserInternalSummary>> answer =
                    users.listInternalByIds(List.of(uid));
            if (answer == null || CollUtil.isEmpty(answer.getData())) {
                return null;
            }
            return answer.getData().get(0);
        } catch (Exception degraded) {
            return null;
        }
    }

    /** The degraded 检查室 name read (a directory outage answers null, never a guess). */
    private static String roomName(Integer roomId, SystemRoomApi rooms) {
        if (roomId == null) {
            return null;
        }
        try {
            org.birdbro.common.core.R<RoomDetailDto> answer = rooms.getInternalRoom(roomId);
            return answer == null || answer.getData() == null
                    ? null : answer.getData().getName();
        } catch (Exception degraded) {
            return null;
        }
    }

    /** The order's exam-item name snapshot (检查项目 field value, 、-joined). */
    private static String examItemNames(ExamOrder order) {
        List<ExamItemRef> items = order.getExamItems();
        if (CollUtil.isEmpty(items)) {
            return null;
        }
        return items.stream()
                .map(ExamItemRef::getItemName)
                .filter(StrUtil::isNotBlank)
                .collect(Collectors.joining("、"));
    }

    /** The gender label: the stored token is the gender dict detail code
     *  (data-spec ruling: 100401 男 / 100402 女 - the registration UI writes the
     *  code); the legacy 1 男 / 2 女 rows keep rendering; else null - no
     *  fabricated token (没有数据不要显示). */
    private static String gender(Integer gender) {
        if (gender == null) {
            return null;
        }
        if (gender == 100401 || gender == 1) {
            return "男";
        }
        if (gender == 100402 || gender == 2) {
            return "女";
        }
        return null;
    }

    /** The 参考范围 column text (the renderer renders the string verbatim). */
    private static String normalText(ReportMeasureNormal normal) {
        if (normal == null) {
            return null;
        }
        if (ReportMeasureNormal.KIND_TEXT.equals(normal.getKind())) {
            return normal.getText();
        }
        if (ReportMeasureNormal.KIND_RANGE.equals(normal.getKind())) {
            String min = normal.getMin() == null
                    ? null : normal.getMin().stripTrailingZeros().toPlainString();
            String max = normal.getMax() == null
                    ? null : normal.getMax().stripTrailingZeros().toPlainString();
            if (min != null && max != null) {
                return min + "-" + max;
            }
            if (max != null) {
                return "≤" + max;
            }
            if (min != null) {
                return "≥" + min;
            }
        }
        return null;
    }

    /** Positional verdict key (sectionIndex × measureIndex, document order). */
    private static long flagKey(int sectionIndex, int measureIndex) {
        return sectionIndex * 1_000_000L + measureIndex;
    }

    /**
     * The print arrow's direction beside the verdict: high/low only when a numeric
     * value sits outside the range normal, null in-range - mirrors the validator's
     * inclusive rule (boundary never flags) on the same document-sourced normal the
     * no-anchor verdict call reads.
     */
    private static String direction(ReportMeasure measure, boolean overRange) {
        if (!overRange) {
            return null;
        }
        ReportMeasureNormal normal = measure.getNormal();
        if (normal == null || !ReportMeasureNormal.KIND_RANGE.equals(normal.getKind())) {
            return null;
        }
        String value = measure.getValue();
        if (StrUtil.isBlank(value)) {
            return null;
        }
        BigDecimal numeric;
        try {
            numeric = new BigDecimal(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
        if (normal.getMax() != null && numeric.compareTo(normal.getMax()) > 0) {
            return "high";
        }
        return normal.getMin() != null && numeric.compareTo(normal.getMin()) < 0 ? "low" : null;
    }
}
