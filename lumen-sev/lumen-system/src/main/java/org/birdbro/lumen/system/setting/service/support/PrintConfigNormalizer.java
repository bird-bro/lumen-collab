package org.birdbro.lumen.system.setting.service.support;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import cn.hutool.core.util.StrUtil;
import org.birdbro.lumen.system.setting.dto.PrintTemplateConfig;

/**
 * Server-side config normalizer (report-print-template design D3, batch 1 task 1.2):
 * clamps margins/font sizes to sane ranges, fills missing knobs with the built-in
 * defaults, and PRESERVES unknown keys - a lenient pass, never a strict schema
 * reject, so older/foreign configs keep rendering (the renderer JS reads
 * defensively on top). Applied on every save/update write; reads stay verbatim.
 *
 * <p>The patient-strip field set is FIXED by spec (性别+年龄 as ONE merged
 * {@code genderAge} unit): flow entries with a key outside the set are dropped
 * (storage hygiene - the renderer would skip them anyway); break markers and
 * per-unit visibility switches ride verbatim. An emptied flow falls back to the
 * built-in flow so a strip always has at least its identity fields.</p>
 *
 * @author birdbro
 */
public final class PrintConfigNormalizer {

    /** Alignments the renderer understands (anything else snaps to the default). */
    private static final String ALIGN_LEFT = "left";
    private static final String ALIGN_CENTER = "center";
    private static final String ALIGN_RIGHT = "right";

    /** Sane knob ranges. */
    private static final int MARGIN_MIN = 0;
    private static final int MARGIN_MAX = 50;
    private static final int FONT_MIN = 9;
    private static final int FONT_MAX = 24;
    private static final int SINGLE_IMG_MIN = 40;
    private static final int SINGLE_IMG_MAX = 100;

    /** Built-in knob defaults (aligned with the seed template + the prototype CFG). */
    private static final int[] DEFAULT_MARGINS = {15, 15, 15, 18};
    private static final int DEFAULT_STRIP_FONT = 14;
    private static final int DEFAULT_IMGS_FONT = 14;
    private static final int DEFAULT_MEASURE_FONT = 13;
    private static final int DEFAULT_FINDING_FONT = 14;
    private static final int DEFAULT_IMPRESSION_FONT = 14;
    private static final int DEFAULT_SIGN_FONT = 13;
    private static final int DEFAULT_SINGLE_IMG = 60;
    private static final int DEFAULT_GROUPS = 2;

    /** The fixed strip field set (spec exam-setting "Print Template Columns"). */
    public static final String[] FIELD_KEYS = {
            "name", "genderAge", "imgno", "accno", "room", "device",
            "applydoc", "diag", "examitem"};

    /** Built-in strip flow: the identity rows then the context rows (prototype flow). */
    public static List<Map<String, Object>> defaultFlow() {
        List<Map<String, Object>> flow = new ArrayList<>();
        for (String key : new String[] {"name", "genderAge", "imgno", "accno"}) {
            flow.add(fieldEntry(key));
        }
        flow.add(breakEntry());
        for (String key : new String[] {"room", "device", "applydoc", "diag"}) {
            flow.add(fieldEntry(key));
        }
        flow.add(breakEntry());
        flow.add(fieldEntry("examitem"));
        return flow;
    }

    private PrintConfigNormalizer() {
    }

    /** Normalizes {@code in} (null answers the full-default config). */
    public static PrintTemplateConfig normalize(PrintTemplateConfig in) {
        PrintTemplateConfig out = in == null ? new PrintTemplateConfig() : in;
        normalizeVersion(out);
        normalizePage(out);
        normalizeHeader(out);
        normalizeSections(out);
        normalizeStrip(out);
        normalizeImage(out);
        normalizeMeasure(out);
        normalizeFonts(out);
        normalizeFooter(out);
        return out;
    }

    private static void normalizeVersion(PrintTemplateConfig cfg) {
        if (cfg.getVersion() == null || cfg.getVersion() < 1) {
            cfg.setVersion(1);
        }
    }

    private static void normalizePage(PrintTemplateConfig cfg) {
        List<Integer> margins = cfg.getPage() == null ? null : cfg.getPage().getMargins();
        if (margins == null || margins.size() != 4) {
            margins = new ArrayList<>();
            for (int m : DEFAULT_MARGINS) {
                margins.add(m);
            }
        } else {
            for (int i = 0; i < 4; i++) {
                margins.set(i, clamp(margins.get(i), MARGIN_MIN, MARGIN_MAX, DEFAULT_MARGINS[i]));
            }
        }
        cfg.setPage(PrintTemplateConfig.PageCfg.builder().margins(margins).build());
    }

    private static void normalizeHeader(PrintTemplateConfig cfg) {
        PrintTemplateConfig.HeaderCfg in = cfg.getHeader();
        cfg.setHeader(PrintTemplateConfig.HeaderCfg.builder()
                .title(in == null ? "" : StrUtil.nullToEmpty(in.getTitle()))
                .titleAlign(align(in == null ? null : in.getTitleAlign(), ALIGN_CENTER))
                .hospitalName(in == null ? "" : StrUtil.nullToEmpty(in.getHospitalName()))
                .qr(in == null || in.getQr() == null ? Boolean.TRUE : in.getQr())
                .build());
    }

    private static void normalizeSections(PrintTemplateConfig cfg) {
        PrintTemplateConfig.SectionsCfg in = cfg.getSections();
        cfg.setSections(PrintTemplateConfig.SectionsCfg.builder()
                .strip(section(in == null ? null : in.getStrip()))
                .imgs(section(in == null ? null : in.getImgs()))
                .measure(section(in == null ? null : in.getMeasure()))
                .finding(section(in == null ? null : in.getFinding()))
                .impression(section(in == null ? null : in.getImpression()))
                .crit(section(in == null ? null : in.getCrit()))
                .sign(section(in == null ? null : in.getSign()))
                .condensed(section(in == null ? null : in.getCondensed()))
                .build());
    }

    private static void normalizeStrip(PrintTemplateConfig cfg) {
        PrintTemplateConfig.StripCfg in = cfg.getStrip();
        List<Map<String, Object>> fields = in == null ? null : in.getFields();
        List<Map<String, Object>> cleaned = new ArrayList<>();
        int fieldCount = 0;
        if (fields != null) {
            for (Map<String, Object> entry : fields) {
                Map<String, Object> normalized = normalizeFlowEntry(entry);
                if (normalized != null) {
                    if (normalized.containsKey("key")) {
                        fieldCount++;
                    }
                    cleaned.add(normalized);
                }
            }
        }
        if (fieldCount == 0) {
            cleaned = defaultFlow();
        }
        cfg.setStrip(PrintTemplateConfig.StripCfg.builder()
                .fontSize(clamp(in == null ? null : in.getFontSize(), FONT_MIN, FONT_MAX,
                        DEFAULT_STRIP_FONT))
                .align(align(in == null ? null : in.getAlign(), ALIGN_LEFT))
                .fields(cleaned)
                .build());
    }

    private static void normalizeImage(PrintTemplateConfig cfg) {
        PrintTemplateConfig.ImageCfg in = cfg.getImage();
        cfg.setImage(PrintTemplateConfig.ImageCfg.builder()
                .singleWidthPct(clamp(in == null ? null : in.getSingleWidthPct(),
                        SINGLE_IMG_MIN, SINGLE_IMG_MAX, DEFAULT_SINGLE_IMG))
                .align(align(in == null ? null : in.getAlign(), ALIGN_CENTER))
                .build());
    }

    private static void normalizeMeasure(PrintTemplateConfig cfg) {
        PrintTemplateConfig.MeasureCfg in = cfg.getMeasure();
        cfg.setMeasure(PrintTemplateConfig.MeasureCfg.builder()
                .groupCount(clamp(in == null ? null : in.getGroupCount(), 1, 3, DEFAULT_GROUPS))
                .build());
    }

    private static void normalizeFonts(PrintTemplateConfig cfg) {
        PrintTemplateConfig.FontsCfg in = cfg.getFonts();
        cfg.setFonts(PrintTemplateConfig.FontsCfg.builder()
                .imgs(clamp(in == null ? null : in.getImgs(), FONT_MIN, FONT_MAX,
                        DEFAULT_IMGS_FONT))
                .measure(clamp(in == null ? null : in.getMeasure(), FONT_MIN, FONT_MAX,
                        DEFAULT_MEASURE_FONT))
                .finding(clamp(in == null ? null : in.getFinding(), FONT_MIN, FONT_MAX,
                        DEFAULT_FINDING_FONT))
                .impression(clamp(in == null ? null : in.getImpression(), FONT_MIN, FONT_MAX,
                        DEFAULT_IMPRESSION_FONT))
                .sign(clamp(in == null ? null : in.getSign(), FONT_MIN, FONT_MAX,
                        DEFAULT_SIGN_FONT))
                .findingAlign(align(in == null ? null : in.getFindingAlign(), ALIGN_LEFT))
                .impressionAlign(align(in == null ? null : in.getImpressionAlign(), ALIGN_LEFT))
                .build());
    }

    private static void normalizeFooter(PrintTemplateConfig cfg) {
        PrintTemplateConfig.FooterCfg in = cfg.getFooter();
        cfg.setFooter(PrintTemplateConfig.FooterCfg.builder()
                .note(in == null ? "" : StrUtil.nullToEmpty(in.getNote()))
                .build());
    }

    // ===================== flow entry shape =====================

    /** Keeps break markers and fixed-set field entries; drops everything else. */
    private static Map<String, Object> normalizeFlowEntry(Map<String, Object> entry) {
        if (entry == null) {
            return null;
        }
        if (Boolean.TRUE.equals(entry.get("break"))) {
            Map<String, Object> brk = new LinkedHashMap<>();
            brk.put("break", true);
            return brk;
        }
        Object key = entry.get("key");
        if (key == null || !isFieldKey(String.valueOf(key))) {
            return null;
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("key", String.valueOf(key));
        out.put("show", !Boolean.FALSE.equals(entry.get("show")));
        return out;
    }

    private static boolean isFieldKey(String key) {
        for (String field : FIELD_KEYS) {
            if (field.equals(key)) {
                return true;
            }
        }
        return false;
    }

    private static Map<String, Object> fieldEntry(String key) {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("key", key);
        entry.put("show", true);
        return entry;
    }

    private static Map<String, Object> breakEntry() {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("break", true);
        return entry;
    }

    // ===================== scalar clamps =====================

    private static int clamp(Integer value, int min, int max, int fallback) {
        if (value == null) {
            return fallback;
        }
        return Math.max(min, Math.min(max, value));
    }

    private static String align(String value, String fallback) {
        return ALIGN_LEFT.equals(value) || ALIGN_CENTER.equals(value)
                || ALIGN_RIGHT.equals(value) ? value : fallback;
    }

    private static Boolean section(Boolean value) {
        return value == null ? Boolean.TRUE : value;
    }
}
