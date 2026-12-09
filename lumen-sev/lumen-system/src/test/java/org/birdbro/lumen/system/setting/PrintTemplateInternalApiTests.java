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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The INTERNAL print-template reads proof (report-print-template batch 3): the
 * machine-facing setting family under {@code /api/v1/setting/print-templates
 * /internal/**} is X-Internal-Key guarded (the {@code AuthRepTempInternalApiTests}
 * idiom - NO JWT; the machine read carries no session identity), the resolve answers
 * the batch-1 chain verbatim through the HTTP face (repTempId → writing template →
 * directory → bound template; free-written null and dead ids fall to THE seeded
 * default) with the FULL config riding the wire, and the renderer read serves the
 * design-D1 self-contained asset raw. Console fixtures ride the {@code ut打印模板_}/
 * {@code ut模板_} sweep prefixes; timestamped, hard-deleted afterwards (user ruling
 * 2026-11-07).
 *
 * @author birdbro
 */
class PrintTemplateInternalApiTests extends SettingIntegrationTestBase {

    private static final String INTERNAL_RESOLVE_URL =
            "/api/v1/setting/print-templates/internal/resolve";
    private static final String INTERNAL_RENDERER_URL =
            "/api/v1/setting/print-templates/internal/renderer";
    private static final String URL = "/api/v1/setting/print-templates";

    /** The test key both sides agree on (application-test.yml, the /issue family). */
    private static final String INTERNAL_KEY = "nr-tests-internal-key";

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void keyedResolveAnswersTheBoundTemplateWithTheFullConfig() throws Exception {
        long ts = System.currentTimeMillis();
        String token = fullPrintTempToken();
        String config = "{\"version\":1,\"measure\":{\"groupCount\":3},"
                + "\"footer\":{\"note\":\"本报告仅作临床参考\"}}";
        int dir = insertDirectory("ut模板目录_内解析_" + ts);
        int writing = insertWritingTemplate(dir, "ut模板_内解析_" + ts);
        int template = postTemplate(token, "ut打印模板_内解析_" + ts, config);
        try {
            assertTrue(bindings(token, template, "[" + dir + "]"),
                    "the fixture binding must set cleanly");

            JsonNode data = parse(exchangeInternal(
                    INTERNAL_RESOLVE_URL + "?repTempId=" + writing, INTERNAL_KEY));
            assertEquals("200", data.path("code").asText(),
                    "the internal resolve must answer 200: " + data);
            JsonNode resolved = data.path("data");
            assertEquals(template, resolved.path("id").asInt(-1),
                    "the bound type resolves through its directory (the spec chain)");
            assertEquals("超声检查报告单", resolved.path("title").asText(),
                    "the title rides the wire");
            assertEquals(3, resolved.path("config").path("measure")
                            .path("groupCount").asInt(-1),
                    "the FULL config rides the internal resolve (the renderer's knob "
                            + "object, not a summary)");
            assertEquals("本报告仅作临床参考", resolved.path("config").path("footer")
                            .path("note").asText(),
                    "the nested config knobs survive the wire");
        } finally {
            hardDeleteTemplate(template);
            hardDeleteRepTemp(writing);
            hardDeleteRepTemp(dir);
        }
    }

    @Test
    void resolveFallsBackToTheDefaultForFreeWrittenAndDeadIds() throws Exception {
        healSeededDefault();
        long ts = System.currentTimeMillis();
        // the free-written face (repTempId ABSENT) and a dead id both fall to the
        // seeded default - the print surface's resolution contract rides verbatim
        for (String query : new String[]{"", "?repTempId=999999999"}) {
            JsonNode data = parse(exchangeInternal(INTERNAL_RESOLVE_URL + query,
                    INTERNAL_KEY));
            assertEquals("200", data.path("code").asText(),
                    "the internal resolve must answer 200: " + data);
            assertEquals(1, data.path("data").path("id").asInt(-1),
                    "query '" + query + "' resolves the seeded default template");
            assertTrue(!data.path("data").path("config").isNull()
                            && !data.path("data").path("config").isMissingNode(),
                    "the default template's config rides the wire");
        }
    }

    @Test
    void keylessInternalResolveIsRefused401() throws Exception {
        // NO X-Internal-Key header - the guard refuses before the controller body runs
        ResponseEntity<String> response = exchangeInternal(INTERNAL_RESOLVE_URL, null);
        assertEquals(401, response.getStatusCodeValue(),
                "a keyless internal call must be refused 401: " + response);
        assertTrue(parse(response).path("code").asText("").startsWith("401"),
                "the refusal rides the unified 401 envelope");
    }

    @Test
    void keyedRendererServesTheSelfContainedAsset() throws Exception {
        ResponseEntity<String> asset = exchangeInternal(INTERNAL_RENDERER_URL,
                INTERNAL_KEY);
        assertEquals(200, asset.getStatusCodeValue(),
                "the internal renderer read must answer 200: " + asset);
        assertTrue(String.valueOf(asset.getHeaders().getContentType())
                        .contains("text/html"),
                "the asset rides RAW text/html (not the JSON envelope)");
        String html = asset.getBody();
        assertTrue(html != null && html.contains("window.__PRINT_DATA__"),
                "the payload seam ships - the PDF assembly injects here (design D1)");
        assertTrue(html.contains("PrintRenderer"), "the layout script is inlined");
        assertTrue(html.contains(".pp-page"), "the stylesheet is inlined");
    }

    // ===================== fixture + call helpers =====================

    /** The console perm family (fixture seeding rides the console endpoints). */
    private String fullPrintTempToken() {
        return mintToken("setting:printTemp:list", "setting:printTemp:get",
                "setting:printTemp:save", "setting:printTemp:update",
                "setting:printTemp:delete", "setting:printTemp:bind",
                "setting:printTemp:renderer");
    }

    /**
     * Heals the spec invariant "exactly one live default = the seeded id 1" before
     * the resolution scenarios (a crashed earlier run can leave the flag on a swept
     * fixture row).
     */
    private void healSeededDefault() {
        jdbcTemplate.update("UPDATE system.rep_print_template "
                + "SET is_default = 0 WHERE is_default = 1 AND id <> 1");
        jdbcTemplate.update("UPDATE system.rep_print_template "
                + "SET is_default = 1 WHERE id = 1 AND deleted = 0");
    }

    private int insertDirectory(String name) {
        jdbcTemplate.update(
                "INSERT INTO system.rep_temp (type, modality, flag, name) "
                        + "VALUES (1, 'US', 0, ?)", name);
        return jdbcTemplate.queryForObject(
                "SELECT id FROM system.rep_temp WHERE name = ? AND deleted = 0",
                Integer.class, name);
    }

    private int insertWritingTemplate(Integer dirId, String name) {
        jdbcTemplate.update(
                "INSERT INTO system.rep_temp (type, modality, flag, up_id, name, "
                        + "finding, impression) VALUES (1, 'US', 1, ?, ?, '表现', '意见')",
                dirId, name);
        return jdbcTemplate.queryForObject(
                "SELECT id FROM system.rep_temp WHERE name = ? AND deleted = 0",
                Integer.class, name);
    }

    private int postTemplate(String token, String name, String config) throws Exception {
        String payload = "{\"name\":\"" + name + "\",\"title\":\"超声检查报告单\""
                + (config != null ? ",\"config\":" + config : "") + "}";
        ResponseEntity<String> created = exchangeJson(HttpMethod.POST, URL,
                new HttpEntity<>(payload, jsonHeaders(token)), token);
        JsonNode createdBody = parse(created);
        assertEquals("200", createdBody.path("code").asText(),
                "the fixture template must create cleanly: " + created);
        return createdBody.path("data").asInt(-1);
    }

    private boolean bindings(String token, int templateId, String typeIdsJson)
            throws Exception {
        JsonNode answer = parse(exchangeJson(HttpMethod.PUT,
                URL + "/" + templateId + "/bindings",
                new HttpEntity<>("{\"typeIds\":" + typeIdsJson + "}",
                        jsonHeaders(token)), token));
        return "200".equals(answer.path("code").asText());
    }

    private void hardDeleteTemplate(int id) {
        jdbcTemplate.update(
                "DELETE FROM system.rep_print_template_type WHERE template_id = ?", id);
        jdbcTemplate.update("DELETE FROM system.rep_print_template WHERE id = ?", id);
    }

    private void hardDeleteRepTemp(int id) {
        jdbcTemplate.update("DELETE FROM system.rep_temp WHERE id = ?", id);
    }

    /** A console call behind the minted JWT (fixture seeding / full-replace binding). */
    private ResponseEntity<String> exchangeJson(HttpMethod method, String url,
            HttpEntity<String> entity, String token) {
        return restTemplate.exchange(url, method, entity, String.class);
    }

    private HttpHeaders jsonHeaders(String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (token != null) {
            headers.set(AUTH_HEADER, "Bearer " + token);
        }
        return headers;
    }

    /** The internal-machine GET: optionally keyed, NEVER JWT'd. */
    private ResponseEntity<String> exchangeInternal(String url, String internalKey) {
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Internal-Key", internalKey);
        return restTemplate.exchange(url, HttpMethod.GET,
                new HttpEntity<>(null, headers), String.class);
    }

    private JsonNode parse(ResponseEntity<String> response) throws Exception {
        assertTrue(response.getBody() != null, "every call must carry a body");
        return objectMapper.readTree(response.getBody());
    }
}
