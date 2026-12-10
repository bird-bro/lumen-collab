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
    /** The HEAD zone line's two-end spread (申请科室|检查号 - the reference look). */
    private static final String ALIGN_BETWEEN = "between";

    /** Sane knob ranges. */
    private static final int MARGIN_MIN = 0;
    private static final int MARGIN_MAX = 50;
    private static final int FONT_MIN = 9;
    private static final int FONT_MAX = 24;
    private static final int SINGLE_IMG_MIN = 10;
    private static final int SINGLE_IMG_MAX = 100;

    /** Built-in knob defaults (aligned with the seed template + the prototype CFG). */
    private static final int[] DEFAULT_MARGINS = {10, 10, 10, 10};
    private static final int DEFAULT_STRIP_FONT = 14;
    private static final int DEFAULT_IMGS_FONT = 14;
    private static final int DEFAULT_MEASURE_FONT = 13;
    private static final int DEFAULT_FINDING_FONT = 14;
    private static final int DEFAULT_IMPRESSION_FONT = 14;
    private static final int DEFAULT_SIGN_FONT = 13;
    private static final int DEFAULT_SINGLE_IMG = 60;
    private static final int PER_ROW_MIN = 1;
    private static final int PER_ROW_MAX = 4;
    private static final int DEFAULT_PER_ROW = 4;
    private static final int SKETCH_W_MIN = 10;
    private static final int SKETCH_W_MAX = 60;
    private static final int DEFAULT_SKETCH_W = 35;
    private static final int QR_NOTE_MIN = 6;
    private static final int QR_NOTE_MAX = 14;
    private static final int DEFAULT_QR_NOTE_SIZE = 9;
    private static final int DEFAULT_HOSPITAL_FONT = 11;
    private static final int HOSPITAL_FONT_MIN = 9;
    private static final int HOSPITAL_FONT_MAX = 48;
    private static final int TITLE_SIZE_MIN = 9;
    private static final int TITLE_SIZE_MAX = 32;
    private static final int DEFAULT_TITLE_SIZE = 20;
    private static final int COLS_MIN = 1;
    private static final int COLS_MAX = 4;
    private static final int DEFAULT_COLS = 3;
    /** The zone-flow defaults (申请科室+检查号 head / 检查项目 tail). */
    private static final String[] DEFAULT_HEAD_FIELDS = {"refunit", "accno"};
    private static final String[] DEFAULT_TAIL_FIELDS = {"examitem"};
    /** The 签名条 candidates + the built-in trio. */
    private static final List<String> SIGN_FIELD_KEYS = List.of(
            "reportDoctor", "recordDoctor", "examDoctor", "auditDoctor",
            "reportTime", "examTime", "auditTime");
    private static final List<String> DEFAULT_SIGN_FIELDS =
            List.of("reportDoctor", "recordDoctor", "reportTime");
    private static final int MIN_HEIGHT_MIN = 0;
    private static final int MIN_HEIGHT_MAX = 600;
    private static final int CONDENSED_MIN = 9;
    private static final int CONDENSED_MAX = 18;
    private static final int DEFAULT_CONDENSED = 12;
    private static final int DEFAULT_GROUPS = 2;

    /** The strip field set - the renderer's FIELD_LABELS verbatim (the flow
     * whitelist; a narrower set here would silently DROP chips the panel
     * offers, the 2026-12-09 保存无效 report). */
    public static final String[] FIELD_KEYS = {
            "name", "genderAge", "imgno", "accno", "cardno", "admissionBed",
            "refunit", "dept", "reportTime", "examTime", "room", "device",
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
        normalizeSign(out);
        normalizeSketch(out);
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
                .hospitalFontSize(clamp(in == null ? null : in.getHospitalFontSize(),
                        HOSPITAL_FONT_MIN, HOSPITAL_FONT_MAX, DEFAULT_HOSPITAL_FONT))
                .hospitalWeight(in == null || !Integer.valueOf(400).equals(in.getHospitalWeight())
                        ? 700 : 400)
                .hospitalAlign(align(in == null ? null : in.getHospitalAlign(), ALIGN_CENTER))
                .titleFontSize(clamp(in == null ? null : in.getTitleFontSize(),
                        TITLE_SIZE_MIN, TITLE_SIZE_MAX, DEFAULT_TITLE_SIZE))
                .titleWeight(in == null || !Integer.valueOf(700).equals(in.getTitleWeight())
                        ? 400 : 700)
                .logo(in == null ? "" : StrUtil.trimToEmpty(in.getLogo()))
                .qr(in == null || in.getQr() == null ? Boolean.TRUE : in.getQr())
                .qrNote(in == null ? "" : StrUtil.trimToEmpty(in.getQrNote()))
                .qrNoteFontSize(clamp(in == null ? null : in.getQrNoteFontSize(),
                        QR_NOTE_MIN, QR_NOTE_MAX, DEFAULT_QR_NOTE_SIZE))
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
                // the 部位标识图 switch defaults FALSE (no US source) - unlike the
                // other sections it is NOT an absence-means-on knob
                .sketch(in != null && Boolean.TRUE.equals(in.getSketch()))
                .stripHead(section(in == null ? null : in.getStripHead()))
                .stripTail(section(in == null ? null : in.getStripTail()))
                .condensedExamitem(section(in == null ? null : in.getCondensedExamitem()))
                .findingLabel(in == null ? "" : StrUtil.trimToEmpty(in.getFindingLabel()))
                .impressionLabel(in == null ? "" : StrUtil.trimToEmpty(in.getImpressionLabel()))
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
                .columns(clamp(in == null ? null : in.getColumns(),
                        COLS_MIN, COLS_MAX, DEFAULT_COLS))
                .headFields(zoneFlow(in == null ? null : in.getHeadFields(),
                        DEFAULT_HEAD_FIELDS))
                .headFontSize(clampOrNull(in == null ? null : in.getHeadFontSize(),
                        FONT_MIN, FONT_MAX))
                .headColumns(clamp(in == null ? null : in.getHeadColumns(),
                        COLS_MIN, COLS_MAX, COLS_MAX))
                .headAlign(zoneAlign(in == null ? null : in.getHeadAlign()))
                .tailFields(zoneFlow(in == null ? null : in.getTailFields(),
                        DEFAULT_TAIL_FIELDS))
                .tailFontSize(clampOrNull(in == null ? null : in.getTailFontSize(),
                        FONT_MIN, FONT_MAX))
                .tailColumns(clamp(in == null ? null : in.getTailColumns(),
                        COLS_MIN, COLS_MAX, COLS_MAX))
                .tailAlign(align(in == null ? null : in.getTailAlign(), null))
                .fields(cleaned)
                .build());
    }

    private static void normalizeImage(PrintTemplateConfig cfg) {
        PrintTemplateConfig.ImageCfg in = cfg.getImage();
        cfg.setImage(PrintTemplateConfig.ImageCfg.builder()
                .singleWidthPct(clamp(in == null ? null : in.getSingleWidthPct(),
                        SINGLE_IMG_MIN, SINGLE_IMG_MAX, DEFAULT_SINGLE_IMG))
                .perRow(clamp(in == null ? null : in.getPerRow(),
                        PER_ROW_MIN, PER_ROW_MAX, DEFAULT_PER_ROW))
                .align(align(in == null ? null : in.getAlign(), ALIGN_CENTER))
                .build());
    }

    private static void normalizeMeasure(PrintTemplateConfig cfg) {
        PrintTemplateConfig.MeasureCfg in = cfg.getMeasure();
        cfg.setMeasure(PrintTemplateConfig.MeasureCfg.builder()
                .groupCount(clamp(in == null ? null : in.getGroupCount(), 1, 3, DEFAULT_GROUPS))
                .build());
    }

    /** 签名条 field flow: the fixed candidate set only, selection order kept,
     * duplicates dropped, show flags kept; absent/emptied = the built-in trio. */
    private static void normalizeSign(PrintTemplateConfig cfg) {
        PrintTemplateConfig.SignCfg in = cfg.getSign();
        List<Map<String, Object>> cleaned = new ArrayList<>();
        if (in != null && in.getFields() != null) {
            for (Map<String, Object> entry : in.getFields()) {
                Object key = entry == null ? null : entry.get("key");
                if (key instanceof String && SIGN_FIELD_KEYS.contains(key)
                        && cleaned.stream().noneMatch(e -> key.equals(e.get("key")))) {
                    Map<String, Object> e = new LinkedHashMap<>();
                    e.put("key", key);
                    e.put("show", !Boolean.FALSE.equals(entry.get("show")));
                    cleaned.add(e);
                }
            }
        }
        if (cleaned.isEmpty()) {
            for (String key : DEFAULT_SIGN_FIELDS) {
                Map<String, Object> e = new LinkedHashMap<>();
                e.put("key", key);
                e.put("show", true);
                cleaned.add(e);
            }
        }
        cfg.setSign(PrintTemplateConfig.SignCfg.builder().fields(cleaned).build());
    }

    private static void normalizeSketch(PrintTemplateConfig cfg) {
        PrintTemplateConfig.SketchCfg in = cfg.getSketch();
        cfg.setSketch(PrintTemplateConfig.SketchCfg.builder()
                .width(clamp(in == null ? null : in.getWidth(),
                        SKETCH_W_MIN, SKETCH_W_MAX, DEFAULT_SKETCH_W))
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
                .findingMinHeight(clamp(in == null ? null : in.getFindingMinHeight(),
                        MIN_HEIGHT_MIN, MIN_HEIGHT_MAX, 0))
                .condensed(clamp(in == null ? null : in.getCondensed(),
                        CONDENSED_MIN, CONDENSED_MAX, DEFAULT_CONDENSED))
                .build());
    }

    private static void normalizeFooter(PrintTemplateConfig cfg) {
        PrintTemplateConfig.FooterCfg in = cfg.getFooter();
        cfg.setFooter(PrintTemplateConfig.FooterCfg.builder()
                .note(in == null ? "" : StrUtil.nullToEmpty(in.getNote()))
                .note2(in == null ? "" : StrUtil.trimToEmpty(in.getNote2()))
                .build());
    }

    // ===================== flow entry shape =====================

    /** Keeps break markers and fixed-set field entries; drops everything else. */
    /** A head/tail ZONE flow: FIELD entries only (breaks/line markers drop);
     * an empty submitted set falls back to the zone default. */
    private static List<Map<String, Object>> zoneFlow(List<Map<String, Object>> entries,
            String[] defaultKeys) {
        List<Map<String, Object>> out = new ArrayList<>();
        if (entries != null) {
            for (Map<String, Object> entry : entries) {
                Map<String, Object> normalized = normalizeFlowEntry(entry);
                if (normalized != null && normalized.containsKey("key")) {
                    out.add(normalized);
                }
            }
        }
        if (out.isEmpty()) {
            for (String key : defaultKeys) {
                Map<String, Object> e = new LinkedHashMap<>();
                e.put("key", key);
                e.put("show", true);
                out.add(e);
            }
        }
        return out;
    }

    private static Map<String, Object> normalizeFlowEntry(Map<String, Object> entry) {
        if (entry == null) {
            return null;
        }
        if (Boolean.TRUE.equals(entry.get("break"))) {
            Map<String, Object> brk = new LinkedHashMap<>();
            brk.put("break", true);
            return brk;
        }
        if (Boolean.TRUE.equals(entry.get("line"))) {
            Map<String, Object> line = new LinkedHashMap<>();
            line.put("line", true);
            return line;
        }
        Object key = entry.get("key");
        if (key == null || !isFieldKey(String.valueOf(key))) {
            return null;
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("key", String.valueOf(key));
        out.put("show", !Boolean.FALSE.equals(entry.get("show")));
        if (entry.get("width") instanceof Number) {
            int w = ((Number) entry.get("width")).intValue();
            if (w >= 1 && w <= 100) {
                out.put("width", w);
            }
        }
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

    /** Zone-line alignment: the plain trio plus 'between' (the HEAD line's
     * built-in spread); anything else = unset (null = the zone's default). */
    private static String zoneAlign(String value) {
        return ALIGN_LEFT.equals(value) || ALIGN_CENTER.equals(value)
                || ALIGN_RIGHT.equals(value) || ALIGN_BETWEEN.equals(value) ? value : null;
    }

    /** Nullable clamp - null passes through (the zone font sizes' inherit
     * semantics: absent = the strip's fontSize, never a frozen copy). */
    private static Integer clampOrNull(Integer value, int min, int max) {
        return value == null ? null : Math.max(min, Math.min(max, value));
    }

    private static Boolean section(Boolean value) {
        return value == null ? Boolean.TRUE : value;
    }
}
