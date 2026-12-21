package org.birdbro.lumen.system.setting;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Folder body-anchor proof (us-template-body-expand-sev batch 1; spec deltas
 * exam-setting "Template Folder Body Anchor" + the MODIFIED "Report Template
 * Endpoints"/"Report Template Columns" blocks): a non-null {@code bodyId} binds ONLY
 * a public folder row (flag=0, type=1) to an ENABLED {@code exam_body} of the row's
 * modality; the tree echoes {@code bodyId} + the display-resolved {@code bodyName}
 * on folder rows (unbound = null) while template nodes carry NEITHER key; a
 * null/absent {@code bodyId} unbinds (full-replace PUT); every refusal is a
 * content-free A0400 with no row mutated. The anchor is an ID reference - no name
 * matching anywhere (design D1/D6). Timestamped fixtures freed per test by the
 * AFTER-EACH net in FK order (anchored rep_temp rows BEFORE their ut_exb_ bodies;
 * the class sweep deletes rep_temp before bodies too, so a stranded anchored row can
 * never FK-fail later sweeps).
 *
 * @author birdbro
 */
class RepTempBodyAnchorApiTests extends SettingIntegrationTestBase {

    private static final String TEMP_URL = "/api/v1/setting/rep-temps";
    private static final String GROUPS_URL = "/api/v1/setting/exam-body-groups";
    private static final String BODIES_URL = "/api/v1/setting/exam-bodies";

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** FK-safe per-test residue net: temp rows, then bodies, then groups. */
    private final List<Integer> tempFixtures = new ArrayList<>();
    private final List<Integer> bodyFixtures = new ArrayList<>();
    private final List<Integer> groupFixtures = new ArrayList<>();

    @AfterEach
    void hardDeleteFixtures() {
        for (Integer id : tempFixtures) {
            jdbcTemplate.update("DELETE FROM system.rep_temp WHERE id = ?", id);
        }
        for (Integer id : bodyFixtures) {
            jdbcTemplate.update("DELETE FROM system.exam_body WHERE id = ?", id);
        }
        for (Integer id : groupFixtures) {
            jdbcTemplate.update("DELETE FROM system.exam_body_group WHERE id = ?", id);
        }
    }

    @Test
    void folderCreateStoresTheAnchorAndTheTreeEchoesBodyIdAndBodyName() throws Exception {
        long ts = System.currentTimeMillis();
        String token = fullPermToken();
        int group = createGroup("CT", "ut组_锚_" + ts);
        int body = createBody(group, "CT", "ut_exb_锚部位_" + ts, null);
        int folder = createFolder(token, "ut模板目录_锚_" + ts, body);

        assertEquals(body, jdbcTemplate.queryForObject(
                "SELECT body_id FROM system.rep_temp WHERE id = ?", Integer.class, folder),
                "the create must store the anchor verbatim");

        JsonNode tree = parse(exchangeJson(HttpMethod.GET,
                TEMP_URL + "/tree?modality=CT&type=1", null, token));
        JsonNode node = findNode(tree.path("data"), folder);
        assertEquals(body, node.path("bodyId").asInt(-1),
                "the tree folder node must echo the anchor id: " + node);
        assertEquals("ut_exb_锚部位_" + ts, node.path("bodyName").asText(),
                "bodyName must resolve server-side from exam_body.name: " + node);

        // An unbound sibling folder echoes null for both.
        int bare = createFolder(token, "ut模板目录_锚裸_" + ts, null);
        tree = parse(exchangeJson(HttpMethod.GET,
                TEMP_URL + "/tree?modality=CT&type=1", null, token));
        JsonNode bareNode = findNode(tree.path("data"), bare);
        assertTrue(bareNode.path("bodyId").isNull(),
                "an unbound folder's bodyId echoes null: " + bareNode);
        assertTrue(bareNode.path("bodyName").isNull(),
                "an unbound folder's bodyName echoes null: " + bareNode);

        // A template node carries NEITHER key (the anchor is folder-only).
        int temp = createTemplate(token, "ut模板_锚_" + ts, folder);
        JsonNode tempNode = findNode(tree.path("data"), temp);
        assertTrue(tempNode.path("bodyId").isMissingNode(),
                "a template tree node must not carry bodyId: " + tempNode);
        assertTrue(tempNode.path("bodyName").isMissingNode(),
                "a template tree node must not carry bodyName: " + tempNode);

        // The page rows (templates) carry the fields null - they never anchor.
        JsonNode page = parse(exchangeJson(HttpMethod.GET,
                TEMP_URL + "/page?modality=CT&type=1&upId=" + folder, null, token));
        assertEquals(1, page.path("data").path("total").asLong(-1),
                "the fixture template must be the page's only row: " + page);
        JsonNode row = page.path("data").path("records").get(0);
        assertTrue(row.path("bodyId").isNull(),
                "a template's page payload carries bodyId null: " + row);
        assertTrue(row.path("bodyName").isNull(),
                "a template's page payload carries bodyName null: " + row);
    }

    @Test
    void fullReplaceUpdateRebindsAndNullBodyIdUnbinds() throws Exception {
        long ts = System.currentTimeMillis();
        String token = fullPermToken();
        int group = createGroup("CT", "ut组_锚改_" + ts);
        int body = createBody(group, "CT", "ut_exb_锚改_" + ts, null);
        int other = createBody(group, "CT", "ut_exb_锚改乙_" + ts, null);
        int folder = createFolder(token, "ut模板目录_锚改_" + ts, body);

        // Full-replace KEEPING the anchor: the request carries bodyId again.
        ResponseEntity<String> rebind = exchangeJson(HttpMethod.PUT,
                TEMP_URL + "/" + folder,
                body("{\"modality\":\"CT\",\"flag\":0,\"name\":\"ut模板目录_锚改2_"
                        + ts + "\",\"bodyId\":" + other + "}"), token);
        assertEquals("200", parse(rebind).path("code").asText(),
                "an update carrying bodyId must rebind cleanly: " + rebind);
        assertEquals(other, jdbcTemplate.queryForObject(
                "SELECT body_id FROM system.rep_temp WHERE id = ?", Integer.class, folder),
                "an update carrying bodyId rebinds the anchor");

        // EXPLICIT null bodyId clears it (a normal full-replace update, never a refusal).
        ResponseEntity<String> cleared = exchangeJson(HttpMethod.PUT,
                TEMP_URL + "/" + folder,
                body("{\"modality\":\"CT\",\"flag\":0,\"name\":\"ut模板目录_锚改3_"
                        + ts + "\",\"bodyId\":null}"), token);
        assertEquals("200", parse(cleared).path("code").asText(),
                "a null bodyId update must succeed: " + cleared);
        assertNull(jdbcTemplate.queryForObject(
                "SELECT body_id FROM system.rep_temp WHERE id = ?", Integer.class, folder),
                "a null bodyId must unbind the folder");

        // Re-anchor, then an update WITHOUT the key also clears (full-replace semantics).
        ResponseEntity<String> reanchored = exchangeJson(HttpMethod.PUT,
                TEMP_URL + "/" + folder,
                body("{\"modality\":\"CT\",\"flag\":0,\"name\":\"ut模板目录_锚改4_"
                        + ts + "\",\"bodyId\":" + body + "}"), token);
        assertEquals("200", parse(reanchored).path("code").asText(),
                "the re-anchor update must succeed: " + reanchored);
        assertEquals(body, jdbcTemplate.queryForObject(
                "SELECT body_id FROM system.rep_temp WHERE id = ?", Integer.class, folder),
                "the re-anchor must store");
        ResponseEntity<String> absent = exchangeJson(HttpMethod.PUT,
                TEMP_URL + "/" + folder,
                body("{\"modality\":\"CT\",\"flag\":0,\"name\":\"ut模板目录_锚改5_"
                        + ts + "\"}"), token);
        assertEquals("200", parse(absent).path("code").asText(),
                "an absent bodyId update must succeed: " + absent);
        assertNull(jdbcTemplate.queryForObject(
                "SELECT body_id FROM system.rep_temp WHERE id = ?", Integer.class, folder),
                "an absent bodyId must unbind (full-replace PUT semantics)");

        // The cleared folder echoes null in the tree.
        JsonNode tree = parse(exchangeJson(HttpMethod.GET,
                TEMP_URL + "/tree?modality=CT&type=1", null, token));
        JsonNode node = findNode(tree.path("data"), folder);
        assertTrue(node.path("bodyId").isNull(), "the unbound folder echoes null");
        assertTrue(node.path("bodyName").isNull(), "the unbound folder echoes null");
    }

    @Test
    void templateRowRefusesABodyAnchorContentFree() throws Exception {
        long ts = System.currentTimeMillis();
        String token = fullPermToken();
        int group = createGroup("CT", "ut组_锚拒板_" + ts);
        int body = createBody(group, "CT", "ut_exb_锚拒板_" + ts, null);
        int folder = createFolder(token, "ut模板目录_锚拒板_" + ts, null);

        // CREATE route: a template row (flag=1) sending bodyId refuses and inserts NOTHING.
        ResponseEntity<String> created = exchangeJson(HttpMethod.POST, TEMP_URL,
                body("{\"type\":1,\"modality\":\"CT\",\"flag\":1,\"upId\":" + folder
                        + ",\"name\":\"ut模板_锚拒板_" + ts + "\",\"bodyId\":" + body + "}"),
                token);
        assertEquals("A0400", parse(created).path("code").asText(),
                "a template row must refuse a body anchor: " + created);
        assertEquals(0, countByName("ut模板_锚拒板_" + ts),
                "the refused create must not insert any row");

        // UPDATE route: the refusal leaves the row untouched.
        int temp = createTemplate(token, "ut模板_锚拒板改_" + ts, folder);
        ResponseEntity<String> updated = exchangeJson(HttpMethod.PUT,
                TEMP_URL + "/" + temp,
                body("{\"modality\":\"CT\",\"flag\":1,\"upId\":" + folder
                        + ",\"name\":\"ut模板_锚拒板改乙_" + ts + "\",\"bodyId\":" + body + "}"),
                token);
        assertEquals("A0400", parse(updated).path("code").asText(),
                "a template row update must refuse a body anchor: " + updated);
        Map<String, Object> stored = jdbcTemplate.queryForMap(
                "SELECT name, body_id FROM system.rep_temp WHERE id = ?", temp);
        assertEquals("ut模板_锚拒板改_" + ts, stored.get("name"),
                "the refused update must not mutate the row");
        assertNull(stored.get("body_id"), "the refused update must not bind an anchor");
    }

    @Test
    void privateRowRefusesABodyAnchorContentFree() throws Exception {
        long ts = System.currentTimeMillis();
        String token = fullPermToken();
        int group = createGroup("CT", "ut组_锚拒私_" + ts);
        int body = createBody(group, "CT", "ut_exb_锚拒私_" + ts, null);

        // CREATE route: a private row (type=2) sending bodyId refuses and inserts NOTHING.
        ResponseEntity<String> created = exchangeJson(HttpMethod.POST, TEMP_URL,
                body("{\"type\":2,\"modality\":\"CT\",\"flag\":0,\"name\":\"ut模板目录_锚拒私_"
                        + ts + "\",\"bodyId\":" + body + "}"), token);
        assertEquals("A0400", parse(created).path("code").asText(),
                "a private row must refuse a body anchor: " + created);
        assertEquals(0, countByName("ut模板目录_锚拒私_" + ts),
                "the refused create must not insert any row");

        // UPDATE route on an existing private folder: refuse, row untouched.
        int privFolder = createPrivateFolder(token, "ut模板目录_锚拒私改_" + ts);
        ResponseEntity<String> updated = exchangeJson(HttpMethod.PUT,
                TEMP_URL + "/" + privFolder,
                body("{\"modality\":\"CT\",\"flag\":0,\"name\":\"ut模板目录_锚拒私改乙_"
                        + ts + "\",\"bodyId\":" + body + "}"), token);
        assertEquals("A0400", parse(updated).path("code").asText(),
                "a private row update must refuse a body anchor: " + updated);
        Map<String, Object> stored = jdbcTemplate.queryForMap(
                "SELECT name, body_id FROM system.rep_temp WHERE id = ?", privFolder);
        assertEquals("ut模板目录_锚拒私改_" + ts, stored.get("name"),
                "the refused update must not mutate the row");
        assertNull(stored.get("body_id"), "the refused update must not bind an anchor");
    }

    @Test
    void otherModalityBodyRefusesContentFree() throws Exception {
        long ts = System.currentTimeMillis();
        String token = fullPermToken();
        int ctGroup = createGroup("CT", "ut组_锚异甲_" + ts);
        createBody(ctGroup, "CT", "ut_exb_锚异甲_" + ts, null);
        int mrGroup = createGroup("MR", "ut组_锚异乙_" + ts);
        int mrBody = createBody(mrGroup, "MR", "ut_exb_锚异乙_" + ts, null);

        // CREATE route: an enabled body of ANOTHER modality refuses.
        ResponseEntity<String> created = exchangeJson(HttpMethod.POST, TEMP_URL,
                body("{\"type\":1,\"modality\":\"CT\",\"flag\":0,\"name\":\"ut模板目录_锚异_"
                        + ts + "\",\"bodyId\":" + mrBody + "}"), token);
        assertEquals("A0400", parse(created).path("code").asText(),
                "a body of another modality must refuse: " + created);
        assertEquals(0, countByName("ut模板目录_锚异_" + ts),
                "the refused create must not insert any row");

        // UPDATE route on a live CT folder: refuse, row untouched.
        int folder = createFolder(token, "ut模板目录_锚异改_" + ts, null);
        ResponseEntity<String> updated = exchangeJson(HttpMethod.PUT,
                TEMP_URL + "/" + folder,
                body("{\"modality\":\"CT\",\"flag\":0,\"name\":\"ut模板目录_锚异改乙_"
                        + ts + "\",\"bodyId\":" + mrBody + "}"), token);
        assertEquals("A0400", parse(updated).path("code").asText(),
                "a body of another modality must refuse on update: " + updated);
        assertEquals("ut模板目录_锚异改_" + ts, jdbcTemplate.queryForObject(
                "SELECT name FROM system.rep_temp WHERE id = ?", String.class, folder),
                "the refused update must not mutate the row");
    }

    @Test
    void disabledBodyRefusesContentFree() throws Exception {
        long ts = System.currentTimeMillis();
        String token = fullPermToken();
        int group = createGroup("CT", "ut组_锚停_" + ts);
        int body = createBody(group, "CT", "ut_exb_锚停_" + ts, null);
        jdbcTemplate.update("UPDATE system.exam_body SET enable = 0 WHERE id = ?", body);

        // CREATE route: a DISABLED body of the right modality refuses.
        ResponseEntity<String> created = exchangeJson(HttpMethod.POST, TEMP_URL,
                body("{\"type\":1,\"modality\":\"CT\",\"flag\":0,\"name\":\"ut模板目录_锚停_"
                        + ts + "\",\"bodyId\":" + body + "}"), token);
        assertEquals("A0400", parse(created).path("code").asText(),
                "a disabled body must refuse: " + created);
        assertEquals(0, countByName("ut模板目录_锚停_" + ts),
                "the refused create must not insert any row");

        // UPDATE route on a live CT folder: refuse, row untouched.
        int folder = createFolder(token, "ut模板目录_锚停改_" + ts, null);
        ResponseEntity<String> updated = exchangeJson(HttpMethod.PUT,
                TEMP_URL + "/" + folder,
                body("{\"modality\":\"CT\",\"flag\":0,\"name\":\"ut模板目录_锚停改乙_"
                        + ts + "\",\"bodyId\":" + body + "}"), token);
        assertEquals("A0400", parse(updated).path("code").asText(),
                "a disabled body must refuse on update: " + updated);
        assertEquals("ut模板目录_锚停改_" + ts, jdbcTemplate.queryForObject(
                "SELECT name FROM system.rep_temp WHERE id = ?", String.class, folder),
                "the refused update must not mutate the row");
    }

    @Test
    void unknownBodyIdRefusesContentFree() throws Exception {
        long ts = System.currentTimeMillis();
        String token = fullPermToken();

        ResponseEntity<String> created = exchangeJson(HttpMethod.POST, TEMP_URL,
                body("{\"type\":1,\"modality\":\"CT\",\"flag\":0,\"name\":\"ut模板目录_锚无_"
                        + ts + "\",\"bodyId\":2147482000}"), token);
        assertEquals("A0400", parse(created).path("code").asText(),
                "an unknown body id must refuse: " + created);
        assertEquals(0, countByName("ut模板目录_锚无_" + ts),
                "the refused create must not insert any row");

        int folder = createFolder(token, "ut模板目录_锚无改_" + ts, null);
        ResponseEntity<String> updated = exchangeJson(HttpMethod.PUT,
                TEMP_URL + "/" + folder,
                body("{\"modality\":\"CT\",\"flag\":0,\"name\":\"ut模板目录_锚无改乙_"
                        + ts + "\",\"bodyId\":2147482000}"), token);
        assertEquals("A0400", parse(updated).path("code").asText(),
                "an unknown body id must refuse on update: " + updated);
        assertEquals("ut模板目录_锚无改_" + ts, jdbcTemplate.queryForObject(
                "SELECT name FROM system.rep_temp WHERE id = ?", String.class, folder),
                "the refused update must not mutate the row");
    }

    // ===================== fixture + call helpers =====================

    private int countByName(String name) {
        Integer rows = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM system.rep_temp WHERE name = ?", Integer.class, name);
        return rows == null ? 0 : rows;
    }

    private int createGroup(String modality, String name) throws Exception {
        ResponseEntity<String> created = exchangeJson(HttpMethod.POST, GROUPS_URL,
                body("{\"modality\":\"" + modality + "\",\"name\":\"" + name
                        + "\",\"sort\":1,\"enable\":1}"), fullPermToken());
        JsonNode createdBody = parse(created);
        assertEquals("200", createdBody.path("code").asText(),
                "the fixture group must create cleanly: " + created);
        int id = createdBody.path("data").asInt(-1);
        groupFixtures.add(id);
        return id;
    }

    private int createBody(int groupId, String modality, String name, Integer upId)
            throws Exception {
        String payload = "{\"modality\":\"" + modality + "\",\"groupId\":" + groupId
                + (upId != null ? ",\"upId\":" + upId : "")
                + ",\"name\":\"" + name + "\",\"code\":\"" + name + "\",\"enable\":1}";
        ResponseEntity<String> created = exchangeJson(HttpMethod.POST, BODIES_URL,
                body(payload), fullPermToken());
        JsonNode createdBody = parse(created);
        assertEquals("200", createdBody.path("code").asText(),
                "the fixture body must create cleanly: " + created);
        int id = createdBody.path("data").asInt(-1);
        bodyFixtures.add(id);
        return id;
    }

    private int createFolder(String token, String name, Integer bodyId) throws Exception {
        ResponseEntity<String> created = exchangeJson(HttpMethod.POST, TEMP_URL,
                body("{\"type\":1,\"modality\":\"CT\",\"flag\":0,\"name\":\"" + name + "\""
                        + (bodyId != null ? ",\"bodyId\":" + bodyId : "") + "}"), token);
        JsonNode createdBody = parse(created);
        assertEquals("200", createdBody.path("code").asText(),
                "the fixture folder must create cleanly: " + created);
        int id = createdBody.path("data").asInt(-1);
        tempFixtures.add(id);
        return id;
    }

    private int createPrivateFolder(String token, String name) throws Exception {
        ResponseEntity<String> created = exchangeJson(HttpMethod.POST, TEMP_URL,
                body("{\"type\":2,\"modality\":\"CT\",\"flag\":0,\"name\":\"" + name + "\"}"),
                token);
        JsonNode createdBody = parse(created);
        assertEquals("200", createdBody.path("code").asText(),
                "the fixture private folder must create cleanly: " + created);
        int id = createdBody.path("data").asInt(-1);
        tempFixtures.add(id);
        return id;
    }

    private int createTemplate(String token, String name, int upId) throws Exception {
        ResponseEntity<String> created = exchangeJson(HttpMethod.POST, TEMP_URL,
                body("{\"type\":1,\"modality\":\"CT\",\"flag\":1,\"upId\":" + upId
                        + ",\"name\":\"" + name + "\"}"), token);
        JsonNode createdBody = parse(created);
        assertEquals("200", createdBody.path("code").asText(),
                "the fixture template must create cleanly: " + created);
        int id = createdBody.path("data").asInt(-1);
        tempFixtures.add(id);
        return id;
    }

    /** Folder/template node finder over the nested tree (missing-node sentinel). */
    private JsonNode findNode(JsonNode nodes, int id) {
        for (JsonNode node : nodes) {
            if (node.path("id").asInt(-1) == id) {
                return node;
            }
            JsonNode child = findNode(node.path("children"), id);
            if (!child.isMissingNode()) {
                return child;
            }
        }
        return nodes.path(0).path("__missing__");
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
