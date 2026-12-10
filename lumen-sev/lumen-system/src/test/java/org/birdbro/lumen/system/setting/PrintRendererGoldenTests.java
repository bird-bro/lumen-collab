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
            + "{\"name\":\"LAD\",\"unit\":\"mm\",\"value\":\"41\",\"normal\":\"23-35\","
            + "\"overRange\":true,\"direction\":\"high\"},"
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
    void imageGridWrapsByFours() throws Exception {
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
        // the image cells carry NO 图N counter (user ruling 2026-12-09)
        assertFalse(row1.path("html").asText().contains("class=\"no\""), "no figure counter");
        // V65 ruling: EVERY image rides ONE uniform size - the 60% width caps at
        // the 4-up row share (25%), the short last row keeps the SAME cell width
        // (no row-width division blowup)
        assertTrue(row1.path("html").asText().contains("width:25%")
                        && row2.path("html").asText().contains("width:25%"),
                "the 2-image last row keeps the SAME uniform width as the 4-up row");
    }

    @Test
    void singleImageRendersCenteredAtTheConfiguredWidth() throws Exception {
        String report = REPORT.replace("\"images\":[{\"url\":\"a.png\"},{\"url\":\"b.png\"},"
                        + "{\"url\":\"c.png\"},{\"url\":\"d.png\"},{\"url\":\"e.png\"},"
                        + "{\"url\":\"f.png\"}]",
                "\"images\":[{\"url\":\"a.png\"}]");
        String cfg = CFG.replace("\"image\":{\"singleWidthPct\":60,\"align\":\"center\"}",
                "\"image\":{\"singleWidthPct\":60,\"perRow\":1,\"align\":\"center\"}");
        JsonNode blocks = blocks(cfg, report, 0);
        JsonNode imgBlock = null;
        for (JsonNode b : blocks) {
            if ("imgs".equals(b.path("kind").asText())) { imgBlock = b; }
        }
        assertNotNull(imgBlock, "one image -> one grid row");
        String html = imgBlock.path("html").asText();
        assertTrue(html.contains("width:60%;flex:0 1 auto;"),
                "perRow 1 rides the configured width uncapped");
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
                "<th>名称</th><th class=\"c\">测量值</th><th class=\"c\">参考范围</th>"
                        + "<th class=\"c\">单位</th>");
        assertEquals(2, groupHeads, "groups 2 -> two side-by-side column groups");
        assertEquals(4, count(html, "</tr>"), "1 head + 3 body rows (2+2+1 measures)");
        assertTrue(html.contains("class=\"c pp-red\""), "the over-range value prints red");
        assertTrue(html.contains("41 ↑"), "the over-max value carries the ↑ arrow");
        // the verdict color follows the direction (2026-12-09 ask): over-LOW prints blue
        String lowReport = REPORT.replace(
                "{\"name\":\"RAD\",\"unit\":\"mm\",\"value\":\"18\",\"normal\":\"12-24\"}",
                "{\"name\":\"RAD\",\"unit\":\"mm\",\"value\":\"8\",\"normal\":\"12-24\","
                        + "\"overRange\":true,\"direction\":\"low\"}");
        JsonNode lowMeasure = null;
        for (JsonNode b : blocks(CFG, lowReport, 0)) {
            if ("measure".equals(b.path("kind").asText())) { lowMeasure = b; }
        }
        assertNotNull(lowMeasure, "the low-case measure table renders");
        String lowHtml = lowMeasure.path("html").asText();
        assertTrue(lowHtml.contains("class=\"c pp-blue\""), "the below-min value prints blue");
        assertTrue(lowHtml.contains("8 ↓"), "the below-min value carries the ↓ arrow");
        assertTrue(lowHtml.contains("class=\"c pp-red\"") && lowHtml.contains("41 ↑"),
                "the over-max value still prints red beside the low case");
        assertEquals(1, count(html, "<td></td><td></td><td></td><td></td>"),
                "the trailing group slot pads blank");
        assertTrue(html.indexOf("名称") < html.indexOf("测量值")
                && html.indexOf("测量值") < html.indexOf("参考范围")
                && html.indexOf("参考范围") < html.indexOf("单位"),
                "column order is name, value, range, unit - the unit LAST");
    }

    @Test
    void stripRendersCardnoAndJoinsAdmissionBedParts() throws Exception {
        String cfg = CFG.replace("{\"key\":\"examitem\",\"show\":true}]},",
                "{\"key\":\"examitem\",\"show\":true},{\"key\":\"cardno\",\"show\":true},"
                        + "{\"key\":\"admissionBed\",\"show\":true}]},");
        String report = REPORT.replace("\"examitem\":\"腹部常规（肝胆胰脾肾）\"},",
                "\"examitem\":\"腹部常规（肝胆胰脾肾）\",\"cardno\":\"CK20260001\","
                        + "\"admissionNumber\":\"ZY20260012\",\"bedNumber\":\"床3\"},");
        JsonNode strip = null;
        for (JsonNode b : blocks(cfg, report, 0)) {
            if ("strip".equals(b.path("kind").asText())) { strip = b; }
        }
        assertNotNull(strip, "the strip renders");
        String html = strip.path("html").asText();
        assertTrue(html.contains("<strong>就诊卡号：</strong>CK20260001"), "cardno rides the generic ps[key] path");
        assertTrue(html.contains("<strong>住院号：</strong>ZY20260012　<strong>床号：</strong>床3"),
                "住院号+床号 ride the genderAge two-segment face (own labels, 全角 join)");
        String sparse = REPORT.replace("\"examitem\":\"腹部常规（肝胆胰脾肾）\"},",
                "\"examitem\":\"腹部常规（肝胆胰脾肾）\",\"cardno\":\"CK20260001\","
                        + "\"admissionNumber\":\"ZY20260012\"},");
        JsonNode strip2 = null;
        for (JsonNode b : blocks(cfg, sparse, 0)) {
            if ("strip".equals(b.path("kind").asText())) { strip2 = b; }
        }
        assertNotNull(strip2, "the sparse strip renders");
        String html2 = strip2.path("html").asText();
        assertTrue(html2.contains("<strong>住院号：</strong>ZY20260012"), "a lone part renders");
        assertFalse(html2.contains("床3"), "a lone part renders without the bed value");
    }

    @Test
    void stripZonesCarryTheirOwnKnobs() throws Exception {
        // the zone knob set (2026-12-09 ask): the head/tail lines ride their OWN
        // font size + alignment; absent knobs inherit the grid's 14px + the
        // built-in two-end head spread
        JsonNode base = null;
        for (JsonNode b : blocks(CFG, REPORT, 0)) {
            if ("strip".equals(b.path("kind").asText())) { base = b; }
        }
        assertNotNull(base, "the base strip renders");
        String baseHtml = base.path("html").asText();
        assertTrue(baseHtml.contains("pp-strip-head\" style=\"font-size:14px;justify-content:space-between"),
                "absent zone knobs inherit the grid size + the two-end spread");
        String zoned = CFG.replace("\"strip\":{\"fontSize\":14,\"align\":\"left\",\"fields\":[",
                "\"strip\":{\"fontSize\":14,\"align\":\"left\",\"headFontSize\":16,"
                        + "\"headAlign\":\"center\",\"tailFontSize\":12,\"tailAlign\":\"center\",\"fields\":[");
        JsonNode strip = null;
        for (JsonNode b : blocks(zoned, REPORT, 0)) {
            if ("strip".equals(b.path("kind").asText())) { strip = b; }
        }
        assertNotNull(strip, "the zoned strip renders");
        String html = strip.path("html").asText();
        assertTrue(html.contains("pp-strip-head\" style=\"font-size:16px;justify-content:center"),
                "the head zone rides its OWN size + alignment");
        assertTrue(html.contains("pp-strip-tail\" style=\"font-size:12px;text-align:center"),
                "the tail zone rides its OWN size + alignment");
        // the HEAD zone's switch OFF removes the head line only - grid + tail stay
        String headOff = zoned.replace("\"sections\":{\"strip\":true,",
                "\"sections\":{\"stripHead\":false,\"strip\":true,");
        JsonNode stripOff = null;
        for (JsonNode b : blocks(headOff, REPORT, 0)) {
            if ("strip".equals(b.path("kind").asText())) { stripOff = b; }
        }
        assertNotNull(stripOff, "the strip renders with the head zone off");
        String htmlOff = stripOff.path("html").asText();
        assertFalse(htmlOff.contains("pp-strip-head"), "the off head zone renders nothing");
        assertTrue(htmlOff.contains("pp-strip-tail"), "the tail zone stays");
    }

    @Test
    void stripZoneColumnsWrapTheZoneLines() throws Exception {
        // the zone 排列 knob (2026-12-09 ask): a zone wraps its valued fields by
        // its OWN column count - one field per tail line here, the drag order kept
        String cfg = CFG.replace("\"strip\":{\"fontSize\":14,\"align\":\"left\",\"fields\":[",
                "\"strip\":{\"fontSize\":14,\"align\":\"left\","
                        + "\"tailFields\":[{\"key\":\"examitem\",\"show\":true},"
                        + "{\"key\":\"applydoc\",\"show\":true}],\"tailColumns\":1,\"fields\":[");
        JsonNode strip = null;
        for (JsonNode b : blocks(cfg, REPORT, 0)) {
            if ("strip".equals(b.path("kind").asText())) { strip = b; }
        }
        assertNotNull(strip, "the strip renders");
        String html = strip.path("html").asText();
        assertEquals(2, html.split("class=\"pp-strip-tail\"", -1).length - 1,
                "tailColumns 1 wraps the two valued fields into two lines");
        assertTrue(html.indexOf("检查项目") < html.indexOf("申请医生"), "the tail line order kept");
    }

    @Test
    void stripFieldWidthsRenderAsTheFlexGrid() throws Exception {
        String cfg = CFG.replace("{\"key\":\"name\",\"show\":true}",
                "{\"key\":\"name\",\"show\":true,\"width\":33}");
        JsonNode blocks = blocks(cfg, REPORT, 0);
        JsonNode strip = null;
        for (JsonNode b : blocks) {
            if ("strip".equals(b.path("kind").asText())) { strip = b; }
        }
        assertNotNull(strip, "the strip renders");
        String html = strip.path("html").asText();
        assertTrue(html.contains("pp-strip-flex"),
                "a width-carrying segment renders as the flex grid");
        assertTrue(html.contains("width:33%;flex:0 0 auto;"),
                "the field rides its configured % share");
        assertTrue(html.contains("flex:1 1 0;"),
                "unwidened cells take the ZERO-basis equal share (content never bends it - rows align)");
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
        assertEquals(2, count(html, "pp-strip-row"),
                "the grid packs 3-per-row (申请科室/检查号 ride the head line, 检查项目 the tail)");
        assertTrue(html.contains("<strong>姓名：</strong>张三"), "bold labels (RCP idiom)");
        assertTrue(html.contains("<strong>性别：</strong>男　<strong>年龄：</strong>45岁"),
                "性别+年龄 ride ONE merged unit");
    }

    @Test
    void showFalseFieldEntriesDropTheFieldFromTheStrip() throws Exception {
        String cfg = CFG.replace(
                "{\"key\":\"device\",\"show\":true}",
                "{\"key\":\"device\",\"show\":false}");
        JsonNode blocks = blocks(cfg, REPORT, 0);
        JsonNode strip = null;
        for (JsonNode b : blocks) {
            if ("strip".equals(b.path("kind").asText())) { strip = b; }
        }
        assertNotNull(strip, "the strip renders");
        String html = strip.path("html").asText();
        assertFalse(html.contains("设备"),
                "show:false drops the field (the configurator's mini switch must bite)");
        assertTrue(html.contains("<strong>检查室：</strong>US-02"),
                "sibling fields still render");
        assertEquals(2, count(html, "pp-strip-row"),
                "a dropped field never shifts the grid layout");
    }

    @Test
    void headerCarriesLogoAndTheQrCaption() throws Exception {
        String cfg = CFG.replace(
                "\"header\":{\"title\":\"超声检查报告单\",\"titleAlign\":\"center\","
                        + "\"hospitalName\":\"XX 医院\",\"qr\":true}",
                "\"header\":{\"title\":\"超声检查报告单\",\"titleAlign\":\"center\","
                        + "\"hospitalName\":\"XX 医院\",\"qr\":true,"
                        + "\"logo\":\"data:image/png;base64,ABC=\","
                        + "\"qrNote\":\"扫码查看报告\",\"qrNoteFontSize\":10}");
        JsonNode model = model(cfg, REPORT, 600);
        String header = model.path("pages").get(0).path("headerHtml").asText();
        assertTrue(header.contains("class=\"pp-logo\" src=\"data:image/png;base64,ABC=\""),
                "the logo rides the header's left slot");
        assertTrue(header.indexOf("pp-logo") < header.indexOf("pp-title"),
                "the logo sits BEFORE the title block");
        assertTrue(header.contains("<div class=\"pp-qr-note\" style=\"font-size:10px\">扫码查看报告</div>"),
                "the QR caption rides under the box at the configured size");
        // the plain fixture header carries neither (empty = absent)
        JsonNode plain = model(CFG, REPORT, 600);
        String plainHeader = plain.path("pages").get(0).path("headerHtml").asText();
        assertFalse(plainHeader.contains("pp-logo"), "no logo slot without a configured logo");
        assertFalse(plainHeader.contains("pp-qr-note"), "no caption without a configured note");
    }

    @Test
    void impressionSketchRendersTwoColumnOnlyWhenEnabledAndPresent() throws Exception {
        String sketchCfg = CFG.replace("\"condensed\":true}", "\"condensed\":true,\"sketch\":true}")
                .replace("\"measure\":{\"groupCount\":2}",
                        "\"measure\":{\"groupCount\":2},\"sketch\":{\"width\":35}");
        String sketchReport = REPORT.replace("\"images\":[",
                "\"sketch\":{\"dataUri\":\"data:image/png;base64,AAA\"},\"images\":[");
        JsonNode imp = null;
        for (JsonNode b : blocks(sketchCfg, sketchReport, 0)) {
            if ("impression".equals(b.path("kind").asText())) { imp = b; }
        }
        assertNotNull(imp, "enabled switch + payload sketch render the 2-col impression");
        String html = imp.path("html").asText();
        assertTrue(html.contains("pp-imp-flex") && html.contains("pp-imp-prose")
                        && html.contains("pp-sketch"),
                "prose left + sketch right ride ONE whole flex block");
        assertTrue(html.contains("width:35%"), "the sketch column rides its width knob");
        assertTrue(html.contains("影像学意见："), "the prose column keeps the section label");

        JsonNode plain = null;
        for (JsonNode b : blocks(sketchCfg, REPORT, 0)) {
            if ("impression".equals(b.path("kind").asText())) { plain = b; }
        }
        assertNotNull(plain, "the impression still renders without a payload sketch");
        assertTrue(plain.path("html").asText().contains("pp-body-txt"),
                "no payload sketch falls back to the line-level prose blocks");
        assertFalse(plain.path("html").asText().contains("pp-imp-flex"),
                "no payload sketch never rides the two-column flex face");

        String offCfg = CFG.replace("\"condensed\":true}", "\"condensed\":true,\"sketch\":false}");
        JsonNode off = null;
        for (JsonNode b : blocks(offCfg, sketchReport, 0)) {
            if ("impression".equals(b.path("kind").asText())) { off = b; }
        }
        assertNotNull(off, "the impression renders with the sketch section off");
        assertFalse(off.path("html").asText().contains("pp-sketch"),
                "the sketch section off ignores the payload sketch");
    }

    @Test
    void referenceHeaderLabelsFooterRender() throws Exception {
        // the reference-report ruling (user 2026-12-09): institution ABOVE the title
        // at a configurable size, custom section labels, the footer's second line
        // and the finding min-height
        String cfg = CFG
                .replace("\"hospitalName\":\"XX 医院\"", "\"hospitalName\":\"XX 医院\",\"hospitalFontSize\":18")
                .replace("\"condensed\":true}", "\"condensed\":true,\"findingLabel\":\"检查所见\",\"impressionLabel\":\"检查结论\"}")
                .replace("\"footer\":{\"note\":\"本报告仅作临床参考\"}",
                        "\"footer\":{\"note\":\"本报告仅作临床参考\",\"note2\":\"技术支持：XX\"}")
                .replace("\"impressionAlign\":\"left\"}", "\"impressionAlign\":\"left\",\"findingMinHeight\":300}");
        JsonNode model = model(cfg, REPORT, 600);
        String header = model.path("pages").get(0).path("headerHtml").asText();
        assertTrue(header.indexOf("pp-hosp") < header.indexOf("pp-title"),
                "the institution name stacks ABOVE the report title");
        assertTrue(header.contains("font-size:18px"), "the institution name rides its size knob");
        String body = model.path("pages").get(0).path("bodyHtml").asText();
        assertTrue(body.contains("<b>检查所见：</b>"),
                "the finding label rides the config");
        StringBuilder allBody = new StringBuilder();
        for (JsonNode page : model.path("pages")) {
            allBody.append(page.path("bodyHtml").asText());
        }
        assertTrue(allBody.toString().contains("<b>检查结论：</b>"),
                "the impression label rides the config (it packs to a later page "
                        + "with the min-height raised; defaults intact otherwise)");
        assertTrue(body.contains("min-height:300px"), "the finding block carries its min-height");
        String footer = model.path("pages").get(0).path("footerHtml").asText();
        assertTrue(footer.contains("pp-foot-line") && footer.contains("技术支持：XX"),
                "the footer's second line rides under the footer row");
    }

    @Test
    void signatureImageRidesBesideTheDoctorName() throws Exception {
        String report = REPORT.replace(
                "\"signing\":{\"reportDoctor\":\"王医生\",\"recordDoctor\":\"王医生\","
                        + "\"reportTime\":\"2026-12-08 10:30\"}",
                "\"signing\":{\"reportDoctor\":\"王医生\",\"reportDoctorSig\":\"/file/sign/wang.png\","
                        + "\"recordDoctor\":\"王医生\",\"reportTime\":\"2026-12-08 10:30\"}");
        JsonNode model = model(CFG, report, 600);
        String sign = model.path("pages").get(0).path("signHtml").asText();
        assertTrue(sign.contains("class=\"pp-sign-img\" src=\"/file/sign/wang.png\""),
                "the signature image rides the sign strip");
        assertTrue(sign.contains("报告医生：王医生"),
                "the doctor's name text rides beside the signature image (2026-12-09 ask)");
        // the plain fixture keeps the name text (no signature key)
        JsonNode plain = model(CFG, REPORT, 600);
        assertTrue(plain.path("pages").get(0).path("signHtml").asText()
                        .contains("报告医生：王医生"),
                "no signature key renders the plain name");
    }

    @Test
    void paginationModelsThreeLayersWithTheCondensedContinuation() throws Exception {
        // the uniform image grid (V65) packs the fixture's images+measure onto
        // page 1 - the findings lengthen so the prose+critical mark stay on page 2
        StringBuilder findings = new StringBuilder();
        for (int i = 0; i < 14; i++) {
            findings.append("肝脏实质回声均匀，未见明确占位性病变。");
        }
        String report = REPORT.replaceFirst("\"findings\":\"[^\"]*\"",
                "\"findings\":\"" + findings + "\"");
        JsonNode model = model(CFG, report, 600);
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
        assertTrue(condensed.contains("性别：</strong>男　<strong>年龄："),
                "性别+年龄 ride ONE merged unit like the first page's genderAge field");
        assertTrue(condensed.contains("pp-hosp-line"),
                "the continuation keeps the same institution line as the first page");
        assertFalse(condensed.contains("pp-strip"), "no repeated patient strip");
        for (JsonNode page : model.path("pages")) {
            assertTrue(page.path("signHtml").asText().contains("报告医生")
                            && page.path("signHtml").asText().contains("报告时间"),
                    "the signature pendant repeats on EVERY page");
            assertTrue(page.path("footerHtml").asText().contains("打印时间 11:00"),
                    "print time sits in the right footer segment (note rides left)");
            assertTrue(page.path("footerHtml").asText().contains("本报告仅作临床参考"),
                    "the note sits in the left footer segment");
        }
        assertTrue(p1.path("footerHtml").asText().contains("第 1 页 / 共 2 页")
                && p2.path("footerHtml").asText().contains("第 2 页 / 共 2 页"),
                "page numbers reflect reality");
        assertTrue(p1.path("bodyHtml").asText().contains("pp-strip")
                && p1.path("bodyHtml").asText().indexOf("pp-imgs") < p1.path("bodyHtml")
                        .asText().indexOf("pp-tb"),
                "page 1 body follows the skeleton order (strip → images → measure)");
        assertTrue(p1.path("bodyHtml").asText().contains("影像学所见："),
                "page 1 packs to the brim and starts the finding prose (line-level blocks)");
        assertTrue(p1.path("bodyHtml").asText().contains("pp-crit")
                        && p1.path("bodyHtml").asText().indexOf("pp-crit")
                        < p1.path("bodyHtml").asText().indexOf("影像学所见："),
                "the critical mark rides ABOVE the finding block");
        assertTrue(p2.path("bodyHtml").asText().contains("影像学意见："),
                "page 2 carries the impression");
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
    void stripRendersExamTimeFromTheAnchor() throws Exception {
        // 检查时间 joins the strip's fixed candidates (2026-12-09 ask); the payload
        // supplies it (the D7 anchor bookingTime else createTime) - the renderer
        // prints it through the generic field path
        String cfg = CFG.replace("{\"key\":\"examitem\",\"show\":true}]},",
                "{\"key\":\"examitem\",\"show\":true},{\"key\":\"examTime\",\"show\":true}]},");
        String report = REPORT.replace("\"examitem\":\"腹部常规（肝胆胰脾肾）\"},",
                "\"examitem\":\"腹部常规（肝胆胰脾肾）\",\"examTime\":\"2026-12-08 09:40:00\"},");
        JsonNode strip = null;
        for (JsonNode b : blocks(cfg, report, 0)) {
            if ("strip".equals(b.path("kind").asText())) { strip = b; }
        }
        assertNotNull(strip, "the strip renders");
        assertTrue(strip.path("html").asText().contains("<strong>检查时间：</strong>2026-12-08 09:40:00"),
                "检查时间 rides the generic strip field path");
    }

    @Test
    void signStripRendersTheSelectedFieldFlow() throws Exception {
        // the 签名条 field selection (2026-12-09 ask): the ordered candidate flow
        // replaces the fixed trio; a doctor cell rides the name AND the signature
        // image together; unknown keys drop out. The base config keeps the trio.
        JsonNode base = model(CFG, REPORT, 0).path("pages").get(0);
        String baseSign = base.path("signHtml").asText();
        assertTrue(baseSign.contains("报告医生：王医生") && baseSign.contains("记录医生：王医生")
                        && baseSign.contains("报告时间："),
                "the built-in trio renders when the config omits the sign flow");
        String cfg = CFG.replace("\"footer\":{",
                "\"sign\":{\"fields\":[{\"key\":\"auditDoctor\",\"show\":true},"
                        + "{\"key\":\"reportTime\",\"show\":true},"
                        + "{\"key\":\"nope\",\"show\":true},"
                        + "{\"key\":\"examTime\",\"show\":false},"
                        + "{\"key\":\"reportDoctor\",\"show\":true}]},\"footer\":{");
        String report = REPORT.replace("\"signing\":{\"reportDoctor\":\"王医生\"",
                "\"signing\":{\"reportDoctor\":\"王医生\",\"reportDoctorSig\":\"data:image/png;base64,AAA\","
                        + "\"auditDoctor\":\"赵医生\"");
        JsonNode page = model(cfg, report, 0).path("pages").get(0);
        String sign = page.path("signHtml").asText();
        assertTrue(sign.contains("审核医生：赵医生"), "the selected doctor renders");
        assertTrue(sign.contains("报告时间："), "the selected time renders");
        assertTrue(sign.contains("报告医生：王医生")
                        && sign.contains("<img class=\"pp-sign-img\" src=\"data:image/png;base64,AAA\""),
                "the doctor cell rides the name AND the signature image together");
        assertTrue(sign.indexOf("审核医生") < sign.indexOf("报告医生"),
                "the selection order is kept (auditDoctor was picked first)");
        assertFalse(sign.contains("记录医生"), "the unselected default drops");
        assertFalse(sign.contains("检查时间"), "a show:false entry never renders");
        assertFalse(sign.contains("nope"), "unknown keys never render");
    }

    @Test
    void condensedHeaderCarriesExamitemBySwitch() throws Exception {
        // the continuation line shows 检查项目 by default (2026-12-09 ask); the
        // switch-off drops the cell
        JsonNode p2 = model(CFG, REPORT, 0).path("pages").get(1);
        String header = p2.path("headerHtml").asText();
        assertTrue(header.contains("检查项目："),
                "the condensed header shows 检查项目 by default");
        assertTrue(header.indexOf("检查项目：") > header.indexOf("检查号：")
                        && header.contains("<div class=\"pp-cond-line\""),
                "检查项目 rides its OWN line box below the identity fields line");
        String off = CFG.replace("\"condensed\":true}",
                "\"condensed\":true,\"condensedExamitem\":false}");
        JsonNode p2off = model(off, REPORT, 0).path("pages").get(1);
        assertFalse(p2off.path("headerHtml").asText().contains("检查项目："),
                "the switch-off drops the condensed 检查项目 cell");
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
