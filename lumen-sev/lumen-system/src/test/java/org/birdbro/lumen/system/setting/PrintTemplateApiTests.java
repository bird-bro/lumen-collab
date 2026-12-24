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

import org.birdbro.lumen.system.setting.service.PrintTemplateResolveService;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Print-template endpoint proof (report-print-template batch 1 tasks 1.3/1.4/1.5 -
 * spec deltas exam-setting "Print Template Endpoints" / "Print Template Resolution
 * and Unbound Fallback"; V68 single-select re-anchor - user rulings 2026-12-09):
 * the CRUD round-trip keeps in-range knobs verbatim (plus unknown keys), the
 * exam-type binding is SINGLE-SELECT riding the full-replace update with the
 * conflict naming the holding template, soft delete frees the modality slot, the
 * renderer asset serves self-contained raw HTML, and the resolution chain falls
 * back to the unbound 通用 template on every dead branch. Timestamped fixtures,
 * hard-deleted afterwards (user ruling 2026-11-07).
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
            assertTrue(got.path("modality").isNull() || got.path("modality").isMissingNode(),
                    "a new template starts unbound (single-select modality, V68)");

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
            assertEquals(10, after.path("config").path("page").path("margins").get(0).asInt(-1),
                    "missing page margins fill with the built-in default");
        } finally {
            hardDeleteTemplate(id);
        }
    }

    @Test
    void modalityConflictRefusesNamingTheHolder() throws Exception {
        ensureModalityTokensFree("US", "CT", "MR");
        long ts = System.currentTimeMillis();
        String token = fullPrintTempToken();
        int holder = postTemplate(token, "ut打印模板_持有_" + ts, null);
        int challenger = postTemplate(token, "ut打印模板_争夺_" + ts, null);
        try {
            assertTrue(putModality(token, holder, "US"), "the first binding accepts");
            JsonNode holderDetail = parse(exchangeJson(HttpMethod.GET, URL + "/" + holder,
                    null, token));
            assertEquals("US", holderDetail.path("data").path("modality").asText(),
                    "the single-select binding rides the row");

            ResponseEntity<String> conflict = exchangeJson(HttpMethod.PUT,
                    URL + "/" + challenger,
                    body("{\"name\":\"ut打印模板_争夺_" + ts + "\",\"modality\":\"US\"}"), token);
            assertEquals("A0400", parse(conflict).path("code").asText(),
                    "a modality bound to another template refuses: " + conflict);
            assertTrue(parse(conflict).path("msg").asText()
                            .contains("ut打印模板_持有_" + ts),
                    "the conflict names the holding template (spec scenario)");

            assertTrue(putModality(token, challenger, "MR"), "the free modality binds fine");
            assertTrue(putModality(token, holder, "US"), "the rebind keeps the same type");
            JsonNode after = parse(exchangeJson(HttpMethod.GET, URL + "/" + holder,
                    null, token));
            assertEquals("US", after.path("data").path("modality").asText(),
                    "the binding reads back verbatim");

            // a NULL modality unbinds - the row becomes the 通用 fallback candidate
            assertTrue(putModality(token, holder, null),
                    "the null modality must succeed (the challenger still holds MR)");
            JsonNode unbound = parse(exchangeJson(HttpMethod.GET, URL + "/" + holder,
                    null, token));
            assertTrue(unbound.path("data").path("modality").isNull(),
                    "the null binding cleared the holder's type");
        } finally {
            hardDeleteTemplate(holder);
            hardDeleteTemplate(challenger);
        }
    }

    @Test
    void deleteIsSoftAndFreesTheModalitySlot() throws Exception {
        ensureModalityTokensFree("US");
        long ts = System.currentTimeMillis();
        String token = fullPrintTempToken();
        int template = postTemplate(token, "ut打印模板_软删_" + ts, null);
        try {
            assertTrue(putModality(token, template, "US"));
            exchangeJson(HttpMethod.DELETE, URL + "/" + template, null, token);
            Integer deletedFlag = jdbcTemplate.queryForObject(
                    "SELECT deleted FROM system.rep_print_template WHERE id = ?",
                    Integer.class, template);
            assertEquals(Integer.valueOf(1), deletedFlag,
                    "the delete must be LOGICAL, never physical");
            JsonNode list = parse(exchangeJson(HttpMethod.GET, URL, null, token));
            assertFalse(list.path("data").toString()
                    .contains("ut打印模板_软删_" + ts), "the deleted row leaves the list");
            // the slot freed: another template binds the same type cleanly
            int successor = postTemplate(token, "ut打印模板_接位_" + ts, null);
            try {
                assertTrue(putModality(token, successor, "US"),
                        "the soft-deleted holder's modality is free again");
            } finally {
                hardDeleteTemplate(successor);
            }
        } finally {
            hardDeleteTemplate(template);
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
        assertTrue(String.valueOf(asset.getHeaders().getContentType())
                .contains("charset=UTF-8"),
                "UTF-8 pinned (the String converter's ISO-8859-1 default '?'-mangles CJK)");
        String html = asset.getBody();
        assertNotNull(html);
        assertTrue(html.contains("姓名"),
                "CJK survives the round trip (the FIELD_LABELS render legibly)");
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
    void resolutionFallsBackToTheUnboundTemplateOnEveryDeadBranch() throws Exception {
        ensureModalityTokensFree("CT", "MR");
        ensureSeedUnbound();
        long ts = System.currentTimeMillis();
        String token = fullPrintTempToken();
        int template = postTemplate(token, "ut打印模板_解析_" + ts, null);
        try {
            assertEquals(Integer.valueOf(1), resolveService.resolve(null).getId(),
                    "a token-less report resolves to the 通用 unbound template");
            assertEquals(Integer.valueOf(1), resolveService.resolve("").getId(),
                    "a blank token falls to the 通用 unbound template");
            assertEquals(Integer.valueOf(1), resolveService.resolve("MR").getId(),
                    "an unbound modality falls back to the 通用 unbound template");

            assertTrue(putModality(token, template, "CT"));
            assertEquals(Integer.valueOf(template), resolveService.resolve("CT").getId(),
                    "the bound modality resolves through its template (spec chain)");

            assertTrue(putModality(token, template, null));
            assertEquals(Integer.valueOf(1), resolveService.resolve("CT").getId(),
                    "the null binding unbinds - resolution falls back again");
        } finally {
            hardDeleteTemplate(template);
        }
    }

    @Test
    void unboundTemplateAcceptsBindingsAndTheTieBreakPicksTheLowestId() throws Exception {
        ensureModalityTokensFree("MR", "ZZZZ");
        ensureSeedUnbound();
        long ts = System.currentTimeMillis();
        String token = fullPrintTempToken();
        int lower = postTemplate(token, "ut打印模板_兜底A_" + ts, null);
        int higher = postTemplate(token, "ut打印模板_兜底B_" + ts, null);
        try {
            // the ex-default seed row binds like any other (the refusal rule is gone)
            assertTrue(putModality(token, 1, "ZZZZ"),
                    "the seeded 通用 template accepts bindings (no default refusal)");
            assertEquals(sqlLowestUnboundId(), resolveService.resolve("MR").getId(),
                    "the lowest-id live unbound template wins while the seed is bound");
            hardDeleteTemplate(lower);
            assertEquals(sqlLowestUnboundId(), resolveService.resolve("MR").getId(),
                    "the tie-break tracks the lowest-id unbound template");
        } finally {
            assertTrue(putModality(token, 1, null),
                    "the seed restores to unbound (the 通用 fallback state)");
            hardDeleteTemplate(higher);
        }
    }

    /**
     * The resolution contract's own yardstick: MIN(id) over live modality-NULL rows -
     * data-proof (the shared server may always carry foreign unbound templates).
     */
    private Integer sqlLowestUnboundId() {
        return jdbcTemplate.queryForObject(
                "SELECT MIN(id) FROM system.rep_print_template "
                        + "WHERE deleted = 0 AND modality IS NULL", Integer.class);
    }

    // ===================== fixture + call helpers =====================

    /**
     * Heals the spec invariant "the seeded id 1 is the live unbound 通用 fallback"
     * before the resolution scenarios (a crashed earlier run can leave a binding on
     * the seed row - the fallback assertions need it unbound).
     */
    private void ensureSeedUnbound() {
        jdbcTemplate.update("UPDATE system.rep_print_template "
                + "SET modality = NULL WHERE id = 1");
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

    /** Single-select rebinding through the full-replace update (the V68 shape):
     * reads the detail back and re-submits it with the new modality (null unbinds). */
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
        ResponseEntity<String> response = exchangeJson(HttpMethod.PUT,
                URL + "/" + templateId, body(payload), token);
        return "200".equals(parse(response).path("code").asText());
    }

    private void hardDeleteTemplate(int id) {
        jdbcTemplate.update("DELETE FROM system.rep_print_template WHERE id = ?", id);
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
