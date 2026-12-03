package org.birdbro.lumen.system.setting;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Structured section-content proof (rep-template-structured-content batch 1; spec
 * deltas exam-setting "Structured Template Content" + "Report Template Columns",
 * rep-temp-content-v3 2026-12-03): the page round-trip of the V3 measurement
 * skeleton - content is a REAL jsonb object (version 3, sections carry name +
 * measures ONLY), and the finding/impression columns carry the request's prose pair
 * on EVERY template form (the D1 set-null exclusivity is retired - the write path
 * never nulls the pair on a structured row). The v2-shaped writes reject naming the
 * field: a version other than 3, a v2 {@code sections[].finding} key, and a v2
 * top-level {@code content.impression} key. The full-replace null conversion keeps
 * the pair while dropping the sections. Tree stays content-free. Timestamped
 * fixtures, hard-deleted afterwards (user ruling 2026-11-07 - the 「ut模板」 prefix
 * family is already sweep-registered).
 *
 * <p>Batch 2 closes the review carry-overs (M1/M3): the structured
 * update-to-page round-trip over the wrapper typeHandler-mapping write path and
 * the update-route rejections ride v3 too.</p>
 */
class RepTempContentApiTests extends SettingIntegrationTestBase {

    private static final String TEMP_URL = "/api/v1/setting/rep-temps";

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void structuredCreateKeepsContentVerbatimAndTheProsePair() throws Exception {
        long ts = System.currentTimeMillis();
        String token = fullPermToken();
        int folder = createTemp(token, "ut模板目录_分节_" + ts, null);
        // The v3 skeleton verbatim: one measures-bearing section + a bare section -
        // no prose keys anywhere (sections[].finding / content.impression are the
        // retired v2 keys, rejected on write); the pair rides the request columns.
        String content = "{\"version\":3,\"sections\":[{"
                + "\"name\":\"心脏\",\"measures\":["
                + "{\"code\":\"AO\",\"label\":\"主动脉根部内径\",\"unit\":\"mm\",\"normal\":{\"kind\":\"range\",\"min\":21,\"max\":37}},"
                + "{\"code\":\"LAD\",\"label\":\"冠状动脉左前降支\",\"unit\":null,\"normal\":null}]},"
                + "{\"name\":\"心包\",\"measures\":null}]}";
        int temp = createTempWithContent(token, "ut模板_分节_" + ts, folder,
                "分节行所见文本", "分节行意见文本", content);

        // The pair SURVIVES on the structured row (D1 retired): the columns keep the
        // request text and the content lands as a REAL jsonb object.
        Map<String, Object> stored = jdbcTemplate.queryForMap(
                "SELECT finding, impression, jsonb_typeof(content) AS content_type "
                        + "FROM system.rep_temp WHERE id = ?", temp);
        assertEquals("分节行所见文本", stored.get("finding"),
                "the structured row must keep the request finding (the pair is shared "
                        + "by every template form)");
        assertEquals("分节行意见文本", stored.get("impression"),
                "the structured row must keep the request impression");
        assertEquals("object", stored.get("content_type"),
                "content must land as a REAL jsonb object, not a quoted scalar");

        // The page payload round-trips the content object verbatim + the pair.
        JsonNode page = parse(exchangeJson(HttpMethod.GET,
                TEMP_URL + "/page?modality=CT&type=1&upId=" + folder, null, token));
        assertEquals(1, page.path("data").path("total").asLong(-1),
                "the fixture template must be the page's only row: " + page);
        JsonNode row = page.path("data").path("records").get(0);
        assertEquals("分节行所见文本", row.path("finding").asText(),
                "the page payload surfaces the structured row's prose finding");
        assertEquals("分节行意见文本", row.path("impression").asText(),
                "the page payload surfaces the structured row's prose impression");
        JsonNode round = row.path("content");
        assertEquals(3, round.path("version").asInt(-1), "version must round-trip");
        assertTrue(round.path("impression").isMissingNode(),
                "the retired top-level impression key must not round-trip");
        assertEquals(2, round.path("sections").size(), "both sections must round-trip");
        JsonNode heart = round.path("sections").get(0);
        assertEquals("心脏", heart.path("name").asText(), "section name must round-trip");
        assertTrue(heart.path("finding").isMissingNode(),
                "the retired section finding key must not round-trip");
        assertEquals(2, heart.path("measures").size(), "both measures must round-trip");
        assertEquals("AO", heart.path("measures").get(0).path("code").asText());
        assertEquals("主动脉根部内径", heart.path("measures").get(0).path("label").asText());
        assertEquals("mm", heart.path("measures").get(0).path("unit").asText());
        assertEquals("range", heart.path("measures").get(0).path("normal").path("kind").asText(),
                "the v2 union kind must round-trip");
        assertEquals(0, java.math.BigDecimal.valueOf(heart.path("measures").get(0)
                .path("normal").path("min").asDouble(-1))
                .compareTo(java.math.BigDecimal.valueOf(21)),
                "the range min must round-trip");
        assertEquals(0, java.math.BigDecimal.valueOf(heart.path("measures").get(0)
                .path("normal").path("max").asDouble(-1))
                .compareTo(java.math.BigDecimal.valueOf(37)),
                "the range max must round-trip");
        assertTrue(heart.path("measures").get(1).path("unit").isNull(),
                "a null measure unit must round-trip as null");
        assertTrue(heart.path("measures").get(1).path("normal").isNull(),
                "a null measure normal must round-trip as null");
        JsonNode bare = round.path("sections").get(1);
        assertEquals("心包", bare.path("name").asText(), "the bare section must round-trip");
        assertTrue(bare.path("measures").isNull(), "a null measures list stays null");

        // The tree must stay content-free even with a structured row in scope.
        JsonNode tree = parse(exchangeJson(HttpMethod.GET,
                TEMP_URL + "/tree?modality=CT&type=1", null, token));
        assertTrue(!tree.path("data").toString().contains("content"),
                "tree nodes must not carry the content object");

        hardDeleteTemp(temp);
        hardDeleteTemp(folder);
    }

    @Test
    void invalidContentIsRejectedNamingTheField() throws Exception {
        long ts = System.currentTimeMillis();
        String token = fullPermToken();
        int folder = createTemp(token, "ut模板目录_拒节_" + ts, null);

        // Blank section name (Bean Validation cascade into the section).
        ResponseEntity<String> blankName = exchangeJson(HttpMethod.POST, TEMP_URL,
                body(templateBody("ut模板_空节名_" + ts, folder,
                        "{\"version\":3,\"sections\":[{\"name\":\"  \",\"measures\":[]}]}")),
                token);
        assertEquals("A0400", parse(blankName).path("code").asText(),
                "a blank section name must reject: " + blankName);
        assertTrue(parse(blankName).path("msg").asText().contains("name"),
                "the rejection must name the field: " + blankName);

        // Measure code is OPTIONAL (rep-template-ux-polish 2026-11-20, user
        // ruling: the printed B-form never shows the 项目 code and the UI retired
        // the input — the field rides nullable for legacy rows and future stats
        // anchoring; label stays required).
        ResponseEntity<String> blankCode = exchangeJson(HttpMethod.POST, TEMP_URL,
                body(templateBody("ut模板_空码_" + ts, folder,
                        "{\"version\":3,\"sections\":[{\"name\":\"心脏\",\"measures\":["
                                + "{\"code\":\"\",\"label\":\"标签\"}]}]}")),
                token);
        assertEquals("200", parse(blankCode).path("code").asText(),
                "a blank measure code must be ACCEPTED (code is optional): " + blankCode);

        // A measure with NO code key at all is equally accepted.
        ResponseEntity<String> noCode = exchangeJson(HttpMethod.POST, TEMP_URL,
                body(templateBody("ut模板_无码_" + ts, folder,
                        "{\"version\":3,\"sections\":[{\"name\":\"心脏\",\"measures\":["
                                + "{\"label\":\"左房内径\",\"unit\":\"mm\",\"normal\":null}]}]}")),
                token);
        assertEquals("200", parse(noCode).path("code").asText(),
                "an absent measure code must be ACCEPTED: " + noCode);

        // Blank measure label.
        ResponseEntity<String> blankLabel = exchangeJson(HttpMethod.POST, TEMP_URL,
                body(templateBody("ut模板_空标_" + ts, folder,
                        "{\"version\":3,\"sections\":[{\"name\":\"心脏\",\"measures\":["
                                + "{\"code\":\"AO\",\"label\":\" \"}]}]}")),
                token);
        assertEquals("A0400", parse(blankLabel).path("code").asText(),
                "a blank measure label must reject: " + blankLabel);
        assertTrue(parse(blankLabel).path("msg").asText().contains("label"),
                "the rejection must name the field: " + blankLabel);

        // Empty sections array.
        ResponseEntity<String> noSections = exchangeJson(HttpMethod.POST, TEMP_URL,
                body(templateBody("ut模板_空节_" + ts, folder,
                        "{\"version\":3,\"sections\":[]}")),
                token);
        assertEquals("A0400", parse(noSections).path("code").asText(),
                "empty sections must reject: " + noSections);
        assertTrue(parse(noSections).path("msg").asText().contains("content.sections"),
                "the rejection must name the field: " + noSections);

        // A v2-shaped version (the migrated-away pin) - the service refuses it.
        ResponseEntity<String> v2Version = exchangeJson(HttpMethod.POST, TEMP_URL,
                body(templateBody("ut模板_旧版_" + ts, folder,
                        "{\"version\":2,\"sections\":[{\"name\":\"心脏\"}]}")),
                token);
        assertEquals("A0400", parse(v2Version).path("code").asText(),
                "a version other than 3 must reject: " + v2Version);
        assertTrue(parse(v2Version).path("msg").asText().contains("content.version"),
                "the rejection must name the field: " + v2Version);

        // The v2 section-finding key - rejected NAMING the field (never a silent
        // strip; the section prose home died with the v2 shape).
        ResponseEntity<String> sectionFinding = exchangeJson(HttpMethod.POST, TEMP_URL,
                body(templateBody("ut模板_节见_" + ts, folder,
                        "{\"version\":3,\"sections\":[{\"name\":\"心脏\","
                                + "\"finding\":\"节内所见文本\",\"measures\":[]}]}")),
                token);
        assertEquals("A0400", parse(sectionFinding).path("code").asText(),
                "a v2 sections[].finding key must reject: " + sectionFinding);
        assertTrue(parse(sectionFinding).path("msg").asText().contains("sections[].finding"),
                "the rejection must name the field: " + sectionFinding);

        // The v2 top-level impression key - rejected NAMING the field (the global
        // impression home moved to the impression COLUMN).
        ResponseEntity<String> globalImpression = exchangeJson(HttpMethod.POST, TEMP_URL,
                body(templateBody("ut模板_全议_" + ts, folder,
                        "{\"version\":3,\"sections\":[{\"name\":\"心脏\",\"measures\":[]}],"
                                + "\"impression\":\"全局意见文本\"}")),
                token);
        assertEquals("A0400", parse(globalImpression).path("code").asText(),
                "a v2 content.impression key must reject: " + globalImpression);
        assertTrue(parse(globalImpression).path("msg").asText().contains("content.impression"),
                "the rejection must name the field: " + globalImpression);

        // A directory node (flag=0) targeting content (D8).
        ResponseEntity<String> dirContent = exchangeJson(HttpMethod.POST, TEMP_URL,
                body("{\"type\":1,\"modality\":\"CT\",\"flag\":0,\"name\":\"ut模板目录_带节_"
                        + ts + "\",\"content\":{\"version\":3,"
                        + "\"sections\":[{\"name\":\"心脏\"}]}}"),
                token);
        assertEquals("A0400", parse(dirContent).path("code").asText(),
                "a directory node must not carry content (D8): " + dirContent);
        assertTrue(parse(dirContent).path("msg").asText().contains("content"),
                "the rejection must name the field: " + dirContent);

        hardDeleteTemp(folder);
    }

    @Test
    void nullContentUpdateConvertsStructuredToProseKeepingThePair() throws Exception {
        long ts = System.currentTimeMillis();
        String token = fullPermToken();
        int folder = createTemp(token, "ut模板目录_转散文_" + ts, null);
        int temp = createTempWithContent(token, "ut模板_转散文_" + ts, folder,
                "分节所见原文", "分节意见原文",
                "{\"version\":3,\"sections\":[{\"name\":\"心脏\",\"measures\":[]}]}");
        assertEquals("object", jdbcTemplate.queryForObject(
                "SELECT jsonb_typeof(content) FROM system.rep_temp WHERE id = ?",
                String.class, temp), "the fixture must start structured");

        // Full-replace with EXPLICIT null content: structured -> simple. The pair
        // SURVIVES the conversion (both forms share the columns - the request text
        // lands); the sections are dropped (destructive, spec-declared).
        ResponseEntity<String> updated = exchangeJson(HttpMethod.PUT,
                TEMP_URL + "/" + temp,
                body("{\"modality\":\"CT\",\"flag\":1,\"upId\":" + folder
                        + ",\"name\":\"ut模板_转散文改_" + ts + "\","
                        + "\"finding\":\"散文表现\",\"impression\":\"散文意见\","
                        + "\"content\":null}"),
                token);
        assertEquals("200", parse(updated).path("code").asText(),
                "the prose conversion update must succeed: " + updated);

        Map<String, Object> stored = jdbcTemplate.queryForMap(
                "SELECT finding, impression, jsonb_typeof(content) AS content_type "
                        + "FROM system.rep_temp WHERE id = ?", temp);
        assertEquals("散文表现", stored.get("finding"),
                "the pair must ride the conversion update (the columns carry the "
                        + "request text on BOTH forms)");
        assertEquals("散文意见", stored.get("impression"),
                "the pair must ride the conversion update");
        assertNull(stored.get("content_type"),
                "content must be NULL after the structured->simple conversion");

        JsonNode page = parse(exchangeJson(HttpMethod.GET,
                TEMP_URL + "/page?modality=CT&type=1&upId=" + folder, null, token));
        JsonNode row = page.path("data").path("records").get(0);
        assertTrue(row.path("content").isNull(),
                "a simple template's page payload carries content: null");
        assertEquals("散文表现", row.path("finding").asText(),
                "the converted row's page payload surfaces the kept pair");

        hardDeleteTemp(temp);
        hardDeleteTemp(folder);
    }

    @Test
    void structuredUpdateRewritesThePairAndRoundTripsThroughWrapperMapping() throws Exception {
        long ts = System.currentTimeMillis();
        String token = fullPermToken();
        int folder = createTemp(token, "ut模板目录_改节_" + ts, null);
        int temp = createTempWithContent(token, "ut模板_改节_" + ts, folder,
                "初版所见", "初版意见",
                "{\"version\":3,\"sections\":[{\"name\":\"心脏\",\"measures\":[]}]}");

        // M1: the update-with-content branch is the ONLY wrapper
        // typeHandler-mapping jsonb write route - it must land the NEW content as
        // a REAL jsonb object (a failed mapping resolution would silently
        // double-encode it into jsonb_typeof='string'), and the NEW pair text
        // replaces the stored columns (full-replace semantics, D1 retired).
        ResponseEntity<String> updated = exchangeJson(HttpMethod.PUT,
                TEMP_URL + "/" + temp,
                body(updateBody("ut模板_改节二_" + ts, folder, "改版所见", "改版意见",
                        "{\"version\":3,\"sections\":[{"
                                + "\"name\":\"胃\",\"measures\":["
                                + "{\"code\":\"ULO\",\"label\":\"溃疡面积\",\"unit\":\"mm2\","
                                + "\"normal\":null}]}]}")),
                token);
        assertEquals("200", parse(updated).path("code").asText(),
                "the structured update must succeed: " + updated);

        Map<String, Object> stored = jdbcTemplate.queryForMap(
                "SELECT finding, impression, jsonb_typeof(content) AS content_type "
                        + "FROM system.rep_temp WHERE id = ?", temp);
        assertEquals("改版所见", stored.get("finding"),
                "the update must rewrite the finding column from the request");
        assertEquals("改版意见", stored.get("impression"),
                "the update must rewrite the impression column from the request");
        assertEquals("object", stored.get("content_type"),
                "the wrapper-mapped update must store a REAL jsonb object, not a quoted scalar");

        // The page payload must carry the NEW content - the update really wrote.
        JsonNode page = parse(exchangeJson(HttpMethod.GET,
                TEMP_URL + "/page?modality=CT&type=1&upId=" + folder, null, token));
        assertEquals(1, page.path("data").path("total").asLong(-1),
                "the fixture template must be the page's only row: " + page);
        JsonNode row = page.path("data").path("records").get(0);
        assertEquals("改版所见", row.path("finding").asText(),
                "the page payload surfaces the rewritten pair");
        assertEquals("改版意见", row.path("impression").asText(),
                "the page payload surfaces the rewritten pair");
        JsonNode round = row.path("content");
        assertEquals(3, round.path("version").asInt(-1), "version must round-trip");
        assertTrue(round.path("impression").isMissingNode(),
                "the retired impression key must not round-trip");
        assertEquals(1, round.path("sections").size(), "the new section must round-trip");
        JsonNode stomach = round.path("sections").get(0);
        assertEquals("胃", stomach.path("name").asText(),
                "the NEW section name must round-trip");
        assertTrue(stomach.path("finding").isMissingNode(),
                "the retired section finding key must not round-trip");
        assertEquals(1, stomach.path("measures").size(), "the measure must round-trip");
        assertEquals("ULO", stomach.path("measures").get(0).path("code").asText());
        assertEquals("溃疡面积", stomach.path("measures").get(0).path("label").asText());
        assertEquals("mm2", stomach.path("measures").get(0).path("unit").asText());
        assertTrue(stomach.path("measures").get(0).path("normal").isNull(),
                "a null measure normal must round-trip as null");

        hardDeleteTemp(temp);
        hardDeleteTemp(folder);
    }

    @Test
    void updatePathRejectsInvalidContentNamingTheField() throws Exception {
        long ts = System.currentTimeMillis();
        String token = fullPermToken();
        int folder = createTemp(token, "ut模板目录_拒改_" + ts, null);
        int temp = createTempWithContent(token, "ut模板_拒改_" + ts, folder, null, null,
                "{\"version\":3,\"sections\":[{\"name\":\"心脏\",\"measures\":[]}]}");

        // Blank section name (Bean Validation cascade, PUT route).
        ResponseEntity<String> blankName = exchangeJson(HttpMethod.PUT,
                TEMP_URL + "/" + temp,
                body(updateBody("ut模板_拒改名_" + ts, folder, null, null,
                        "{\"version\":3,\"sections\":[{\"name\":\" \",\"measures\":[]}]}")),
                token);
        assertEquals("A0400", parse(blankName).path("code").asText(),
                "a blank section name must reject on update: " + blankName);
        assertTrue(parse(blankName).path("msg").asText().contains("name"),
                "the rejection must name the field: " + blankName);

        // Measure code is OPTIONAL on update too (rep-template-ux-polish
        // 2026-11-20): a blank code writes through; label stays required.
        ResponseEntity<String> blankCode = exchangeJson(HttpMethod.PUT,
                TEMP_URL + "/" + temp,
                body(updateBody("ut模板_拒改码_" + ts, folder, null, null,
                        "{\"version\":3,\"sections\":[{\"name\":\"心脏\",\"measures\":["
                                + "{\"code\":\"\",\"label\":\"标签\"}]}]}")),
                token);
        assertEquals("200", parse(blankCode).path("code").asText(),
                "a blank measure code must be ACCEPTED on update (code is optional): " + blankCode);

        // Blank measure label.
        ResponseEntity<String> blankLabel = exchangeJson(HttpMethod.PUT,
                TEMP_URL + "/" + temp,
                body(updateBody("ut模板_拒改标_" + ts, folder, null, null,
                        "{\"version\":3,\"sections\":[{\"name\":\"心脏\",\"measures\":["
                                + "{\"code\":\"AO\",\"label\":\" \"}]}]}")),
                token);
        assertEquals("A0400", parse(blankLabel).path("code").asText(),
                "a blank measure label must reject on update: " + blankLabel);
        assertTrue(parse(blankLabel).path("msg").asText().contains("label"),
                "the rejection must name the field: " + blankLabel);

        // A v2-shaped version (the migrated-away pin), PUT route.
        ResponseEntity<String> v2Version = exchangeJson(HttpMethod.PUT,
                TEMP_URL + "/" + temp,
                body(updateBody("ut模板_拒改版_" + ts, folder, null, null,
                        "{\"version\":2,\"sections\":[{\"name\":\"心脏\"}]}")),
                token);
        assertEquals("A0400", parse(v2Version).path("code").asText(),
                "a version other than 3 must reject on update: " + v2Version);
        assertTrue(parse(v2Version).path("msg").asText().contains("content.version"),
                "the rejection must name the field: " + v2Version);

        // The v2 section-finding key, PUT route - rejected naming the field.
        ResponseEntity<String> sectionFinding = exchangeJson(HttpMethod.PUT,
                TEMP_URL + "/" + temp,
                body(updateBody("ut模板_拒改节见_" + ts, folder, null, null,
                        "{\"version\":3,\"sections\":[{\"name\":\"心脏\","
                                + "\"finding\":\"节内所见\",\"measures\":[]}]}")),
                token);
        assertEquals("A0400", parse(sectionFinding).path("code").asText(),
                "a v2 sections[].finding key must reject on update: " + sectionFinding);
        assertTrue(parse(sectionFinding).path("msg").asText().contains("sections[].finding"),
                "the rejection must name the field: " + sectionFinding);

        // The v2 top-level impression key, PUT route - rejected naming the field.
        ResponseEntity<String> globalImpression = exchangeJson(HttpMethod.PUT,
                TEMP_URL + "/" + temp,
                body(updateBody("ut模板_拒改全议_" + ts, folder, null, null,
                        "{\"version\":3,\"sections\":[{\"name\":\"心脏\",\"measures\":[]}],"
                                + "\"impression\":\"全局意见\"}")),
                token);
        assertEquals("A0400", parse(globalImpression).path("code").asText(),
                "a v2 content.impression key must reject on update: " + globalImpression);
        assertTrue(parse(globalImpression).path("msg").asText().contains("content.impression"),
                "the rejection must name the field: " + globalImpression);

        // A directory node (flag=0) carrying content through update (D8, PUT route).
        ResponseEntity<String> dirContent = exchangeJson(HttpMethod.PUT,
                TEMP_URL + "/" + folder,
                body("{\"modality\":\"CT\",\"flag\":0,\"name\":\"ut模板目录_拒改节_"
                        + ts + "\",\"content\":{\"version\":3,"
                        + "\"sections\":[{\"name\":\"心脏\"}]}}"),
                token);
        assertEquals("A0400", parse(dirContent).path("code").asText(),
                "a directory node must not carry content on update (D8): " + dirContent);
        assertTrue(parse(dirContent).path("msg").asText().contains("content"),
                "the rejection must name the field: " + dirContent);

        hardDeleteTemp(temp);
        hardDeleteTemp(folder);
    }

    @Test
    void absentProseOnAStructuredRowStaysNull() throws Exception {
        // The pair rides the request columns verbatim: a structured create WITHOUT
        // finding/impression keeps both columns NULL (no data - no display).
        long ts = System.currentTimeMillis();
        String token = fullPermToken();
        int folder = createTemp(token, "ut模板目录_裸对_" + ts, null);
        int temp = createTempWithContent(token, "ut模板_裸对_" + ts, folder, null, null,
                "{\"version\":3,\"sections\":[{\"name\":\"食道\",\"measures\":[]}]}");

        Map<String, Object> stored = jdbcTemplate.queryForMap(
                "SELECT finding, impression FROM system.rep_temp WHERE id = ?", temp);
        assertNull(stored.get("finding"), "an absent request finding stays NULL");
        assertNull(stored.get("impression"), "an absent request impression stays NULL");

        hardDeleteTemp(temp);
        hardDeleteTemp(folder);
    }

    @Test
    void emptyMeasuresSectionRoundTripsAsArray() throws Exception {
        long ts = System.currentTimeMillis();
        String token = fullPermToken();
        int folder = createTemp(token, "ut模板目录_空测_" + ts, null);
        // 内镜节形态: an ENDO-style section whose measures list is an EMPTY ARRAY -
        // legal (delta edge), and it must round-trip as [], never collapse to null.
        int temp = createTempWithContent(token, "ut模板_空测_" + ts, folder, null, null,
                "{\"version\":3,\"sections\":[{\"name\":\"食道\",\"measures\":[]}]}");

        JsonNode page = parse(exchangeJson(HttpMethod.GET,
                TEMP_URL + "/page?modality=CT&type=1&upId=" + folder, null, token));
        assertEquals(1, page.path("data").path("total").asLong(-1),
                "the fixture template must be the page's only row: " + page);
        JsonNode measures = page.path("data").path("records").get(0).path("content")
                .path("sections").get(0).path("measures");
        assertTrue(measures.isArray(),
                "an empty measures array must round-trip as an ARRAY, not null: " + measures);
        assertEquals(0, measures.size(), "the measures array must stay empty");

        hardDeleteTemp(temp);
        hardDeleteTemp(folder);
    }

    // ===================== fixture + call helpers =====================

    private int createTemp(String token, String name, Integer upId) throws Exception {
        ResponseEntity<String> created = exchangeJson(HttpMethod.POST, TEMP_URL,
                body("{\"type\":1,\"modality\":\"CT\",\"flag\":0,\"name\":\"" + name + "\""
                        + (upId != null ? ",\"upId\":" + upId : "") + "}"), token);
        JsonNode createdBody = parse(created);
        assertEquals("200", createdBody.path("code").asText(),
                "the fixture folder must create cleanly: " + created);
        return createdBody.path("data").asInt(-1);
    }

    private int createTempWithContent(String token, String name, Integer upId,
            String finding, String impression, String content) throws Exception {
        ResponseEntity<String> created = exchangeJson(HttpMethod.POST, TEMP_URL,
                body("{\"type\":1,\"modality\":\"CT\",\"flag\":1,\"upId\":" + upId
                        + ",\"name\":\"" + name + "\""
                        + (finding != null ? ",\"finding\":\"" + finding + "\"" : "")
                        + (impression != null ? ",\"impression\":\"" + impression + "\"" : "")
                        + ",\"content\":" + content + "}"),
                token);
        JsonNode createdBody = parse(created);
        assertEquals("200", createdBody.path("code").asText(),
                "the fixture template must create cleanly: " + created);
        return createdBody.path("data").asInt(-1);
    }

    private String templateBody(String name, int upId, String content) {
        return "{\"type\":1,\"modality\":\"CT\",\"flag\":1,\"upId\":" + upId
                + ",\"name\":\"" + name + "\",\"content\":" + content + "}";
    }

    /** PUT body shape (TempUpdateRequest - no {@code type}; scope stays stored). */
    private String updateBody(String name, Integer upId, String finding,
            String impression, String content) {
        return "{\"modality\":\"CT\",\"flag\":1,\"name\":\"" + name + "\""
                + (upId != null ? ",\"upId\":" + upId : "")
                + (finding != null ? ",\"finding\":\"" + finding + "\"" : "")
                + (impression != null ? ",\"impression\":\"" + impression + "\"" : "")
                + ",\"content\":" + content + "}";
    }

    private void hardDeleteTemp(int id) {
        jdbcTemplate.update("DELETE FROM system.rep_temp WHERE id = ?", id);
    }

    private HttpEntity<String> body(String json) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return new HttpEntity<>(json, headers);
    }

    private ResponseEntity<String> exchangeJson(HttpMethod method, String url,
            HttpEntity<String> entity, String token) {
        HttpHeaders headers = new HttpHeaders();
        if (entity != null && entity.getHeaders() != null) {
            headers.addAll(entity.getHeaders());
        }
        headers.set(AUTH_HEADER, "Bearer " + token);
        return restTemplate.exchange(url, method,
                new HttpEntity<>(entity != null ? entity.getBody() : null, headers),
                String.class);
    }

    private JsonNode parse(ResponseEntity<String> response) throws Exception {
        assertNotNull(response.getBody(), "every call must carry an envelope body");
        return objectMapper.readTree(response.getBody());
    }
}
