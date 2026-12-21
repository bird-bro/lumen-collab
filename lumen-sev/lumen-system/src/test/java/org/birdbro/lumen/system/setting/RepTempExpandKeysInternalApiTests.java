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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The internal expand-keys read proof (us-template-body-expand-sev batch 2, task 3.1;
 * spec delta exam-setting "Template Expand Keys (Internal)"): the machine-facing
 * {@code GET /api/v1/setting/internal/rep-temps/expand-keys} answers the DISTINCT
 * public folder ids to expand (design D4) - folders bound to the items' body anchors
 * (own body ∪ the {@code exam_body.up_id} ancestor chain) plus their folder-ancestor
 * chain and their immediate child FOLDERS; dangling item ids are skipped, no-hit and
 * empty input answer the honest EMPTY list, and a folder of ANOTHER modality never
 * rides. Machine call: X-Internal-Key, NO JWT (the {@code AuthRepTempInternalApiTests}
 * idiom). Timestamped fixtures freed per test by the AFTER-EACH net in FK order
 * (items, anchored rep_temp rows BEFORE their ut_exb_ bodies - the class sweep now
 * deletes rep_temp before bodies too); real rows never take these prefixes.
 *
 * @author birdbro
 */
class RepTempExpandKeysInternalApiTests extends SettingIntegrationTestBase {

    private static final String EXPAND_KEYS_URL =
            "/api/v1/setting/internal/rep-temps/expand-keys";
    private static final String TEMP_URL = "/api/v1/setting/rep-temps";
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

    /** FK-safe per-test residue net: items, temp rows, bodies, groups. */
    private final List<Integer> itemFixtures = new ArrayList<>();
    private final List<Integer> tempFixtures = new ArrayList<>();
    private final List<Integer> bodyFixtures = new ArrayList<>();
    private final List<Integer> groupFixtures = new ArrayList<>();

    @AfterEach
    void hardDeleteFixtures() {
        for (Integer id : itemFixtures) {
            jdbcTemplate.update("DELETE FROM system.exam_item WHERE id = ?", id);
        }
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
    void hitByOwnBodyAnswersTheBoundFolder() throws Exception {
        long ts = System.currentTimeMillis();
        int group = createGroup("CT", "ut组_展开_" + ts);
        int body = createBody(group, "CT", "ut_exb_展开部位_" + ts, null);
        int folder = createFolder("ut模板目录_展开_" + ts, null, body);
        int item = insertItem("CT", body);

        List<Integer> keys = expandKeys("CT", String.valueOf(item));
        assertEquals(List.of(folder), keys,
                "the folder bound to the item's own body rides the expansion");
    }

    @Test
    void hitByAncestorBodyCoversTheChildBodyItems() throws Exception {
        long ts = System.currentTimeMillis();
        int group = createGroup("CT", "ut组_展开祖_" + ts);
        int parent = createBody(group, "CT", "ut_exb_展开父部位_" + ts, null);
        int child = createBody(group, "CT", "ut_exb_展开子部位_" + ts, parent);
        int folder = createFolder("ut模板目录_展开祖_" + ts, null, parent);
        int item = insertItem("CT", child);

        List<Integer> keys = expandKeys("CT", String.valueOf(item));
        assertEquals(List.of(folder), keys,
                "a folder bound to a PARENT body covers the child-body items (the "
                        + "walk-up parity)");
    }

    @Test
    void folderAncestorChainAndImmediateChildFoldersRide() throws Exception {
        long ts = System.currentTimeMillis();
        int group = createGroup("CT", "ut组_展开链_" + ts);
        int body = createBody(group, "CT", "ut_exb_展开链部位_" + ts, null);
        int root = createFolder("ut模板目录_展开根_" + ts, null, null);
        int mid = createFolder("ut模板目录_展开中_" + ts, root, null);
        int hit = createFolder("ut模板目录_展开中命中_" + ts, mid, body);
        int child = createFolder("ut模板目录_展开子_" + ts, hit, null);
        int grandChild = createFolder("ut模板目录_展开孙_" + ts, child, null);
        int template = createTemplate("ut模板_展开_" + ts, hit);
        int item = insertItem("CT", body);

        List<Integer> keys = expandKeys("CT", String.valueOf(item));
        assertEquals(List.of(root, mid, hit, child), keys,
                "the hit folder rides with its FULL folder-ancestor chain and its "
                        + "immediate child folders only - a grandchild folder and a "
                        + "child template never ride: " + keys);
    }

    @Test
    void danglingItemIdsAreSkippedNeverErrored() throws Exception {
        long ts = System.currentTimeMillis();
        int group = createGroup("CT", "ut组_展开悬_" + ts);
        int body = createBody(group, "CT", "ut_exb_展开悬部位_" + ts, null);
        int folder = createFolder("ut模板目录_展开悬_" + ts, null, body);
        int item = insertItem("CT", body);

        List<Integer> mixed = expandKeys("CT", item + ",2147482000");
        assertEquals(List.of(folder), mixed,
                "a dangling id is skipped and the live hit survives, never an error");
    }

    @Test
    void noAnchorHitAnswersTheEmptyList() throws Exception {
        long ts = System.currentTimeMillis();
        int group = createGroup("CT", "ut组_展开空_" + ts);
        int body = createBody(group, "CT", "ut_exb_展开空部位_" + ts, null);
        int item = insertItem("CT", body);

        List<Integer> keys = expandKeys("CT", String.valueOf(item));
        assertTrue(keys.isEmpty(),
                "no bound folder answers the honest EMPTY list, never an error");
    }

    @Test
    void emptyItemIdsAnswerTheEmptyList() throws Exception {
        List<Integer> keys = expandKeys("CT", "");
        assertTrue(keys.isEmpty(),
                "empty itemIds answer the EMPTY list, never an error");
    }

    @Test
    void otherModalityFoldersNeverRideTheExpansion() throws Exception {
        long ts = System.currentTimeMillis();
        int group = createGroup("CT", "ut组_展开异_" + ts);
        int body = createBody(group, "CT", "ut_exb_展开异部位_" + ts, null);
        int folder = createFolder("ut模板目录_展开异CT_" + ts, null, body);
        // the cross-modality bind can only exist through direct seeding - the console
        // anchor guard refuses it (the batch-1 other-modality refusal)
        insertForeignModalityFolder("ut模板目录_展开异MR_" + ts, body);
        int item = insertItem("CT", body);

        List<Integer> keys = expandKeys("CT", String.valueOf(item));
        assertEquals(List.of(folder), keys,
                "a folder of ANOTHER modality never rides the modality-scoped expansion");
    }

    // ===================== fixture + call helpers =====================

    /**
     * The keyed internal expand-keys call: X-Internal-Key, NEVER JWT (machine read).
     * Asserts the 200 envelope and that {@code data} is a real array (empty, not null,
     * on the degrade faces) before mapping the ids.
     */
    private List<Integer> expandKeys(String modality, String itemIdsCsv) throws Exception {
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Internal-Key", INTERNAL_KEY);
        ResponseEntity<String> response = restTemplate.exchange(
                EXPAND_KEYS_URL + "?modality=" + modality + "&itemIds=" + itemIdsCsv,
                HttpMethod.GET, new HttpEntity<>(null, headers), String.class);
        JsonNode envelope = parse(response);
        assertEquals("200", envelope.path("code").asText(),
                "the expand-keys read must answer 200 (the degrade is an EMPTY list, "
                        + "never an error): " + envelope);
        assertTrue(envelope.path("data").isArray(),
                "the answer must ride a real array (never null): " + envelope);
        List<Integer> keys = new ArrayList<>();
        for (JsonNode key : envelope.path("data")) {
            keys.add(key.asInt(-1));
        }
        return keys;
    }

    /** Seeds one exam_item row (ut_exi_ sweep family) anchored on the body. */
    private int insertItem(String modality, int bodyId) {
        String code = "ut_exi_展开项_" + System.nanoTime();
        int id = jdbcTemplate.queryForObject(
                "INSERT INTO system.exam_item (modality, exam, code, body_id) "
                        + "VALUES (?, ?, ?, ?) RETURNING id",
                Integer.class, modality, code, code, bodyId);
        itemFixtures.add(id);
        return id;
    }

    /** Seeds one cross-modality public folder on the body (console guard refuses the bind). */
    private int insertForeignModalityFolder(String name, int bodyId) {
        int id = jdbcTemplate.queryForObject(
                "INSERT INTO system.rep_temp (type, modality, flag, name, body_id) "
                        + "VALUES (1, 'MR', 0, ?, ?) RETURNING id",
                Integer.class, name, bodyId);
        tempFixtures.add(id);
        return id;
    }

    private int createGroup(String modality, String name) throws Exception {
        ResponseEntity<String> created = exchangeJson(HttpMethod.POST, GROUPS_URL,
                "{\"modality\":\"" + modality + "\",\"name\":\"" + name
                        + "\",\"sort\":1,\"enable\":1}");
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
        ResponseEntity<String> created = exchangeJson(HttpMethod.POST, BODIES_URL, payload);
        JsonNode createdBody = parse(created);
        assertEquals("200", createdBody.path("code").asText(),
                "the fixture body must create cleanly: " + created);
        int id = createdBody.path("data").asInt(-1);
        bodyFixtures.add(id);
        return id;
    }

    /** One public CT folder node (flag=0), optionally parented and body-anchored. */
    private int createFolder(String name, Integer upId, Integer bodyId) throws Exception {
        String payload = "{\"type\":1,\"modality\":\"CT\",\"flag\":0,\"name\":\"" + name + "\""
                + (upId != null ? ",\"upId\":" + upId : "")
                + (bodyId != null ? ",\"bodyId\":" + bodyId : "") + "}";
        ResponseEntity<String> created = exchangeJson(HttpMethod.POST, TEMP_URL, payload);
        JsonNode createdBody = parse(created);
        assertEquals("200", createdBody.path("code").asText(),
                "the fixture folder must create cleanly: " + created);
        int id = createdBody.path("data").asInt(-1);
        tempFixtures.add(id);
        return id;
    }

    private int createTemplate(String name, int upId) throws Exception {
        ResponseEntity<String> created = exchangeJson(HttpMethod.POST, TEMP_URL,
                "{\"type\":1,\"modality\":\"CT\",\"flag\":1,\"upId\":" + upId
                        + ",\"name\":\"" + name + "\"}");
        JsonNode createdBody = parse(created);
        assertEquals("200", createdBody.path("code").asText(),
                "the fixture template must create cleanly: " + created);
        int id = createdBody.path("data").asInt(-1);
        tempFixtures.add(id);
        return id;
    }

    /** A console call behind the minted full-perm JWT (fixture seeding only). */
    private ResponseEntity<String> exchangeJson(HttpMethod method, String url, String json) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set(AUTH_HEADER, "Bearer " + fullPermToken());
        return restTemplate.exchange(url, method, new HttpEntity<>(json, headers),
                String.class);
    }

    private JsonNode parse(ResponseEntity<String> response) throws Exception {
        assertTrue(response.getBody() != null, "every call must carry an envelope body");
        return objectMapper.readTree(response.getBody());
    }
}
