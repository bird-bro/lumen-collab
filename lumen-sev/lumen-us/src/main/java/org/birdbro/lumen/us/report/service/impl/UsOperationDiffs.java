package org.birdbro.lumen.us.report.service.impl;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import cn.hutool.core.util.StrUtil;

import org.birdbro.lumen.core.exam.entity.OperationFieldChange;
import org.birdbro.lumen.core.report.entity.ReportContent;
import org.birdbro.lumen.core.report.entity.ReportMeasure;
import org.birdbro.lumen.core.report.entity.ReportSection;

/**
 * Diff and summary helpers for report operation log entries.
 * Produces structured {@link OperationFieldChange} lists and 255-char-safe
 * summary strings for {@code us_order_operation_log}.
 */
public final class UsOperationDiffs {

    private static final int DETAIL_MAX_LEN = 255;

    private UsOperationDiffs() {
    }

    /** Computes field-level changes between two {@link ReportContent} snapshots (null when identical). */
    public static List<OperationFieldChange> diffReportContent(
            ReportContent before, ReportContent after) {
        List<OperationFieldChange> out = new ArrayList<>();
        String beforeFindings = normalizeText(before == null ? null : before.getFindingsText());
        String afterFindings = normalizeText(after == null ? null : after.getFindingsText());
        if (!Objects.equals(beforeFindings, afterFindings)) {
            out.add(OperationFieldChange.builder()
                    .field("影像学所见")
                    .before(beforeFindings)
                    .after(afterFindings)
                    .build());
        }

        String beforeImpression = normalizeText(before == null ? null : before.getImpression());
        String afterImpression = normalizeText(after == null ? null : after.getImpression());
        if (!Objects.equals(beforeImpression, afterImpression)) {
            out.add(OperationFieldChange.builder()
                    .field("影像学意见")
                    .before(beforeImpression)
                    .after(afterImpression)
                    .build());
        }

        Map<String, MeasureEntry> beforeMeasures = flattenMeasures(before);
        Map<String, MeasureEntry> afterMeasures = flattenMeasures(after);
        Set<String> allKeys = new LinkedHashSet<>(beforeMeasures.keySet());
        allKeys.addAll(afterMeasures.keySet());
        for (String key : allKeys) {
            MeasureEntry prev = beforeMeasures.get(key);
            MeasureEntry next = afterMeasures.get(key);
            String prevVal = prev == null ? null : prev.displayValue;
            String nextVal = next == null ? null : next.displayValue;
            if (!Objects.equals(prevVal, nextVal)) {
                String label = next != null ? next.fieldLabel : prev.fieldLabel;
                out.add(OperationFieldChange.builder()
                        .field(label)
                        .before(prevVal)
                        .after(nextVal)
                        .build());
            }
        }
        return out.isEmpty() ? null : out;
    }

    /** Formats a compact <=255-char summary from structured changes (null when empty). */
    public static String summarizeChanges(String prefix, List<OperationFieldChange> changes) {
        if (changes == null || changes.isEmpty()) {
            return null;
        }
        List<String> fields = new ArrayList<>(changes.size());
        for (OperationFieldChange change : changes) {
            if (StrUtil.isNotBlank(change.getField())) {
                fields.add(change.getField());
            }
        }
        if (fields.isEmpty()) {
            return null;
        }
        String head = StrUtil.isNotBlank(prefix) ? prefix + "：" : "";
        String body = head + String.join("、", fields);
        if (body.length() <= DETAIL_MAX_LEN) {
            return body;
        }
        return body.substring(0, DETAIL_MAX_LEN - 1) + "…";
    }

    private static String normalizeText(String raw) {
        return StrUtil.isBlank(raw) ? null : raw.trim();
    }

    private static Map<String, MeasureEntry> flattenMeasures(ReportContent content) {
        Map<String, MeasureEntry> map = new LinkedHashMap<>();
        if (content == null || content.getSections() == null) {
            return map;
        }
        for (ReportSection section : content.getSections()) {
            if (section == null || section.getMeasures() == null) {
                continue;
            }
            String secName = StrUtil.trimToEmpty(section.getName());
            for (ReportMeasure measure : section.getMeasures()) {
                if (measure == null) {
                    continue;
                }
                String label = StrUtil.blankToDefault(
                        StrUtil.trimToNull(measure.getLabel()),
                        StrUtil.trimToNull(measure.getCode()));
                if (label == null) {
                    continue;
                }
                String anchor = StrUtil.blankToDefault(StrUtil.trimToNull(measure.getCode()), label);
                String key = secName + "::" + anchor;
                String fieldLabel = secName.isEmpty() ? label : secName + " · " + label;
                String rawVal = StrUtil.trimToNull(measure.getValue());
                String displayVal = rawVal == null ? null
                        : (StrUtil.isNotBlank(measure.getUnit())
                                ? rawVal + " " + measure.getUnit().trim()
                                : rawVal);
                map.put(key, new MeasureEntry(fieldLabel, displayVal));
            }
        }
        return map;
    }

    private static final class MeasureEntry {
        private final String fieldLabel;
        private final String displayValue;

        private MeasureEntry(String fieldLabel, String displayValue) {
            this.fieldLabel = fieldLabel;
            this.displayValue = displayValue;
        }
    }
}
