package org.birdbro.lumen.system.setting;

import java.util.Map;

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

import org.birdbro.lumen.system.setting.service.PrintTemplateResolveService;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Print-template endpoint proof (report-print-template batch 1 tasks 1.3/1.4/1.5 -
 * spec deltas exam-setting "Print Template Endpoints" / "Print Template Resolution
 * and Default Fallback"): the CRUD round-trip keeps in-range knobs verbatim (plus
 * unknown keys), binding writes are full-replace with the conflict naming the
 * holding template, the default switch leaves exactly one live default, soft
 * delete unbinds, the renderer asset serves self-contained raw HTML, and the
 * resolution chain falls back to the default on every dead branch. Timestamped
 * fixtures, hard-deleted afterwards (user ruling 2026-11-07).
 *
 * @author birdbro
 */
class PrintTemplateApiTests extends SettingIntegrationTestBase {

    private static final String URL = "/api/v1/setting/print-templates";

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PrintTemplateResolveService resolveService;

    @Test
    void crudRoundTripKeepsKnobsVerbatimAndPreservesUnknownKeys() throws Exception {
        long ts = System.currentTimeMillis();
        String token = fullPrintTempToken();
        String config = "{\"version\":1,\"page\":{\"margins\":[12,15,15,18]},"
                + "\"header\":{\"title\":\"超声检查报告单\",\"titleAlign\":\"center\","
                + "\"hospitalName\":\"XX 医院\",\"qr\":true},"
                + "\"sections\":{\"strip\":true,\"imgs\":true,\"measure\":true,"
                + "\"finding\":true,\"impression\":true,\"crit\":false,\"sign\":true,"
                + "\"condensed\":true},"
                + "\"strip\":{\"fontSize\":16,\"align\":\"left\",\"fields\":["
                + "{\"key\":\"name\",\"show\":true},{\"key\":\"genderAge\",\"show\":false}]},"
                + "\"image\":{\"singleWidthPct\":80,\"align\":\"left\"},"
                + "\"measure\":{\"groupCount\":3},"
                + "\"fonts\":{\"imgs\":14,\"measure\":13,\"finding\":16,"
                + "\"impression\":18,\"sign\":12,\"findingAlign\":\"right\"},"
                + "\"footer\":{\"note\":\"本报告仅作临床参考\"},"
                + "\"futureKnob\":{\"x\":1}}";

        int id = postTemplate(token, "ut打印模板_往返_" + ts, config);
        try {
            JsonNode detail = parse(exchangeJson(HttpMethod.GET, URL + "/" + id, null, token));
            JsonNode got = detail.path("data");
            assertEquals("超声检查报告单", got.path("title").asText());
            assertEquals(12, got.path("config").path("page").path("margins").get(0).asInt(-1),
                    "in-range knobs persist verbatim (spec round-trip scenario)");
            assertEquals(3, got.path("config").path("measure").path("groupCount").asInt(-1));
            assertEquals(false, got.path("config").path("sections").path("crit").asBoolean(true));
            assertEquals(false, got.path("config").path("strip").path("fields").get(1)
                    .path("show").asBoolean(true), "per-unit visibility rides verbatim");
            assertEquals("right", got.path("config").path("fonts").path("findingAlign").asText());
            assertEquals(1, got.path("config").path("futureKnob").path("x").asInt(-1),
                    "unknown keys survive the storage round trip");
            assertTrue(got.path("typeIds").isArray() && got.path("typeIds").size() == 0,
                    "a new template starts unbound");

            JsonNode list = parse(exchangeJson(HttpMethod.GET, URL, null, token));
            assertTrue(list.path("data").toString().contains("ut打印模板_往返_" + ts),
                    "the list carries the row");

            ResponseEntity<String> updated = exchangeJson(HttpMethod.PUT, URL + "/" + id,
                    body("{\"name\":\"ut打印模板_往返改_" + ts + "\","
                            + "\"title\":\"超声产前检查报告单\","
                            + "\"config\":{\"version\":1,\"measure\":{\"groupCount\":1}},"
                            + "\"enable\":0}"), token);
            assertEquals("200", parse(updated).path("code").asText(),
                    "the full-replace update must succeed: " + updated);
            JsonNode after = parse(exchangeJson(HttpMethod.GET, URL + "/" + id, null, token))
                    .path("data");
            assertEquals("ut打印模板_往返改_" + ts, after.path("name").asText());
            assertEquals(1, after.path("config").path("measure").path("groupCount").asInt(-1),
                    "the full-replace config normalizes (groupCount 1 kept)");
            assertEquals(15, after.path("config").path("page").path("margins").get(0).asInt(-1),
                    "missing page margins fill with the built-in default");
        } finally {
            hardDeleteTemplate(id);
        }
    }

    @Test
    void bindingFullReplaceRejectsConflictNamingTheHolder() throws Exception {
        long ts = System.currentTimeMillis();
        String token = fullPrintTempToken();
        int dir1 = insertDirectory("ut模板目录_打印A_" + ts);
        int dir2 = insertDirectory("ut模板目录_打印B_" + ts);
        int dir3 = insertDirectory("ut模板目录_打印C_" + ts);
        int holder = postTemplate(token, "ut打印模板_持有_" + ts, null);
        int challenger = postTemplate(token, "ut打印模板_争夺_" + ts, null);
        try {
            assertTrue(bindings(token, holder, "[" + dir1 + "," + dir2 + "]"),
                    "the first binding set accepts");
            JsonNode holderDetail = parse(exchangeJson(HttpMethod.GET, URL + "/" + holder,
                    null, token));
            assertEquals(2, holderDetail.path("data").path("typeIds").size(),
                    "the submitted set binds as-is");

            ResponseEntity<String> conflict = exchangeJson(HttpMethod.PUT,
                    URL + "/" + challenger + "/bindings",
                    body("{\"typeIds\":[" + dir2 + "]}"), token);
            assertEquals("A0400", parse(conflict).path("code").asText(),
                    "a type bound to another template refuses: " + conflict);
            assertTrue(parse(conflict).path("msg").asText()
                            .contains("ut打印模板_持有_" + ts),
                    "the conflict names the holding template (spec scenario)");

            assertTrue(bindings(token, challenger, "[" + dir3 + "]"),
                    "the free type binds fine");
            assertTrue(bindings(token, holder, "[" + dir1 + "]"),
                    "the full-replace drops dir2");
            JsonNode after = parse(exchangeJson(HttpMethod.GET, URL + "/" + holder,
                    null, token));
            assertEquals(1, after.path("data").path("typeIds").size(),
                    "full-replace semantics (the dropped binding is gone)");
            assertEquals(dir1, after.path("data").path("typeIds").get(0).asInt(-1));

            ResponseEntity<String> nonDirectory = exchangeJson(HttpMethod.PUT,
                    URL + "/" + challenger + "/bindings",
                    body("{\"typeIds\":[" + holder + "]}"), token);
            assertEquals("A0400", parse(nonDirectory).path("code").asText(),
                    "a binding anchor must be a DIRECTORY row (flag=0)");

            // an EMPTY full-replace unbinds all - other templates' bindings are not conflicts
            assertTrue(bindings(token, holder, "[]"),
                    "the empty full-replace must succeed (the challenger still holds dir3)");
            JsonNode unbound = parse(exchangeJson(HttpMethod.GET, URL + "/" + holder,
                    null, token));
            assertEquals(0, unbound.path("data").path("typeIds").size(),
                    "the empty set cleared the holder's bindings");
        } finally {
            hardDeleteTemplate(holder);
            hardDeleteTemplate(challenger);
            hardDeleteRepTemp(dir1);
            hardDeleteRepTemp(dir2);
            hardDeleteRepTemp(dir3);
        }
    }

    @Test
    void defaultSwitchLeavesExactlyOneLiveDefault() throws Exception {
        long ts = System.currentTimeMillis();
        String token = fullPrintTempToken();
        int challenger = postTemplate(token, "ut打印模板_默认_" + ts, null);
        try {
            ResponseEntity<String> switched = exchangeJson(HttpMethod.PUT,
                    URL + "/" + challenger + "/default", null, token);
            assertEquals("200", parse(switched).path("code").asText(),
                    "the default switch must succeed: " + switched);
            Map<String, Object> state = jdbcTemplate.queryForMap(
                    "SELECT (SELECT is_default FROM system.rep_print_template "
                            + "WHERE id = ?) AS challenger, "
                            + "(SELECT is_default FROM system.rep_print_template "
                            + "WHERE id = 1) AS seeded, "
                            + "(SELECT COUNT(*) FROM system.rep_print_template "
                            + "WHERE is_default = 1 AND deleted = 0) AS defaults",
                    challenger);
            assertEquals(1, ((Number) state.get("defaults")).intValue(),
                    "exactly one live default exists afterwards");
            assertEquals(1, ((Number) state.get("challenger")).intValue());
            assertEquals(0, ((Number) state.get("seeded")).intValue(),
                    "the previous default's flag cleared atomically");
        } finally {
            // restore the seeded default first - the shared database must keep its
            // spec-true fallback even if the delete below races; the challenger's
            // flag clears BEFORE the restore (the live-default unique backstop)
            jdbcTemplate.update("UPDATE system.rep_print_template "
                    + "SET is_default = 0 WHERE id = ?", challenger);
            jdbcTemplate.update("UPDATE system.rep_print_template "
                    + "SET is_default = 1 WHERE id = 1 AND deleted = 0");
            hardDeleteTemplate(challenger);
        }
    }

    @Test
    void deleteIsSoftAndUnbindsTheExamTypes() throws Exception {
        long ts = System.currentTimeMillis();
        String token = fullPrintTempToken();
        int dir = insertDirectory("ut模板目录_解绑_" + ts);
        int template = postTemplate(token, "ut打印模板_软删_" + ts, null);
        try {
            assertTrue(bindings(token, template, "[" + dir + "]"));
            exchangeJson(HttpMethod.DELETE, URL + "/" + template, null, token);
            Integer deletedFlag = jdbcTemplate.queryForObject(
                    "SELECT deleted FROM system.rep_print_template WHERE id = ?",
                    Integer.class, template);
            assertEquals(Integer.valueOf(1), deletedFlag,
                    "the delete must be LOGICAL, never physical");
            Integer liveBindings = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM system.rep_print_template_type "
                            + "WHERE template_id = ? AND deleted = 0",
                    Integer.class, template);
            assertEquals(0, liveBindings.intValue(),
                    "the soft delete also unbinds the exam types (spec scenario)");
            JsonNode list = parse(exchangeJson(HttpMethod.GET, URL, null, token));
            assertFalse(list.path("data").toString()
                    .contains("ut打印模板_软删_" + ts), "the deleted row leaves the list");
        } finally {
            hardDeleteTemplate(template);
            hardDeleteRepTemp(dir);
        }
    }

    @Test
    void rendererAssetServesSelfContainedHtml() throws Exception {
        String token = fullPrintTempToken();
        ResponseEntity<String> asset = restTemplate.exchange(URL + "/renderer",
                HttpMethod.GET, entityWithToken(null, token), String.class);
        assertEquals(200, asset.getStatusCodeValue());
        assertTrue(String.valueOf(asset.getHeaders().getContentType())
                .contains("text/html"), "the asset rides RAW text/html (not the envelope)");
        String html = asset.getBody();
        assertNotNull(html);
        assertTrue(html.contains("window.__PRINT_DATA__"),
                "the payload seam ships (design D1 data contract)");
        assertTrue(html.contains("PrintRenderer"), "the layout script is inlined");
        assertTrue(html.contains(".pp-page"), "the stylesheet is inlined");
        assertFalse(html.contains("__PRINT_RENDERER_CSS__")
                && !html.contains("__PRINT_RENDERER_JS__"),
                "no inline markers survive - the document is fully self-contained");
        assertTrue(html.contains("lumen:print-data"),
                "the iframe feed contract (postMessage) ships");
    }

    @Test
    void resolutionFallsBackToDefaultOnEveryDeadBranch() throws Exception {
        ensureSeededDefault();
        long ts = System.currentTimeMillis();
        String token = fullPrintTempToken();
        int dir = insertDirectory("ut模板目录_解析_" + ts);
        int writing = insertWritingTemplate(dir, "ut模板_解析书写_" + ts);
        int template = postTemplate(token, "ut打印模板_解析_" + ts, null);
        try {
            assertEquals(Integer.valueOf(1), resolveService.resolve(null).getId(),
                    "a free-written report (repTempId null) resolves to the default");
            assertEquals(Integer.valueOf(1), resolveService.resolve(999999).getId(),
                    "a dead writing template falls back to the default");
            assertEquals(Integer.valueOf(1), resolveService.resolve(writing).getId(),
                    "an unbound type falls back to the default");

            assertTrue(bindings(token, template, "[" + dir + "]"));
            assertEquals(Integer.valueOf(template), resolveService.resolve(writing).getId(),
                    "the bound type resolves through its directory (spec chain)");

            assertTrue(bindings(token, template, "[]"));
            assertEquals(Integer.valueOf(1), resolveService.resolve(writing).getId(),
                    "the empty full-replace unbinds - resolution falls back again");
        } finally {
            hardDeleteTemplate(template);
            hardDeleteRepTemp(writing);
            hardDeleteRepTemp(dir);
        }
    }

    // ===================== fixture + call helpers =====================

    /**
     * Heals the spec invariant "exactly one live default = the seeded id 1" before
     * the resolution scenarios (a crashed earlier run can leave the flag on a
     * swept fixture row - the fallback assertions need the seeded default live).
     */
    private void ensureSeededDefault() {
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

    /** Creates a template through the API; null config keeps the default flow. */
    private int postTemplate(String token, String name, String config) throws Exception {
        String payload = "{\"name\":\"" + name + "\",\"title\":\"超声检查报告单\""
                + (config != null ? ",\"config\":" + config : "") + "}";
        ResponseEntity<String> created = exchangeJson(HttpMethod.POST, URL,
                body(payload), token);
        JsonNode createdBody = parse(created);
        assertEquals("200", createdBody.path("code").asText(),
                "the fixture template must create cleanly: " + created);
        return createdBody.path("data").asInt(-1);
    }

    private boolean bindings(String token, int templateId, String typeIdsJson)
            throws Exception {
        ResponseEntity<String> response = exchangeJson(HttpMethod.PUT,
                URL + "/" + templateId + "/bindings",
                body("{\"typeIds\":" + typeIdsJson + "}"), token);
        return "200".equals(parse(response).path("code").asText());
    }

    private void hardDeleteTemplate(int id) {
        jdbcTemplate.update(
                "DELETE FROM system.rep_print_template_type WHERE template_id = ?", id);
        jdbcTemplate.update("DELETE FROM system.rep_print_template WHERE id = ?", id);
    }

    private void hardDeleteRepTemp(int id) {
        jdbcTemplate.update("DELETE FROM system.rep_temp WHERE id = ?", id);
    }

    private HttpEntity<String> body(String json) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return new HttpEntity<>(json, headers);
    }

    private HttpEntity<String> entityWithToken(HttpEntity<String> entity, String token) {
        HttpHeaders headers = new HttpHeaders();
        if (entity != null && entity.getHeaders() != null) {
            headers.addAll(entity.getHeaders());
        }
        headers.set(AUTH_HEADER, "Bearer " + token);
        return new HttpEntity<>(entity != null ? entity.getBody() : null, headers);
    }

    private ResponseEntity<String> exchangeJson(HttpMethod method, String url,
            HttpEntity<String> entity, String token) {
        return restTemplate.exchange(url, method, entityWithToken(entity, token),
                String.class);
    }

    private JsonNode parse(ResponseEntity<String> response) throws Exception {
        assertNotNull(response.getBody(), "every call must carry an envelope body");
        return objectMapper.readTree(response.getBody());
    }

    /** Token carrying the whole printTemp family (the admin shape). */
    private String fullPrintTempToken() {
        return mintToken("setting:printTemp:list", "setting:printTemp:get",
                "setting:printTemp:save", "setting:printTemp:update",
                "setting:printTemp:delete", "setting:printTemp:bind",
                "setting:printTemp:renderer");
    }
}
