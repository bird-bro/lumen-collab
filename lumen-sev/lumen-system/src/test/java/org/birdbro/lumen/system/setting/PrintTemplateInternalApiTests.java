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
 * the V65 chain verbatim through the HTTP face (dict-1024 modality token → bound
 * template; a null/blank or unbound token falls to THE seeded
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
        int template = postTemplate(token, "ut打印模板_内解析_" + ts, config);
        try {
            assertTrue(putModality(token, template, "CT"),
                    "the fixture binding must set cleanly");

            JsonNode data = parse(exchangeInternal(
                    INTERNAL_RESOLVE_URL + "?modality=CT", INTERNAL_KEY));
            assertEquals("200", data.path("code").asText(),
                    "the internal resolve must answer 200: " + data);
            JsonNode resolved = data.path("data");
            assertEquals(template, resolved.path("id").asInt(-1),
                    "the bound modality resolves through its template (the spec chain)");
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
        }
    }

    @Test
    void resolveFallsBackToTheUnboundTemplateForFreeWrittenAndUnboundTokens() throws Exception {
        ensureModalityTokensFree("MR", "US");
        healSeedUnbound();
        long ts = System.currentTimeMillis();
        String token = fullPrintTempToken();
        int other = postTemplate(token, "ut打印模板_内解析它类_" + ts, null);
        try {
            assertTrue(putModality(token, other, "MR"),
                    "the fixture binding must set cleanly");
            // the token-less face (modality ABSENT) and an unbound token both fall to
            // the seeded unbound 通用 template - the print surface's resolution
            // contract rides verbatim
            for (String query : new String[]{"", "?modality=US", "?modality="}) {
                JsonNode data = parse(exchangeInternal(INTERNAL_RESOLVE_URL + query,
                        INTERNAL_KEY));
                assertEquals("200", data.path("code").asText(),
                        "the internal resolve must answer 200: " + data);
                assertEquals(1, data.path("data").path("id").asInt(-1),
                        "query '" + query + "' resolves the seeded 通用 template");
                assertTrue(!data.path("data").path("config").isNull()
                                && !data.path("data").path("config").isMissingNode(),
                        "the default template's config rides the wire");
            }
        } finally {
            hardDeleteTemplate(other);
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
        assertTrue(String.valueOf(asset.getHeaders().getContentType())
                        .contains("charset=UTF-8"),
                "UTF-8 pinned (the PDF pipeline decodes by response charset)");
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
     * Heals the spec invariant "the seeded id 1 is the live unbound 通用 fallback"
     * before the resolution scenarios (a crashed earlier run can leave a binding on
     * the seed row).
     */
    private void healSeedUnbound() {
        jdbcTemplate.update("UPDATE system.rep_print_template "
                + "SET modality = NULL WHERE id = 1");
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

    /** Single-select rebinding through the full-replace update (the V68 shape). */
    private boolean putModality(String token, int templateId, String modalityOrNull)
            throws Exception {
        JsonNode detail = parse(exchangeJson(HttpMethod.GET, URL + "/" + templateId,
                null, token)).path("data");
        String payload = "{\"name\":\"" + detail.path("name").asText() + "\""
                + ",\"title\":" + (detail.path("title").isNull()
                        ? "null" : "\"" + detail.path("title").asText() + "\"")
                + (detail.path("config").isMissingNode() || detail.path("config").isNull()
                        ? "" : ",\"config\":" + detail.path("config").toString())
                + ",\"enable\":" + detail.path("enable").asInt(1)
                + (modalityOrNull == null ? "" : ",\"modality\":\"" + modalityOrNull + "\"")
                + "}";
        JsonNode answer = parse(exchangeJson(HttpMethod.PUT,
                URL + "/" + templateId,
                new HttpEntity<>(payload, jsonHeaders(token)), token));
        return "200".equals(answer.path("code").asText());
    }

    private void hardDeleteTemplate(int id) {
        jdbcTemplate.update("DELETE FROM system.rep_print_template WHERE id = ?", id);
    }

    /** A console call behind the minted JWT (fixture seeding / full-replace binding). */
    private ResponseEntity<String> exchangeJson(HttpMethod method, String url,
            HttpEntity<String> entity, String token) {
        return restTemplate.exchange(url, method, entityWithToken(entity, token),
                String.class);
    }

    /** The token rides the header even for entity-less GETs (null entity drops nothing). */
    private HttpEntity<String> entityWithToken(HttpEntity<String> entity, String token) {
        HttpHeaders headers = new HttpHeaders();
        if (entity != null && entity.getHeaders() != null) {
            headers.addAll(entity.getHeaders());
        }
        headers.set(AUTH_HEADER, "Bearer " + token);
        return new HttpEntity<>(entity != null ? entity.getBody() : null, headers);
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
