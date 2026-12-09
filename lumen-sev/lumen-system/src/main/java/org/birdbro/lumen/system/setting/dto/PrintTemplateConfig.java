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

    /** Per-section font sizes (px). */
    private FontsCfg fonts;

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

        /** Hospital name line under the title. */
        private String hospitalName;

        /** QR box on/off. */
        private Boolean qr;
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

        /**
         * The ordered field flow: fixed-set entries {@code {key, show}} plus
         * insertable row-break markers {@code {break: true}} (spec exam-setting
         * "Print Template Columns" - the user designs the strip's rows).
         */
        private List<Map<String, Object>> fields;
    }

    /** Image grid knobs. */
    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class ImageCfg {

        /** Single-image width % of the content width (clamped 40-100, default 60). */
        private Integer singleWidthPct;

        /** left / center / right of the grid block (default center). */
        private String align;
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
    }

    /** Footer knobs. */
    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class FooterCfg {

        /** The right-aligned footer note. */
        private String note;
    }
}
