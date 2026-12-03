package org.birdbro.lumen.core.report.service.impl;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import cn.hutool.core.util.StrUtil;

import org.springframework.stereotype.Service;

import org.birdbro.common.enums.ExceptionEnum;
import org.birdbro.common.exception.BusinessException;
import org.birdbro.lumen.core.report.dto.ReportOverRangeFlag;
import org.birdbro.lumen.core.report.entity.ReportContent;
import org.birdbro.lumen.core.report.entity.ReportMeasure;
import org.birdbro.lumen.core.report.entity.ReportMeasureNormal;
import org.birdbro.lumen.core.report.entity.ReportSection;
import org.birdbro.lumen.core.report.service.ReportContentValidator;

/**
 * The validator impl (us-report-workflow-sev batch 1, tasks 1.3/1.4): the version pin
 * mirrors the setting domain's content-version assert (the RepTempServiceImpl D3
 * service-side pin shape - {@code BusinessException(A0400)} naming the field), and the
 * over-range computation parses each measure value against the range normal's
 * INCLUSIVE interval (19-40: a boundary value is inside - the archived
 * rep-temp-normal-range semantics), honoring single-sided intervals by comparing only
 * the present bound. Pure computation - no persistence, no transaction: the flags ride
 * the response envelope and nothing else (design.md decision 3).
 *
 * @author birdbro
 */
@Service
public class ReportContentValidatorImpl implements ReportContentValidator {

    /** The v1 content pin (the report content model's only supported version). */
    private static final int SUPPORTED_VERSION = 1;

    @Override
    public void assertContentVersion(ReportContent content) {
        if (content == null || content.getVersion() == null
                || content.getVersion() != SUPPORTED_VERSION) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400, "content.version 必须为 1");
        }
    }

    @Override
    public List<ReportOverRangeFlag> computeOverRangeFlags(ReportContent content) {
        if (content == null || content.getSections() == null) {
            return Collections.emptyList();
        }
        List<ReportOverRangeFlag> flags = new ArrayList<>();
        List<ReportSection> sections = content.getSections();
        for (int s = 0; s < sections.size(); s++) {
            ReportSection section = sections.get(s);
            if (section == null || section.getMeasures() == null) {
                continue;
            }
            List<ReportMeasure> measures = section.getMeasures();
            for (int m = 0; m < measures.size(); m++) {
                flags.add(new ReportOverRangeFlag(s, m, isOverRange(measures.get(m))));
            }
        }
        return flags;
    }

    /**
     * The single-measure verdict: outside the inclusive range interval flags, a
     * boundary value does not, and a text/null normal or a blank/non-numeric value
     * never flags (不标红).
     */
    private boolean isOverRange(ReportMeasure measure) {
        if (measure == null || measure.getNormal() == null
                || !ReportMeasureNormal.KIND_RANGE.equals(measure.getNormal().getKind())) {
            return false;
        }
        String value = measure.getValue();
        if (StrUtil.isBlank(value)) {
            return false;
        }
        BigDecimal numeric;
        try {
            numeric = new BigDecimal(value.trim());
        } catch (NumberFormatException e) {
            return false;
        }
        ReportMeasureNormal normal = measure.getNormal();
        if (normal.getMax() != null && numeric.compareTo(normal.getMax()) > 0) {
            return true;
        }
        return normal.getMin() != null && numeric.compareTo(normal.getMin()) < 0;
    }
}
