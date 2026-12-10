package org.birdbro.lumen.system.setting;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.Test;

import org.birdbro.lumen.system.setting.dto.PrintTemplateConfig;
import org.birdbro.lumen.system.setting.service.support.PrintConfigNormalizer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Config normalizer proof (report-print-template batch 1 task 1.2 - design D3): the
 * normalizer fills missing knobs with the built-in defaults, clamps margins/font
 * sizes to sane ranges, snaps invalid enums to defaults, keeps the strip flow's
 * break markers while dropping off-set field keys, and PRESERVES unknown keys
 * verbatim through a Jackson round-trip (an older backend must never strip a newer
 * frontend's knobs). Pure unit test - no Spring context.
 *
 * @author birdbro
 */
class PrintConfigNormalizerTests {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Test
    void nullConfigFillsEveryDefault() {
        PrintTemplateConfig out = PrintConfigNormalizer.normalize(null);
        assertEquals(1, out.getVersion());
        assertEquals(Arrays.asList(10, 10, 10, 10), out.getPage().getMargins());
        assertEquals("", out.getHeader().getTitle());
        assertEquals("center", out.getHeader().getTitleAlign());
        assertEquals(Boolean.TRUE, out.getHeader().getQr());
        assertAllSectionsTrue(out.getSections());
        assertEquals(Integer.valueOf(14), out.getStrip().getFontSize());
        assertEquals("left", out.getStrip().getAlign());
        assertEquals(PrintConfigNormalizer.defaultFlow(), out.getStrip().getFields());
        assertEquals(Integer.valueOf(60), out.getImage().getSingleWidthPct());
        assertEquals("center", out.getImage().getAlign());
        assertEquals(Integer.valueOf(2), out.getMeasure().getGroupCount());
        assertEquals(Integer.valueOf(14), out.getFonts().getImgs());
        assertEquals(Integer.valueOf(13), out.getFonts().getMeasure());
        assertEquals(Integer.valueOf(14), out.getFonts().getFinding());
        assertEquals(Integer.valueOf(14), out.getFonts().getImpression());
        assertEquals(Integer.valueOf(13), out.getFonts().getSign());
        assertEquals("left", out.getFonts().getFindingAlign());
        assertEquals("left", out.getFonts().getImpressionAlign());
        assertEquals("", out.getFooter().getNote());
    }

    private void assertAllSectionsTrue(PrintTemplateConfig.SectionsCfg sections) {
        assertEquals(Boolean.TRUE, sections.getStrip());
        assertEquals(Boolean.TRUE, sections.getImgs());
        assertEquals(Boolean.TRUE, sections.getMeasure());
        assertEquals(Boolean.TRUE, sections.getFinding());
        assertEquals(Boolean.TRUE, sections.getImpression());
        assertEquals(Boolean.TRUE, sections.getCrit());
        assertEquals(Boolean.TRUE, sections.getSign());
        assertEquals(Boolean.TRUE, sections.getCondensed());
    }

    @Test
    void knobsClampToSaneRanges() {
        PrintTemplateConfig in = new PrintTemplateConfig();
        in.setPage(PrintTemplateConfig.PageCfg.builder()
                .margins(Arrays.asList(-5, 99, 15, 18)).build());
        PrintTemplateConfig.StripCfg strip = new PrintTemplateConfig.StripCfg();
        strip.setFontSize(99);
        in.setStrip(strip);
        in.setImage(PrintTemplateConfig.ImageCfg.builder().singleWidthPct(200).perRow(9).build());
        in.setHeader(PrintTemplateConfig.HeaderCfg.builder()
                .logo(" logo.png ").qrNote(" 扫码 ").qrNoteFontSize(99).hospitalFontSize(0).build());
        in.setSections(PrintTemplateConfig.SectionsCfg.builder().findingLabel(" 检查所见 ").build());
        in.setFooter(PrintTemplateConfig.FooterCfg.builder().note2(" 技术支持 ").build());
        in.setMeasure(PrintTemplateConfig.MeasureCfg.builder().groupCount(7).build());
        in.setFonts(PrintTemplateConfig.FontsCfg.builder()
                .imgs(2).measure(30).finding(5).impression(99).sign(0).findingMinHeight(999).build());

        PrintTemplateConfig out = PrintConfigNormalizer.normalize(in);
        assertEquals(Arrays.asList(0, 50, 15, 18), out.getPage().getMargins());
        assertEquals(Integer.valueOf(24), out.getStrip().getFontSize());
        assertEquals(Integer.valueOf(100), out.getImage().getSingleWidthPct());
        assertEquals(Integer.valueOf(4), out.getImage().getPerRow());
        assertEquals("logo.png", out.getHeader().getLogo());
        assertEquals("扫码", out.getHeader().getQrNote());
        assertEquals(Integer.valueOf(14), out.getHeader().getQrNoteFontSize());
        assertEquals(Integer.valueOf(9), out.getHeader().getHospitalFontSize(),
                "the institution name size floors at the font minimum");
        assertEquals("检查所见", out.getSections().getFindingLabel());
        assertEquals("技术支持", out.getFooter().getNote2());
        assertEquals(Integer.valueOf(3), out.getMeasure().getGroupCount());
        assertEquals(Integer.valueOf(9), out.getFonts().getImgs());
        assertEquals(Integer.valueOf(24), out.getFonts().getMeasure());
        assertEquals(Integer.valueOf(9), out.getFonts().getFinding());
        assertEquals(Integer.valueOf(24), out.getFonts().getImpression());
        assertEquals(Integer.valueOf(9), out.getFonts().getSign());
        assertEquals(Integer.valueOf(600), out.getFonts().getFindingMinHeight());
    }

    @Test
    void inRangeKnobsSurviveLowerBounds() {
        PrintTemplateConfig in = new PrintTemplateConfig();
        PrintTemplateConfig.StripCfg strip = new PrintTemplateConfig.StripCfg();
        strip.setFontSize(5);
        in.setStrip(strip);
        in.setImage(PrintTemplateConfig.ImageCfg.builder().singleWidthPct(20).perRow(0).build());
        in.setHeader(PrintTemplateConfig.HeaderCfg.builder().qrNoteFontSize(2).build());
        in.setMeasure(PrintTemplateConfig.MeasureCfg.builder().groupCount(0).build());
        PrintTemplateConfig out = PrintConfigNormalizer.normalize(in);
        assertEquals(Integer.valueOf(9), out.getStrip().getFontSize());
        assertEquals(Integer.valueOf(20), out.getImage().getSingleWidthPct(),
                "the uniform width floor is 10 (the renderer caps at 100/perRow)");
        assertEquals(Integer.valueOf(1), out.getImage().getPerRow());
        assertEquals(Integer.valueOf(6), out.getHeader().getQrNoteFontSize(),
                "the QR caption size floors at 6");
        assertEquals(Integer.valueOf(1), out.getMeasure().getGroupCount());
    }

    @Test
    void invalidEnumsSnapToDefaults() {
        PrintTemplateConfig in = new PrintTemplateConfig();
        in.setHeader(PrintTemplateConfig.HeaderCfg.builder().titleAlign("up").build());
        PrintTemplateConfig.StripCfg strip = new PrintTemplateConfig.StripCfg();
        strip.setAlign("up");
        in.setStrip(strip);
        in.setImage(PrintTemplateConfig.ImageCfg.builder().align("up").build());
        in.setFonts(PrintTemplateConfig.FontsCfg.builder()
                .findingAlign("up").impressionAlign("down").build());

        PrintTemplateConfig out = PrintConfigNormalizer.normalize(in);
        assertEquals("center", out.getHeader().getTitleAlign());
        assertEquals("left", out.getStrip().getAlign());
        assertEquals("center", out.getImage().getAlign());
        assertEquals("left", out.getFonts().getFindingAlign());
        assertEquals("left", out.getFonts().getImpressionAlign());
    }

    @Test
    void stripFlowKeepsBreaksDropsOffSetKeysCoercesShow() {
        PrintTemplateConfig in = new PrintTemplateConfig();
        in.setStrip(PrintTemplateConfig.StripCfg.builder().fields(Arrays.asList(
                flowEntry("break", Boolean.TRUE, "key", "hacker"),
                flowEntry("key", "name", "show", Boolean.FALSE),
                flowEntry("key", "genderAge"),
                flowEntry("break", Boolean.TRUE))).build());

        List<Map<String, Object>> out = PrintConfigNormalizer.normalize(in).getStrip()
                .getFields();
        assertEquals(4, out.size(), "breaks and in-set entries survive, the off-set key dies");
        assertEquals(Boolean.TRUE, out.get(0).get("break"));
        assertEquals("name", out.get(1).get("key"));
        assertEquals(Boolean.FALSE, out.get(1).get("show"));
        assertEquals("genderAge", out.get(2).get("key"));
        assertEquals(Boolean.TRUE, out.get(2).get("show"), "show defaults to visible");
        assertEquals(Boolean.TRUE, out.get(3).get("break"));
    }

    @Test
    void emptiedStripFlowFallsBackToTheBuiltinFlow() {
        PrintTemplateConfig in = new PrintTemplateConfig();
        in.setStrip(PrintTemplateConfig.StripCfg.builder().fields(Arrays.asList(
                flowEntry("key", "not-in-set"), flowEntry("break", Boolean.TRUE)))
                .build());
        assertEquals(PrintConfigNormalizer.defaultFlow(),
                PrintConfigNormalizer.normalize(in).getStrip().getFields(),
                "a flow with no visible field set falls back to the built-in flow");
    }

    @Test
    void unknownKeysPreservedThroughJacksonRoundTrip() throws Exception {
        String raw = "{\"version\":1,\"page\":{\"margins\":[15,15,15,18]},"
                + "\"measure\":{\"groupCount\":2},"
                + "\"futureKnob\":{\"nested\":{\"x\":1}},\"futureFlag\":true}";
        PrintTemplateConfig parsed = JSON.readValue(raw, PrintTemplateConfig.class);
        PrintTemplateConfig out = PrintConfigNormalizer.normalize(parsed);
        String serialized = JSON.writeValueAsString(out);
        JsonNode back = JSON.readTree(serialized);
        assertEquals(1, back.path("futureKnob").path("nested").path("x").asInt(-1),
                "unknown nested keys ride the any-setter/any-getter pair verbatim");
        assertTrue(back.path("futureFlag").asBoolean(false),
                "unknown scalars survive the round trip");
        assertEquals(2, back.path("measure").path("groupCount").asInt(-1),
                "known knobs ride the typed members");
    }

    private static Map<String, Object> flowEntry(Object... pairs) {
        Map<String, Object> entry = new LinkedHashMap<>();
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            entry.put(String.valueOf(pairs[i]), pairs[i + 1]);
        }
        return entry;
    }
}
