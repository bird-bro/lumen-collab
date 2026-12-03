package org.birdbro.lumen.system.setting;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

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

import org.birdbro.lumen.system.setting.dto.ExamItemInternalSummary;
import org.birdbro.lumen.system.setting.service.ExamItemService;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The INTERNAL exam-item catalog reads proof (us-order-type-body-projection tasks
 * 1.1-1.3; design D1/D2): the machine-facing setting family under
 * {@code /api/v1/setting/internal/exam-items/**} is X-Internal-Key guarded (the
 * {@code AuthUserInternalApiTests} idiom - NO JWT), the list answers the slim
 * {@code {id, modality, bodyName}} rows for the LIVE items only (missing/deleted ids
 * OMITTED - the omission IS the degrade; a dangling body binding degrades to a null
 * {@code bodyName}, the D2 display-resolution spirit). Timestamped fixtures,
 * hard-deleted afterwards (user ruling 2026-11-07; the {@code ut_exi_}/
 * {@code ut_exb_} prefix families keep the residue sweep targeting them).
 */
class AuthExamItemInternalApiTests extends SettingIntegrationTestBase {

    private static final String INTERNAL_LIST_URL =
            "/api/v1/setting/internal/exam-items/list";
    private static final String ITEMS_URL = "/api/v1/setting/exam-items";
    private static final String GROUPS_URL = "/api/v1/setting/exam-body-groups";
    private static final String BODIES_URL = "/api/v1/setting/exam-bodies";

    /** The test key both sides agree on (application-test.yml, the /issue family). */
    private static final String INTERNAL_KEY = "nr-tests-internal-key";

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ExamItemService examItemService;

    /**
     * The service contract (tasks 1.1/1.2): a live/deleted/dangling/missing id mix
     * answers the LIVE rows only - the dangling body binding degrades to a null
     * {@code bodyName}, the deleted and missing ids are absent from the answer.
     */
    @Test
    void listInternalByIdsAnswersLiveRowsOmittingDeadIdsAndDanglingBodies() throws Exception {
        long ts = System.currentTimeMillis();
        String token = fullPermToken();
        int group = createGroup("ut组_内部读_" + ts);
        int keptBody = createBody(group, "ut_exb_留_" + ts);
        int tornBody = createBody(group, "ut_exb_拆_" + ts);
        int live = createItem(keptBody, "ut_exi_甲_" + ts, "ut_exi_" + ts + "_a");
        int dangling = createItem(tornBody, "ut_exi_乙_" + ts, "ut_exi_" + ts + "_b");
        int dead = createItem(keptBody, "ut_exi_丙_" + ts, "ut_exi_" + ts + "_c");
        // The dangling case: the binding outlives its body (zero physical FKs by
        // convention - the row reference is service-enforced only).
        jdbcTemplate.update("DELETE FROM system.exam_body WHERE id = ?", tornBody);
        // The deleted case: a LOGICAL delete (the @TableLogic filter must omit it).
        exchangeWithToken(HttpMethod.DELETE, ITEMS_URL + "/" + dead, null, token);
        try {
            List<ExamItemInternalSummary> rows = examItemService.listInternalByIds(
                    java.util.Arrays.asList(live, dangling, dead, 999999999));
            assertEquals(2, rows.size(),
                    "missing/deleted ids are OMITTED (the omission IS the degrade)");
            Map<Integer, ExamItemInternalSummary> byId = rows.stream()
                    .collect(Collectors.toMap(ExamItemInternalSummary::getId,
                            Function.identity()));
            assertTrue(byId.containsKey(live) && byId.containsKey(dangling),
                    "exactly the live ids answer: " + byId.keySet());
            assertEquals("CT", byId.get(live).getModality(),
                    "the raw dict-1024 modality token round-trips (no dict join - D2)");
            assertEquals("ut_exb_留_" + ts, byId.get(live).getBodyName(),
                    "the body display name resolves server-side (D2 spirit)");
            assertEquals("CT", byId.get(dangling).getModality(),
                    "the dangling item still answers its own columns");
            assertNull(byId.get(dangling).getBodyName(),
                    "a dangling body binding degrades to a null bodyName, never a failure");
        } finally {
            hardDeleteItem(live);
            hardDeleteItem(dangling);
            hardDeleteItem(dead);
            hardDeleteBody(keptBody);
            hardDeleteGroup(group);
        }
    }

    /**
     * The internal endpoint (task 1.3): the keyed call (X-Internal-Key, NO JWT) answers
     * the live rows only for a live/deleted/missing id mix.
     */
    @Test
    void keyedInternalListAnswersLiveRowsOmittingDeletedAndMissing() throws Exception {
        long ts = System.currentTimeMillis();
        String token = fullPermToken();
        int group = createGroup("ut组_内部读_" + ts);
        int body = createBody(group, "ut_exb_留_" + ts);
        int live = createItem(body, "ut_exi_甲_" + ts, "ut_exi_" + ts + "_a");
        int dead = createItem(body, "ut_exi_乙_" + ts, "ut_exi_" + ts + "_b");
        exchangeWithToken(HttpMethod.DELETE, ITEMS_URL + "/" + dead, null, token);
        try {
            JsonNode data = parse(exchangeInternal(
                    INTERNAL_LIST_URL + "?ids=" + live + "," + dead + ",999999999",
                    INTERNAL_KEY));
            assertEquals("200", data.path("code").asText(),
                    "the internal item list must answer 200: " + data);
            assertEquals(1, data.path("data").size(),
                    "missing/deleted ids are OMITTED (the unresolvable item degrades "
                            + "downstream, never a failed page)");
            JsonNode row = data.path("data").get(0);
            assertEquals(live, row.path("id").asInt(-1), "the id round-trips");
            assertEquals("CT", row.path("modality").asText(), "the modality round-trips");
            assertEquals("ut_exb_留_" + ts, row.path("bodyName").asText(),
                    "the body display name round-trips");
        } finally {
            hardDeleteItem(live);
            hardDeleteItem(dead);
            hardDeleteBody(body);
            hardDeleteGroup(group);
        }
    }

    @Test
    void keylessInternalExamItemsCallIsRefused401() throws Exception {
        // NO X-Internal-Key header - the guard refuses before the controller body runs
        // (the AuthUserInternalApiTests guard assertion, verbatim semantics)
        ResponseEntity<String> response = exchangeInternal(INTERNAL_LIST_URL + "?ids=1",
                null);
        assertEquals(401, response.getStatusCodeValue(),
                "a keyless internal call must be refused 401: " + response);
        assertTrue(parse(response).path("code").asText("").startsWith("401"),
                "the refusal rides the unified 401 envelope");
        assertFalse(parse(response).path("data").isArray(),
                "no rows may ride a refused call");
    }

    // ===================== fixture + call helpers =====================

    private int createGroup(String name) throws Exception {
        ResponseEntity<String> created = exchangeWithToken(HttpMethod.POST, GROUPS_URL,
                "{\"modality\":\"CT\",\"name\":\"" + name + "\",\"sort\":1,\"enable\":1}",
                fullPermToken());
        JsonNode createdBody = parse(created);
        assertEquals("200", createdBody.path("code").asText(),
                "the fixture group must create cleanly: " + created);
        return createdBody.path("data").asInt(-1);
    }

    private int createBody(int groupId, String name) throws Exception {
        ResponseEntity<String> created = exchangeWithToken(HttpMethod.POST, BODIES_URL,
                "{\"modality\":\"CT\",\"groupId\":" + groupId + ",\"name\":\"" + name
                        + "\",\"enable\":1}", fullPermToken());
        JsonNode createdBody = parse(created);
        assertEquals("200", createdBody.path("code").asText(),
                "the fixture body must create cleanly: " + created);
        return createdBody.path("data").asInt(-1);
    }

    private int createItem(int bodyId, String exam, String code) throws Exception {
        ResponseEntity<String> created = exchangeWithToken(HttpMethod.POST, ITEMS_URL,
                "{\"modality\":\"CT\",\"bodyId\":" + bodyId + ",\"exam\":\"" + exam
                        + "\",\"code\":\"" + code + "\",\"enable\":1}", fullPermToken());
        JsonNode createdBody = parse(created);
        assertEquals("200", createdBody.path("code").asText(),
                "the fixture item must create cleanly: " + created);
        return createdBody.path("data").asInt(-1);
    }

    private void hardDeleteItem(int id) {
        jdbcTemplate.update("DELETE FROM system.exam_item_method WHERE exam_id = ?", id);
        jdbcTemplate.update("DELETE FROM system.exam_item WHERE id = ?", id);
    }

    private void hardDeleteBody(int id) {
        jdbcTemplate.update("DELETE FROM system.exam_body WHERE id = ?", id);
    }

    private void hardDeleteGroup(int id) {
        jdbcTemplate.update("DELETE FROM system.exam_body_group WHERE id = ?", id);
    }

    /** A console call behind the minted JWT (fixture seeding / logical delete). */
    private ResponseEntity<String> exchangeWithToken(HttpMethod method, String url,
            String json, String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set(AUTH_HEADER, "Bearer " + token);
        return restTemplate.exchange(url, method, new HttpEntity<>(json, headers),
                String.class);
    }

    /** The internal-machine GET: optionally keyed, NEVER JWT'd. */
    private ResponseEntity<String> exchangeInternal(String url, String internalKey) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (internalKey != null) {
            headers.set("X-Internal-Key", internalKey);
        }
        return restTemplate.exchange(url, HttpMethod.GET, new HttpEntity<>(null, headers),
                String.class);
    }

    private JsonNode parse(ResponseEntity<String> response) throws Exception {
        assertNotNull(response.getBody(), "every call must carry an envelope body");
        return objectMapper.readTree(response.getBody());
    }
}
