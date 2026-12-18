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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The INTERNAL report-template reads proof (us-report-workflow-sev batch 4, task 4.1;
 * design decision 4): the machine-facing setting family under
 * {@code /api/v1/setting/internal/rep-temps/**} is X-Internal-Key guarded (the
 * {@code AuthExamItemInternalApiTests} idiom - NO JWT; the machine read carries no
 * session identity, so the PRIVATE owner-bound scope is structurally unreachable and
 * the tree answers the PUBLIC rows only), the tree answers the nested public nodes
 * with the content summary (节计数 on the leaves, null on folders/prose rows), and the
 * content read answers the skeleton source for TEMPLATE rows only - missing /
 * deleted / private / folder / prose rows answer {@code data = null}, the omission IS
 * the degrade (the consumer fail-closes on it). Console fixtures ride the
 * {@code ut模板目录_}/{@code ut模板_} sweep prefixes; timestamped, hard-deleted by the
 * base's residue sweep (user ruling 2026-11-07).
 *
 * @author birdbro
 */
class AuthRepTempInternalApiTests extends SettingIntegrationTestBase {

    private static final String INTERNAL_TREE_URL =
            "/api/v1/setting/internal/rep-temps/tree";
    private static final String INTERNAL_CONTENT_URL =
            "/api/v1/setting/internal/rep-temps";
    private static final String TEMP_URL = "/api/v1/setting/rep-temps";
    private static final String PERSONAL_TREE_URL =
            "/api/v1/setting/internal/rep-temps/personal/tree";
    private static final String PERSONAL_CONTENT_URL =
            "/api/v1/setting/internal/rep-temps/personal";
    private static final String PERSONAL_URL =
            "/api/v1/setting/internal/rep-temps/personal";

    /** The test key both sides agree on (application-test.yml, the /issue family). */
    private static final String INTERNAL_KEY = "nr-tests-internal-key";

    /**
     * The structured-content fixture body (the v3 measurement skeleton: two sections
     * - a two-sided range measure, a text normal, a single-sided range).
     */
    private static final String CONTENT_JSON = "{"
            + "\"version\":3,"
            + "\"sections\":["
            + "{\"name\":\"心脏\",\"measures\":["
            + "{\"code\":\"AO\",\"label\":\"主动脉根部内径\",\"unit\":\"mm\","
            + "\"normal\":{\"kind\":\"range\",\"min\":19,\"max\":40}},"
            + "{\"label\":\"左房内径\",\"unit\":\"mm\","
            + "\"normal\":{\"kind\":\"text\",\"text\":\"阴性\"}}"
            + "]},"
            + "{\"name\":\"肝脏\",\"measures\":["
            + "{\"label\":\"肝脏大小\",\"normal\":{\"kind\":\"range\",\"min\":null,\"max\":5}}"
            + "]}"
            + "]}";

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void keyedInternalTreeAnswersThePublicTreeWithSectionCounts() throws Exception {
        long ts = System.currentTimeMillis();
        int folder = createTemp(1, null, "ut模板目录_内读_" + ts, null, null);
        int leaf = createTemp(1, folder, "ut模板_内读_" + ts, CONTENT_JSON, null);
        int privateLeaf = createTemp(2, null, "ut模板_内读私_" + ts, CONTENT_JSON, null);
        try {
            JsonNode data = parse(exchangeInternal(
                    INTERNAL_TREE_URL + "?modality=US", INTERNAL_KEY));
            assertEquals("200", data.path("code").asText(),
                    "the internal tree read must answer 200: " + data);
            JsonNode roots = data.path("data");
            assertTrue(roots.size() >= 1, "the public folder rides the roots");
            JsonNode folderNode = findNode(roots, folder);
            assertTrue(folderNode.isObject(),
                    "the created public folder answers on the internal tree: " + roots);
            assertEquals(0, folderNode.path("flag").asInt(-1), "the folder flag round-trips");
            assertTrue(folderNode.path("sectionCount").isNull()
                            || folderNode.path("sectionCount").isMissingNode(),
                    "a folder carries no section count");
            assertEquals(1, folderNode.path("children").size(),
                    "the folder nests its public leaf");
            JsonNode leafNode = folderNode.path("children").get(0);
            assertEquals(leaf, leafNode.path("id").asInt(-1), "the leaf id round-trips");
            assertEquals(1, leafNode.path("flag").asInt(-1), "the leaf flag round-trips");
            assertEquals(2, leafNode.path("sectionCount").asInt(-1),
                    "the leaf carries the content summary 节计数 (2 sections)");
            assertTrue(findNode(roots, privateLeaf).isMissingNode(),
                    "the PRIVATE owner-bound leaf never rides the machine tree (no "
                            + "session identity exists on the internal call)");
        } finally {
            hardDeleteTemp(folder, leaf, privateLeaf);
        }
    }

    @Test
    void keyedInternalContentAnswersTheSkeletonSourceAndThePair() throws Exception {
        long ts = System.currentTimeMillis();
        int leaf = createTemp(1, null, "ut模板_内容_" + ts, CONTENT_JSON,
                "固定节内所见文本", "固定全局意见文本");
        try {
            JsonNode data = parse(exchangeInternal(
                    INTERNAL_CONTENT_URL + "/" + leaf + "/content", INTERNAL_KEY));
            assertEquals("200", data.path("code").asText(),
                    "the internal content read must answer 200: " + data);
            JsonNode content = data.path("data");
            assertEquals(leaf, content.path("id").asInt(-1), "the id round-trips");
            assertEquals("ut模板_内容_" + ts, content.path("name").asText(),
                    "the template name round-trips");
            assertEquals(3, content.path("version").asInt(-1),
                    "the TEMPLATE content version (v3) round-trips - the consumer maps "
                            + "it into the REPORT v1 skeleton");
            assertEquals(2, content.path("sections").size(), "the sections round-trip");
            // rep-temp-content-v3: the prose pair rides the contract (additive) - the
            // apply backfills the writing surface's 影像学所见/影像学意见 from it.
            assertEquals("固定节内所见文本", content.path("finding").asText(),
                    "the template's finding column rides the internal content");
            assertEquals("固定全局意见文本", content.path("impression").asText(),
                    "the template's impression column rides the internal content");
            JsonNode ao = content.path("sections").get(0).path("measures").get(0);
            assertEquals("AO", ao.path("code").asText(), "the measure code round-trips");
            assertEquals("主动脉根部内径", ao.path("label").asText(),
                    "the measure label round-trips");
            assertEquals("mm", ao.path("unit").asText(), "the measure unit round-trips");
            assertEquals("range", ao.path("normal").path("kind").asText(),
                    "the normal kind round-trips");
            assertEquals("19", ao.path("normal").path("min").asText(),
                    "the normal min round-trips");
            assertEquals("40", ao.path("normal").path("max").asText(),
                    "the normal max round-trips");
        } finally {
            hardDeleteTemp(null, leaf, null);
        }
    }

    @Test
    void internalContentOmitsDeadPrivateFolderAndProseRows() throws Exception {
        // the omission IS the degrade: only TEMPLATE rows with structured content
        // answer - everything else answers data = null and the consumer fail-closes
        long ts = System.currentTimeMillis();
        int folder = createTemp(1, null, "ut模板目录_省略_" + ts, null, null);
        int prose = createTemp(1, null, "ut模板_散文省略_" + ts, null, "散文所见");
        int privateLeaf = createTemp(2, null, "ut模板_省略私_" + ts, CONTENT_JSON, null);
        int dead = createTemp(1, null, "ut模板_省略死_" + ts, CONTENT_JSON, null);
        exchangeWithToken(HttpMethod.DELETE, TEMP_URL + "/" + dead, null, fullPermToken());
        try {
            int[] omitted = {folder, prose, privateLeaf, dead, 999999999};
            for (int id : omitted) {
                JsonNode data = parse(exchangeInternal(
                        INTERNAL_CONTENT_URL + "/" + id + "/content", INTERNAL_KEY));
                // a NULL controller return rides the house void envelope (code 204,
                // data null - the GlobalResponseAdvice void shape, the batch-3 pool
                // delete's precedent); the consumer fail-closes on the null data
                assertEquals("204", data.path("code").asText(),
                        "the omission answers the house void envelope: " + data);
                assertTrue(data.path("data").isNull() || data.path("data").isMissingNode(),
                        "id " + id + " answers NO content (the omission IS the degrade)");
            }
        } finally {
            hardDeleteTemp(folder, prose, privateLeaf);
            hardDeleteTemp(null, dead, null);
        }
    }

    // ===================== personal internal endpoints =====================

    @Test
    void keyedPersonalTreeAnswersOnlyTheRequestedOwnersRows() throws Exception {
        long ts = System.currentTimeMillis();
        int folder = createTemp(2, null, "ut个人目录_内读_" + ts, null, null);
        int leaf = createTemp(2, folder, "ut个人模板_内读_" + ts, CONTENT_JSON, null);
        int foreign = insertForeignTemplate("ut个人模板_外人_" + ts);
        try {
            JsonNode data = parse(exchangeInternal(
                    PERSONAL_TREE_URL + "?modality=US&ownerUid=" + RUN_UID, INTERNAL_KEY));
            assertEquals("200", data.path("code").asText(),
                    "the personal tree read must answer 200: " + data);
            JsonNode roots = data.path("data");
            JsonNode folderNode = findNode(roots, folder);
            assertTrue(folderNode.isObject(),
                    "the owner's folder rides the personal roots: " + roots);
            assertEquals(1, folderNode.path("children").size(),
                    "the owner's structured leaf nests under its folder");
            assertEquals(2, folderNode.path("children").get(0).path("sectionCount").asInt(-1),
                    "the structured leaf carries its section count");
            assertTrue(findNode(roots, foreign).isMissingNode(),
                    "another owner's personal row never rides the tree");
        } finally {
            hardDeleteTemp(folder, leaf, foreign);
        }
    }

    @Test
    void keyedPersonalContentAnswersStructuredAndProseRowsOnlyForTheOwner() throws Exception {
        long ts = System.currentTimeMillis();
        int structured = createTemp(2, null, "ut个人模板_结构_" + ts, CONTENT_JSON,
                "个人固定所见", "个人固定意见");
        int prose = createTemp(2, null, "ut个人模板_散文_" + ts, null,
                "个人散文所见", "个人散文意见");
        int folder = createTemp(2, null, "ut个人目录_内容_" + ts, null, null);
        int dead = createTemp(2, null, "ut个人模板_死_" + ts, CONTENT_JSON, null);
        exchangeWithToken(HttpMethod.DELETE, TEMP_URL + "/" + dead, null, fullPermToken());
        try {
            JsonNode data = parse(exchangeInternal(
                    PERSONAL_CONTENT_URL + "/" + structured + "/content?ownerUid=" + RUN_UID,
                    INTERNAL_KEY));
            assertEquals("200", data.path("code").asText(),
                    "the owned structured content must answer 200: " + data);
            assertEquals(2, data.path("data").path("sections").size(),
                    "the structured sections round-trip");
            assertEquals("个人固定所见", data.path("data").path("finding").asText(),
                    "the structured row's prose pair rides the personal content");

            JsonNode proseData = parse(exchangeInternal(
                    PERSONAL_CONTENT_URL + "/" + prose + "/content?ownerUid=" + RUN_UID,
                    INTERNAL_KEY));
            assertEquals("200", proseData.path("code").asText(),
                    "the owned prose content must answer 200: " + proseData);
            assertEquals("个人散文所见", proseData.path("data").path("finding").asText(),
                    "the prose row backfills the report prose pair");
            assertTrue(proseData.path("data").path("sections").isNull()
                            || proseData.path("data").path("sections").isMissingNode(),
                    "a prose row carries no fabricated sections");

            int[] omitted = {folder, dead, 999999999};
            for (int id : omitted) {
                JsonNode omittedData = parse(exchangeInternal(
                        PERSONAL_CONTENT_URL + "/" + id + "/content?ownerUid=" + RUN_UID,
                        INTERNAL_KEY));
                assertEquals("204", omittedData.path("code").asText(),
                        "the personal omission answers the house void envelope: " + omittedData);
                assertTrue(omittedData.path("data").isNull()
                                || omittedData.path("data").isMissingNode(),
                        "id " + id + " answers NO personal content");
            }
        } finally {
            hardDeleteTemp(structured, prose, folder, dead);
        }
    }

    @Test
    void keyedPersonalCreateBindsTheOwnerAndValidatesParentAndContent() throws Exception {
        long ts = System.currentTimeMillis();
        int folder = createTemp(2, null, "ut个人目录_新建_" + ts, null, null);
        try {
            String sections = CONTENT_JSON.substring(CONTENT_JSON.indexOf('['),
                    CONTENT_JSON.lastIndexOf(']') + 1);
            String body = "{\"ownerUid\":" + RUN_UID + ",\"modality\":\"US\",\"upId\":" + folder
                    + ",\"name\":\"ut个人模板_新建_" + ts + "\","
                    + "\"finding\":\"新建所见\",\"impression\":\"新建意见\",\"sections\":"
                    + sections + "}";
            JsonNode data = parse(exchangeInternalPost(PERSONAL_URL, body, INTERNAL_KEY));
            assertEquals("200", data.path("code").asText(),
                    "the personal create must answer 200: " + data);
            int id = data.path("data").asInt(-1);
            assertTrue(id > 0, "the create response carries the new id");
            var row = jdbcTemplate.queryForMap(
                    "SELECT type, owner_uid, modality, flag, up_id, name, finding, impression, content "
                            + "FROM system.rep_temp WHERE id = ?", id);
            assertEquals(2, ((Number) row.get("type")).intValue(),
                    "the internal create always writes a PRIVATE row");
            assertEquals(RUN_UID, ((Number) row.get("owner_uid")).intValue(),
                    "the owner rides the machine request, not a session");
            assertEquals(1, ((Number) row.get("flag")).intValue(),
                    "the internal create always writes a TEMPLATE leaf");
            assertEquals(folder, ((Number) row.get("up_id")).intValue(),
                    "the selected folder round-trips");
            assertEquals("新建所见", row.get("finding"), "the prose pair rides the columns");
            assertTrue(row.get("content") != null, "the structured sections persist");

            int foreignFolder = insertForeignFolder("ut外人目录_新建_" + ts);
            try {
                String badParent = "{\"ownerUid\":" + RUN_UID + ",\"modality\":\"US\",\"upId\":"
                        + foreignFolder + ",\"name\":\"ut个人模板_坏父_" + ts + "\","
                        + "\"finding\":\"x\",\"impression\":\"y\"}";
                JsonNode refusal = parse(exchangeInternalPost(PERSONAL_URL, badParent,
                        INTERNAL_KEY));
                assertEquals("A0400", refusal.path("code").asText(),
                        "a foreign parent refuses the create: " + refusal);

                String emptySections = "{\"ownerUid\":" + RUN_UID + ",\"modality\":\"US\","
                        + "\"name\":\"ut个人模板_空节_" + ts + "\",\"sections\":[]}";
                JsonNode invalid = parse(exchangeInternalPost(PERSONAL_URL, emptySections,
                        INTERNAL_KEY));
                assertEquals("A0400", invalid.path("code").asText(),
                        "empty structured sections refuse the create: " + invalid);
            } finally {
                hardDeleteTemp(foreignFolder);
            }
        } finally {
            hardDeleteTemp(folder);
        }
    }

    @Test
    void keylessInternalRepTempsCallIsRefused401() throws Exception {
        // NO X-Internal-Key header - the guard refuses before the controller body runs
        ResponseEntity<String> response = exchangeInternal(
                INTERNAL_TREE_URL + "?modality=US", null);
        assertEquals(401, response.getStatusCodeValue(),
                "a keyless internal call must be refused 401: " + response);
        assertTrue(parse(response).path("code").asText("").startsWith("401"),
                "the refusal rides the unified 401 envelope");
        assertFalse(parse(response).path("data").isArray()
                        && parse(response).path("data").size() > 0,
                "no rows may ride a refused call");
    }

    /** Inserts one foreign-owned private folder for owner-scoping refusals. */
    private int insertForeignFolder(String name) {
        return jdbcTemplate.queryForObject(
                "INSERT INTO system.rep_temp (type, owner_uid, modality, flag, name, deleted) "
                        + "VALUES (2, ?, 'US', 0, ?, 0) RETURNING id",
                Integer.class, RUN_UID - 1, name);
    }

    /** Inserts one foreign-owned private structured template for tree exclusion. */
    private int insertForeignTemplate(String name) {
        return jdbcTemplate.queryForObject(
                "INSERT INTO system.rep_temp (type, owner_uid, modality, flag, name, content, deleted) "
                        + "VALUES (2, ?, 'US', 1, ?, ?::jsonb, 0) RETURNING id",
                Integer.class, RUN_UID - 1, name, CONTENT_JSON);
    }

    /** The internal-machine POST: keyed, NEVER JWT'd. */
    private ResponseEntity<String> exchangeInternalPost(String url, String json,
            String internalKey) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (internalKey != null) {
            headers.set("X-Internal-Key", internalKey);
        }
        return restTemplate.exchange(url, HttpMethod.POST, new HttpEntity<>(json, headers),
                String.class);
    }

    // ===================== fixture + call helpers =====================

    /**
     * Creates one rep-temp node through the console (type 1 public / 2 private): a
     * content JSON body makes a structured TEMPLATE row (flag=1), a {@code finding}
     * prose body makes a prose TEMPLATE row (flag=1), and neither makes a folder
     * (flag=0). The structured overload carries the prose pair explicitly (v3: the
     * columns ride EVERY template form).
     */
    private int createTemp(int type, Integer upId, String name, String contentJson,
            String finding) throws Exception {
        return createTemp(type, upId, name, contentJson, finding, "散文意见");
    }

    private int createTemp(int type, Integer upId, String name, String contentJson,
            String finding, String impression) throws Exception {
        boolean structured = contentJson != null;
        boolean prose = !structured && finding != null;
        String body = "{\"type\":" + type + ",\"modality\":\"US\",\"flag\":"
                + (structured || prose ? 1 : 0)
                + ",\"upId\":" + (upId == null ? "null" : upId)
                + ",\"name\":\"" + name + "\"";
        if (structured) {
            if (finding != null) {
                body += ",\"finding\":\"" + finding + "\"";
            }
            if (impression != null) {
                body += ",\"impression\":\"" + impression + "\"";
            }
            body += ",\"content\":" + contentJson;
        } else if (prose) {
            body += ",\"finding\":\"" + finding + "\",\"impression\":\"" + impression + "\"";
        }
        body += "}";
        ResponseEntity<String> created = exchangeWithToken(HttpMethod.POST, TEMP_URL, body,
                fullPermToken());
        JsonNode createdBody = parse(created);
        assertEquals("200", createdBody.path("code").asText(),
                "the fixture node must create cleanly: " + created);
        return createdBody.path("data").asInt(-1);
    }

    /** Hard-DELETEs the fixture nodes (null arguments skip - no-op-safe). */
    private void hardDeleteTemp(Integer... ids) {
        for (Integer id : ids) {
            if (id != null) {
                jdbcTemplate.update("DELETE FROM system.rep_temp WHERE id = ?", id);
            }
        }
    }

    /** Finds one node by id across the roots (and their children). */
    private JsonNode findNode(JsonNode roots, int id) {
        for (JsonNode root : roots) {
            if (root.path("id").asInt(-1) == id) {
                return root;
            }
            JsonNode child = findNode(root.path("children"), id);
            if (child.isObject()) {
                return child;
            }
        }
        return objectMapper.missingNode();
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
        assertTrue(response.getBody() != null, "every call must carry an envelope body");
        return objectMapper.readTree(response.getBody());
    }
}
