package org.birdbro.lumen.us.report;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

import org.birdbro.common.exception.BusinessException;
import org.birdbro.lumen.core.report.dto.ReportOverRangeFlag;
import org.birdbro.lumen.core.report.entity.ReportContent;
import org.birdbro.lumen.core.report.entity.ReportMeasure;
import org.birdbro.lumen.core.report.entity.ReportMeasureNormal;
import org.birdbro.lumen.core.report.entity.ReportSection;
import org.birdbro.lumen.core.report.service.ReportContentValidator;
import org.birdbro.lumen.core.report.service.impl.ReportContentValidatorImpl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Validator behavior proof (us-report-workflow-sev batch 1, tasks 1.2 version pin +
 * 1.3 over-range computation; design.md decision 3; the rep-temp-normal-range parsing
 * rules). Pure unit level - no Spring, no database:
 *
 * <ul>
 *   <li>version pin: a content document whose {@code version} is missing or != 1 is
 *       REJECTED (the "Unknown content version is rejected" scenario - the save must
 *       refuse, nothing persists);</li>
 *   <li>over-range: for every measure carrying a range normal the validator computes an
 *       over-range boolean from the value (above max / below min flags; boundary values
 *       do NOT flag - the 19-40 interval is inclusive), single-sided ranges honor the
 *       one present bound, a text normal and a null normal never flag, and a blank /
 *       non-numeric value never flags (不标红). Flags are positional
 *       (sectionIndex/measureIndex in document order), returned on the response
 *       envelope - never persisted, never a blocker.</li>
 * </ul>
 *
 * @author birdbro
 */
class UsReportContentValidatorTests {

    private final ReportContentValidator validator = new ReportContentValidatorImpl();

    // ===================== version pin (task 1.2) =====================

    @Test
    void versionOneIsAccepted() {
        validator.assertContentVersion(content(1));
    }

    @Test
    void versionTwoIsRejected() {
        BusinessException thrown = assertThrows(BusinessException.class,
                () -> validator.assertContentVersion(content(2)));
        assertTrue(thrown.getMessage().contains("version"),
                "the rejection must name the version field: " + thrown.getMessage());
    }

    @Test
    void missingVersionIsRejected() {
        assertThrows(BusinessException.class, () -> validator.assertContentVersion(content(null)));
        assertThrows(BusinessException.class, () -> validator.assertContentVersion(null),
                "a null document carries no version and is rejected too");
    }

    // ===================== over-range computation (task 1.3) =====================

    @Test
    void twoSidedRangeFlagsValuesOutsideTheInterval() {
        // 19-40 inclusive interval: 41/18 over, boundaries and inside values not
        assertEquals(Boolean.TRUE, overRange(measure("41", normal("range", "19", "40"))));
        assertEquals(Boolean.TRUE, overRange(measure("18", normal("range", "19", "40"))));
        assertEquals(Boolean.FALSE, overRange(measure("40", normal("range", "19", "40"))));
        assertEquals(Boolean.FALSE, overRange(measure("19", normal("range", "19", "40"))));
        assertEquals(Boolean.FALSE, overRange(measure("34.5", normal("range", "19", "40"))));
    }

    @Test
    void singleSidedMaxHonorsOnlyTheUpperBound() {
        // <5 shape (min null): 5 not over, 5.1 over, 0 not over
        assertEquals(Boolean.FALSE, overRange(measure("5", normal("range", null, "5"))));
        assertEquals(Boolean.TRUE, overRange(measure("5.1", normal("range", null, "5"))));
        assertEquals(Boolean.FALSE, overRange(measure("0", normal("range", null, "5"))));
    }

    @Test
    void singleSidedMinHonorsOnlyTheLowerBound() {
        // >3 shape (max null): 3 not over, 2.9 over, 100 not over
        assertEquals(Boolean.FALSE, overRange(measure("3", normal("range", "3", null))));
        assertEquals(Boolean.TRUE, overRange(measure("2.9", normal("range", "3", null))));
        assertEquals(Boolean.FALSE, overRange(measure("100", normal("range", "3", null))));
    }

    @Test
    void textAndNullNormalsNeverFlag() {
        assertEquals(Boolean.FALSE, overRange(measure("999", normal("text", null, null))));
        ReportMeasure none = ReportMeasure.builder()
                .code("AO").label("主动脉根部内径").unit("mm").value("999").build();
        assertEquals(Boolean.FALSE, overRange(none),
                "a measure without a normal object carries no range rule - never flagged");
    }

    @Test
    void blankOrNonNumericValuesNeverFlag() {
        assertEquals(Boolean.FALSE, overRange(measure(null, normal("range", "19", "40"))));
        assertEquals(Boolean.FALSE, overRange(measure("", normal("range", "19", "40"))));
        assertEquals(Boolean.FALSE, overRange(measure("   ", normal("range", "19", "40"))));
        assertEquals(Boolean.FALSE, overRange(measure("12mm", normal("range", "19", "40"))));
        assertEquals(Boolean.FALSE, overRange(measure("阴性", normal("range", "19", "40"))));
    }

    @Test
    void valueIsTrimmedBeforeTheNumericParse() {
        assertEquals(Boolean.TRUE, overRange(measure(" 41 ", normal("range", "19", "40"))));
        assertEquals(Boolean.FALSE, overRange(measure(" 30 ", normal("range", "19", "40"))));
    }

    @Test
    void flagsRidePositionallyInDocumentOrder() {
        ReportContent content = ReportContent.builder()
                .version(1)
                .sections(Arrays.asList(
                        ReportSection.builder().name("心脏")
                                .measures(Arrays.asList(
                                        measure("41", normal("range", "19", "40")),
                                        measure("10", normal("text", null, null))))
                                .build(),
                        ReportSection.builder().name("肝脏")
                                .measures(Collections.singletonList(
                                        measure("6", normal("range", null, "5"))))
                                .build()))
                .findingsText("prose")
                .impression("conclusion")
                .build();

        List<ReportOverRangeFlag> flags = validator.computeOverRangeFlags(content);
        assertEquals(3, flags.size(),
                "every measure of every section gets exactly one positional flag entry");
        assertEquals(0, flags.get(0).getSectionIndex());
        assertEquals(0, flags.get(0).getMeasureIndex());
        assertTrue(flags.get(0).isOverRange(), "41 outside 19-40 flags");
        assertEquals(0, flags.get(1).getSectionIndex());
        assertEquals(1, flags.get(1).getMeasureIndex());
        assertEquals(Boolean.FALSE, flags.get(1).isOverRange(), "text normal never flags");
        assertEquals(1, flags.get(2).getSectionIndex());
        assertEquals(0, flags.get(2).getMeasureIndex());
        assertTrue(flags.get(2).isOverRange(), "6 above the single-sided max 5 flags");
    }

    @Test
    void emptyOrMeasurelessContentYieldsNoFlags() {
        assertTrue(validator.computeOverRangeFlags(null).isEmpty(),
                "a null document computes no flags");
        assertTrue(validator.computeOverRangeFlags(ReportContent.builder().version(1).build())
                .isEmpty(), "no sections computes no flags");
        assertTrue(validator.computeOverRangeFlags(ReportContent.builder().version(1)
                .sections(Collections.singletonList(
                        ReportSection.builder().name("空节").build()))
                .build())
                .isEmpty(), "a measureless section computes no flags");
    }

    // ===================== helpers =====================

    private ReportContent content(Integer version) {
        return ReportContent.builder()
                .version(version)
                .sections(Collections.singletonList(ReportSection.builder()
                        .name("心脏")
                        .measures(Collections.singletonList(
                                measure("34.5", normal("range", "19", "40"))))
                        .build()))
                .findingsText("prose")
                .impression("conclusion")
                .build();
    }

    private ReportMeasure measure(String value, ReportMeasureNormal normal) {
        return ReportMeasure.builder()
                .code("AO")
                .label("主动脉根部内径")
                .unit("mm")
                .normal(normal)
                .value(value)
                .build();
    }

    private ReportMeasureNormal normal(String kind, String min, String max) {
        return ReportMeasureNormal.builder()
                .kind(kind)
                .min(min == null ? null : new BigDecimal(min))
                .max(max == null ? null : new BigDecimal(max))
                .text("text".equals(kind) ? "阴性" : null)
                .build();
    }

    /** The single-measure over-range verdict for the given measure (section 0, measure 0). */
    private Boolean overRange(ReportMeasure measure) {
        ReportContent content = ReportContent.builder()
                .version(1)
                .sections(Collections.singletonList(ReportSection.builder()
                        .name("心脏")
                        .measures(Collections.singletonList(measure))
                        .build()))
                .build();
        List<ReportOverRangeFlag> flags = validator.computeOverRangeFlags(content);
        assertEquals(1, flags.size(), "one measure yields exactly one flag entry");
        return flags.get(0).isOverRange();
    }
}
