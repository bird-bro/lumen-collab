package org.birdbro.lumen.system.setting;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

import javax.script.ScriptEngine;
import javax.script.ScriptEngineManager;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Renderer golden sample (report-print-template batch 1 task 1.6 - spec deltas
 * report-print-pipeline "Three-Layer Pagination Model" / "First-Page Patient Strip
 * and Condensed Continuation Header" / "Image Grid Auto Layout" / "Measure Table
 * Inline Group Layout" / "Signature Strip as Page-Bottom Pendant"). The renderer's
 * PURE layout core (print-renderer.js, ES5.1, DOM-free) is executed through the
 * JDK's bundled Nashorn engine against a fixture config + report and the page
 * model is asserted - the deep visual check stays with the user's browser
 * checklist (project testing discipline). Pure JUnit - no Spring context.
 *
 * @author birdbro
 */
class PrintRendererGoldenTests {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static ScriptEngine engine;

    /** The fixture knob set: diag hidden, break after 申请医生, groups 2, 60% single. */
    private static final String CFG = "{\"version\":1,"
            + "\"page\":{\"margins\":[15,15,15,18]},"
            + "\"header\":{\"title\":\"超声检查报告单\",\"titleAlign\":\"center\","
            + "\"hospitalName\":\"XX 医院\",\"qr\":true},"
            + "\"sections\":{\"strip\":true,\"imgs\":true,\"measure\":true,"
            + "\"finding\":true,\"impression\":true,\"crit\":true,\"sign\":true,"
            + "\"condensed\":true},"
            + "\"strip\":{\"fontSize\":14,\"align\":\"left\",\"fields\":["
            + "{\"key\":\"name\",\"show\":true},{\"key\":\"genderAge\",\"show\":true},"
            + "{\"key\":\"imgno\",\"show\":true},{\"key\":\"accno\",\"show\":true},"
            + "{\"break\":true},{\"key\":\"room\",\"show\":true},"
            + "{\"key\":\"device\",\"show\":true},{\"key\":\"applydoc\",\"show\":true},"
            + "{\"break\":true},{\"key\":\"examitem\",\"show\":true}]},"
            + "\"image\":{\"singleWidthPct\":60,\"align\":\"center\"},"
            + "\"measure\":{\"groupCount\":2},"
            + "\"fonts\":{\"imgs\":14,\"measure\":13,\"finding\":14,\"impression\":14,"
            + "\"sign\":13,\"findingAlign\":\"left\",\"impressionAlign\":\"left\"},"
            + "\"footer\":{\"note\":\"本报告仅作临床参考\"}}";

    /** The fixture report: 6 images (4+2 wrap), 5 measures, no 临床诊断 value. */
    private static final String REPORT = "{\"patientStrip\":{"
            + "\"name\":\"张三\",\"gender\":\"男\",\"age\":\"45岁\","
            + "\"imgno\":\"IMG20261208001\",\"accno\":\"EXAM20261208001\","
            + "\"room\":\"US-02\",\"device\":\"A60\",\"applydoc\":\"内科 李医生\","
            + "\"examitem\":\"腹部常规（肝胆胰脾肾）\"},"
            + "\"content\":{\"sections\":[{\"name\":\"心腔\",\"measures\":["
            + "{\"name\":\"LAD\",\"unit\":\"mm\",\"value\":\"41\",\"normal\":\"23-35\",\"overRange\":true},"
            + "{\"name\":\"RAD\",\"unit\":\"mm\",\"value\":\"18\",\"normal\":\"12-24\"},"
            + "{\"name\":\"IVS\",\"unit\":\"mm\",\"value\":\"9\",\"normal\":\"7-11\"},"
            + "{\"name\":\"LVPW\",\"unit\":\"mm\",\"value\":\"9\",\"normal\":\"7-11\"},"
            + "{\"name\":\"EF\",\"unit\":\"%\",\"value\":\"62\",\"normal\":\"50-70\"}]}],"
            + "\"findings\":\"肝形态大小正常，实质回声均匀，胆壁光滑，腔内未见明确结石回声；"
            + "胰脾形态大小未见明显异常。双肾形态大小正常，皮髓质分界清晰，集合系统未见分离。\","
            + "\"impression\":\"1. 肝胆胰脾肾未见明显异常；2. 门静脉主干内径增宽，建议随访。\"},"
            + "\"images\":[{\"url\":\"a.png\"},{\"url\":\"b.png\"},{\"url\":\"c.png\"},"
            + "{\"url\":\"d.png\"},{\"url\":\"e.png\"},{\"url\":\"f.png\"}],"
            + "\"signing\":{\"reportDoctor\":\"王医生\",\"recordDoctor\":\"王医生\","
            + "\"reportTime\":\"2026-12-08 10:30\"},"
            + "\"critical\":\"危急值：门静脉主干内径 16mm\",\"printTime\":\"11:00\"}";

    @BeforeAll
    static void bootNashorn() throws Exception {
        engine = new ScriptEngineManager().getEngineByName("nashorn");
        assertNotNull(engine, "the JDK 11 Nashorn engine must be available");
        engine.eval(classpathText("/print-template/print-renderer.js"));
    }

    @Test
    void imageGridWrapsByFoursAndNumbersInSequence() throws Exception {
        JsonNode blocks = blocks(CFG, REPORT, 0);
        int imgBlocks = 0;
        JsonNode row1 = null;
        JsonNode row2 = null;
        for (JsonNode b : blocks) {
            if ("imgs".equals(b.path("kind").asText())) {
                imgBlocks++;
                if (imgBlocks == 1) { row1 = b; }
                if (imgBlocks == 2) { row2 = b; }
            }
        }
        assertEquals(2, imgBlocks, "6 images wrap into a 4-row and a 2-row");
        assertEquals(4, row1.path("images").asInt(-1), "row 1 holds images 1-4");
        assertEquals(2, row2.path("images").asInt(-1), "row 2 holds images 5-6");
        assertTrue(row1.path("html").asText().contains("图 1")
                && row1.path("html").asText().contains("图 4"), "row 1 numbers 1..4");
        assertTrue(row2.path("html").asText().contains("图 5")
                && row2.path("html").asText().contains("图 6"), "row 2 numbers 5..6");
    }

    @Test
    void singleImageRendersCenteredAtTheConfiguredWidth() throws Exception {
        String report = REPORT.replace("\"images\":[{\"url\":\"a.png\"},{\"url\":\"b.png\"},"
                        + "{\"url\":\"c.png\"},{\"url\":\"d.png\"},{\"url\":\"e.png\"},"
                        + "{\"url\":\"f.png\"}]",
                "\"images\":[{\"url\":\"a.png\"}]");
        JsonNode blocks = blocks(CFG, report, 0);
        JsonNode imgBlock = null;
        for (JsonNode b : blocks) {
            if ("imgs".equals(b.path("kind").asText())) { imgBlock = b; }
        }
        assertNotNull(imgBlock, "one image -> one grid row");
        String html = imgBlock.path("html").asText();
        assertTrue(html.contains("width:60%;flex:0 0 auto;"),
                "the single image rides the configured single-image width");
        assertTrue(html.contains("justify-content:center"),
                "the grid block centers (the template default)");
    }

    @Test
    void measureGroupsPairEntriesWithTheFixedColumnOrder() throws Exception {
        JsonNode blocks = blocks(CFG, REPORT, 0);
        JsonNode measure = null;
        for (JsonNode b : blocks) {
            if ("measure".equals(b.path("kind").asText())) { measure = b; }
        }
        assertNotNull(measure, "the fixture's one section must render its table");
        String html = measure.path("html").asText();
        int groupHeads = count(html,
                "<th>名称</th><th>测量值</th><th>参考范围</th><th>单位</th>");
        assertEquals(2, groupHeads, "groups 2 -> two side-by-side column groups");
        assertEquals(4, count(html, "</tr>"), "1 head + 3 body rows (2+2+1 measures)");
        assertTrue(html.contains("class=\"pp-red\""), "the over-range value prints red");
        assertEquals(1, count(html, "<td></td><td></td><td></td><td></td>"),
                "the trailing group slot pads blank");
        assertTrue(html.indexOf("名称") < html.indexOf("测量值")
                && html.indexOf("测量值") < html.indexOf("参考范围")
                && html.indexOf("参考范围") < html.indexOf("单位"),
                "column order is name, value, range, unit - the unit LAST");
    }

    @Test
    void stripFlowOmitsHiddenFieldsAndBreaksRows() throws Exception {
        JsonNode blocks = blocks(CFG, REPORT, 0);
        JsonNode strip = null;
        for (JsonNode b : blocks) {
            if ("strip".equals(b.path("kind").asText())) { strip = b; }
        }
        assertNotNull(strip, "the strip renders");
        String html = strip.path("html").asText();
        assertFalse(html.contains("临床诊断"),
                "the hidden field never renders (spec scenario)");
        assertEquals(3, count(html, "pp-strip-row"),
                "breaks split the flow into three strip lines");
        assertTrue(html.contains("<strong>姓名：</strong>张三"), "bold labels (RCP idiom)");
        assertTrue(html.contains("<strong>性别：</strong>男　<strong>年龄：</strong>45岁"),
                "性别+年龄 ride ONE merged unit");
    }

    @Test
    void paginationModelsThreeLayersWithTheCondensedContinuation() throws Exception {
        JsonNode model = model(CFG, REPORT, 600);
        assertEquals(2, model.path("pageCount").asInt(-1),
                "the fixture's blocks pack into two pages under a 600px budget");
        JsonNode p1 = model.path("pages").get(0);
        JsonNode p2 = model.path("pages").get(1);
        assertEquals("first", p1.path("headerKind").asText());
        assertEquals("condensed", p2.path("headerKind").asText());
        assertTrue(p1.path("headerHtml").asText().contains("超声检查报告单"),
                "page 1 carries the full header");
        String condensed = p2.path("headerHtml").asText();
        for (String field : new String[] {"姓名", "性别", "年龄", "影像号", "检查号"}) {
            assertTrue(condensed.contains("<strong>" + field + "：</strong>"),
                    "the condensed line carries the fixed five labeled fields: " + field);
        }
        assertFalse(condensed.contains("pp-strip"), "no repeated patient strip");
        for (JsonNode page : model.path("pages")) {
            assertTrue(page.path("signHtml").asText().contains("报告医师")
                            && page.path("signHtml").asText().contains("报告时间"),
                    "the signature pendant repeats on EVERY page");
            assertTrue(page.path("footerHtml").asText().contains("打印时间 11:00"),
                    "print time sits in the left footer segment");
            assertTrue(page.path("footerHtml").asText().contains("本报告仅作临床参考"),
                    "the note sits in the right footer segment");
        }
        assertTrue(p1.path("footerHtml").asText().contains("第 1 页 / 共 2 页")
                && p2.path("footerHtml").asText().contains("第 2 页 / 共 2 页"),
                "page numbers reflect reality");
        assertTrue(p1.path("bodyHtml").asText().contains("pp-strip")
                && p1.path("bodyHtml").asText().indexOf("pp-imgs") < p1.path("bodyHtml")
                        .asText().indexOf("pp-tb"),
                "page 1 body follows the skeleton order (strip → images → measure)");
        assertTrue(p2.path("bodyHtml").asText().contains("影像学所见：")
                && p2.path("bodyHtml").asText().contains("影像学意见：")
                && p2.path("bodyHtml").asText().contains("pp-crit"),
                "page 2 carries the prose + critical mark");
    }

    @Test
    void longProseSplitsMidParagraphWithoutClipping() throws Exception {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < 200; i++) {
            text.append("肝脏实质回声均匀，未见明确占位性病变。");
        }
        String report = REPORT.replaceFirst("\"findings\":\"[^\"]*\"",
                "\"findings\":\"" + text + "\"");
        JsonNode blocks = blocks(CFG, report, 300);
        int findingBlocks = 0;
        for (JsonNode b : blocks) {
            if ("finding".equals(b.path("kind").asText())) {
                findingBlocks++;
                assertTrue(b.path("est").asLong(0) <= 300,
                        "each split chunk fits the budget (nothing clips)");
            }
        }
        assertTrue(findingBlocks > 1, "a page-long paragraph splits across pages");
    }

    @Test
    void disabledSectionsRenderNothing() throws Exception {
        String cfg = CFG.replace(
                "\"sections\":{\"strip\":true,\"imgs\":true,\"measure\":true,"
                        + "\"finding\":true,\"impression\":true,\"crit\":true,\"sign\":true,"
                        + "\"condensed\":true}",
                "\"sections\":{\"strip\":false,\"imgs\":false,\"measure\":true,"
                        + "\"finding\":true,\"impression\":false,\"crit\":false,"
                        + "\"sign\":false,\"condensed\":false}");
        JsonNode blocks = blocks(cfg, REPORT, 0);
        for (JsonNode b : blocks) {
            String kind = b.path("kind").asText();
            assertTrue("measure".equals(kind) || "finding".equals(kind),
                    "disabled sections never emit blocks, saw: " + kind);
        }
    }

    // ===================== helpers =====================

    private JsonNode blocks(String cfgJson, String reportJson, int budget) throws Exception {
        String out = (String) engine.eval("JSON.stringify(PrintRenderer.buildBlocks("
                + "PrintRenderer.effCfg((" + cfgJson + ")), (" + reportJson + "), "
                + budget + "))");
        return JSON.readTree(out);
    }

    private JsonNode model(String cfgJson, String reportJson, int budget) throws Exception {
        String out = (String) engine.eval("JSON.stringify(PrintRenderer.renderModel(("
                + cfgJson + "), (" + reportJson + "), " + budget + "))");
        return JSON.readTree(out);
    }

    private static int count(String html, String needle) {
        int n = 0;
        for (int i = html.indexOf(needle); i >= 0; i = html.indexOf(needle, i + 1)) {
            n++;
        }
        return n;
    }

    private static String classpathText(String path) {
        try {
            return new String(new ClassPathResource(path).getInputStream().readAllBytes(),
                    StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(path + " must stay on the classpath", e);
        }
    }
}
