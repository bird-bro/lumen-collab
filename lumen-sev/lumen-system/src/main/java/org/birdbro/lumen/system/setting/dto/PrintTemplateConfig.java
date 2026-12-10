package org.birdbro.lumen.system.setting.dto;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonAnyGetter;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonIgnore;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The structured print-template config ({@code rep_print_template.config} jsonb,
 * report-print-template design D3): the fixed skeleton's knob set, versioned.
 * KNOWN knobs are typed; UNKNOWN keys ride {@link #unknown} verbatim through every
 * save/read round-trip (the D3 evolvability rule - an older backend must never
 * silently strip a newer frontend's knobs). The normalizer
 * ({@code PrintConfigNormalizer}) clamps/default-fills the known knobs; the
 * renderer JS reads defensively (missing knob = built-in default), so a NULL
 * member anywhere degrades to the renderer's default rather than breaking a page.
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class PrintTemplateConfig {

    /** Config shape version (1 = the batch-1 knob set; >= 1 kept verbatim). */
    private Integer version;

    /** Page geometry (A4 portrait; margins [left, top, right, bottom] in mm). */
    private PageCfg page;

    /** Header block (title text/alignment, hospital name, QR on/off). */
    private HeaderCfg header;

    /** Per-section visibility switches. */
    private SectionsCfg sections;

    /** Patient strip (single font size + alignment + the ordered field flow). */
    private StripCfg strip;

    /** Image grid (single-image width %, area alignment). */
    private ImageCfg image;

    /** Measure table inline group count (1-3). */
    private MeasureCfg measure;

    /** 部位标识图 column (the impression row's right column; EIS-lineage endo
     *  reports - default off, no US source). */
    private SketchCfg sketch;

    /** Per-section font sizes (px). */
    private FontsCfg fonts;

    /** 签名条 (the pendant's selectable field flow - the 检查单信息 selection model). */
    private SignCfg sign;

    /** Footer note (the right-aligned footer segment). */
    private FooterCfg footer;

    /** Unknown keys preserved verbatim (D3 evolvability; never surfaced as knobs). */
    @JsonIgnore
    private Map<String, Object> unknown = new LinkedHashMap<>();

    /** Lazy init keeps the map non-null under every constructor/builder path. */
    @JsonAnyGetter
    public Map<String, Object> getUnknown() {
        if (unknown == null) {
            unknown = new LinkedHashMap<>();
        }
        return unknown;
    }

    @JsonAnySetter
    public void setUnknown(String key, Object value) {
        getUnknown().put(key, value);
    }

    /** Page geometry. */
    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class PageCfg {

        /** [left, top, right, bottom] in mm; clamped 0-50, default 15/15/15/18. */
        private List<Integer> margins;
    }

    /** Header block knobs. */
    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class HeaderCfg {

        /** Report title text (the seed default 超声检查报告单). */
        private String title;

        /** left / center / right. */
        private String titleAlign;

        /** Hospital name line ABOVE the title (user ruling 2026-12-09, the
         * reference header stacks institution over report title). */
        private String hospitalName;

        /** The hospital-name font size px (clamped 9-48, default 11). */
        private Integer hospitalFontSize;

        /** The hospital-name font weight (400 normal / 700 bold, default 700 bold
         * - user ruling 2026-12-09). */
        private Integer hospitalWeight;

        /** The hospital-name line's own alignment (left / center / right,
         * default center - independent of the title's). */
        private String hospitalAlign;

        /** The report-title font size px (clamped 9-32, default 20). */
        private Integer titleFontSize;

        /** The report-title font weight (400 normal default / 700 bold). */
        private Integer titleWeight;

        /** Hospital logo image source (dataUri or URL; empty = no logo, header left). */
        private String logo;

        /** QR box on/off. */
        private Boolean qr;

        /** Caption printed UNDER the QR box (empty = none). */
        private String qrNote;

        /** The QR caption font size px (clamped 6-14, default 9). */
        private Integer qrNoteFontSize;
    }

    /** Section visibility switches (all default true when absent). */
    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class SectionsCfg {

        private Boolean strip;
        private Boolean imgs;
        private Boolean measure;
        private Boolean finding;
        private Boolean impression;
        private Boolean crit;
        private Boolean sign;
        private Boolean condensed;
        /** 部位标识图 (the impression row's 2-col face; default FALSE - no US
         *  data source, the endo域 templates turn it on). */
        private Boolean sketch;
        /** The strip's HEAD zone line (absent = on, like the family above). */
        private Boolean stripHead;
        /** The strip's TAIL zone line (absent = on). */
        private Boolean stripTail;
        /** The condensed continuation line's 检查项目 cell (absent = on). */
        private Boolean condensedExamitem;

        /** The prose section headings (empty = the built-in 影像学所见/影像学意见). */
        private String findingLabel;
        private String impressionLabel;
    }

    /** Patient strip knobs. */
    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class StripCfg {

        /** Strip font size px (clamped 9-24, default 14). */
        private Integer fontSize;

        /** left / center / right (default left). */
        private String align;

        /** Grid columns per row (clamped 1-4, default 3 - the reference's
         * el-col-8 three-per-row table look). */
        private Integer columns;

        /** The draggable HEAD line's fields (above the red rule; default
         * 申请科室 + 检查号) - field entries only. */
        private List<Map<String, Object>> headFields;

        /** The HEAD line's own font size px (clamped 9-24; null = the strip's
         * fontSize - the pre-knob templates inherit). */
        private Integer headFontSize;

        /** The HEAD line's fields per line (clamped 1-4, default 4 = the
         * one-line spread of today's defaults). */
        private Integer headColumns;

        /** The HEAD line's own alignment: left / center / right / between
         * (null = between - the built-in spread of 申请科室|检查号). */
        private String headAlign;

        /** The draggable TAIL line's fields (below the black rule; default
         * 检查项目) - field entries only. */
        private List<Map<String, Object>> tailFields;

        /** The TAIL line's own font size px (clamped 9-24; null = the strip's
         * fontSize). */
        private Integer tailFontSize;

        /** The TAIL line's fields per line (clamped 1-4, default 4). */
        private Integer tailColumns;

        /** The TAIL line's own alignment: left / center / right (null = left). */
        private String tailAlign;

        /**
         * The ordered field flow: fixed-set entries {@code {key, show}} plus
         * insertable row-break markers {@code {break: true}} and divider
         * rules {@code {line: true}} (the user designs the strip's rows).
         */
        private List<Map<String, Object>> fields;
    }

    /** Image grid knobs. */
    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class ImageCfg {

        /** Uniform image width % of the content width (clamped 10-100, default 60;
         * the renderer caps it at 100/perRow so every image keeps ONE size). */
        private Integer singleWidthPct;

        /** Images per row (clamped 1-4, default 4 - user ruling 2026-12-09: every
         * image uniform, the row count is explicit, no row-width division). */
        private Integer perRow;

        /** left / center / right of the grid block (default center). */
        private String align;
    }

    /** 部位标识图 knobs (the impression row's right column). */
    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class SketchCfg {

        /** The sketch column's width % of the content line (clamped 10-60, default 35). */
        private Integer width;
    }

    /** 签名条 knobs (the pendant's field selection, 检查单信息-model). */
    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class SignCfg {

        /** The ordered selected flow entries ({@code {key, show}} - the fixed
         * candidate set; empty/absent = the built-in 报告医生/记录医生/报告时间
         * trio). */
        private List<Map<String, Object>> fields;
    }

    /** Measure table knobs. */
    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class MeasureCfg {

        /** Inline group count 1-3 (default 2). */
        private Integer groupCount;
    }

    /** Per-section font sizes px (clamped 9-24; strip's size rides StripCfg) plus
     *  the findings/impression text alignments (spec: per-section sizes AND alignments). */
    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class FontsCfg {

        private Integer imgs;
        private Integer measure;
        private Integer finding;
        private Integer impression;
        private Integer sign;

        /** left / center / right (default left). */
        private String findingAlign;

        /** left / center / right (default left). */
        private String impressionAlign;

        /** The finding section's min-height px (0 = off, clamped 0-600). */
        private Integer findingMinHeight;

        /** The condensed continuation line's font size px (clamped 9-18, default 12). */
        private Integer condensed;
    }

    /** Footer knobs. */
    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class FooterCfg {

        /** The right-aligned footer note. */
        private String note;

        /** The full-width centered second line under the footer row. */
        private String note2;
    }
}
