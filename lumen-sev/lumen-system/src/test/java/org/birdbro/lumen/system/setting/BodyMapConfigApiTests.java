package org.birdbro.lumen.system.setting;

import java.nio.charset.StandardCharsets;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Body-map/tag CRUD proof including palette/live-name guards and body-delete cascade.
 *
 * @author birdbro
 */
class BodyMapConfigApiTests extends SettingIntegrationTestBase {

    private static final String BODIES_URL = "/api/v1/setting/exam-bodies";
    private static final String MAPS_URL = "/api/v1/setting/body-maps";
    private static final String TAGS_URL = "/api/v1/setting/lesion-tags";

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void mapUpsertAndTagCrudServeThePinnedListFace() throws Exception {
        long ts = System.currentTimeMillis();
        int bodyId = createBody("ENDO", "ut_bm_胃_" + ts);

        ResponseEntity<String> first = uploadMap(bodyId, "map-one.png", "one");
        assertEquals("200", parse(first).path("code").asText(),
                "the first map upload succeeds: " + first);
        ResponseEntity<String> second = uploadMap(bodyId, "map-two.png", "two");
        assertEquals("200", parse(second).path("code").asText(),
                "the replacement upload succeeds: " + second);
        assertEquals(1, countMapRows(bodyId), "one live base map per body");

        JsonNode created = parse(postJson(TAGS_URL, "{\"bodyId\":" + bodyId
                + ",\"tagName\":\"溃疡\",\"tagColor\":\"BLUE\",\"coordX\":25.50,"
                + "\"coordY\":40,\"sortNo\":1}", fullBodyMapToken()));
        assertEquals("200", created.path("code").asText(), "the tag create succeeds: "
                + created);
        int tagId = created.path("data").path("id").asInt(-1);
        assertTrue(tagId > 0, "the response carries the new tag id");

        JsonNode list = parse(getJson(MAPS_URL + "/list?modality=ENDO",
                fullBodyMapToken()));
        JsonNode row = findBodyRow(list.path("data"), bodyId);
        assertEquals("ut_bm_胃_" + ts, row.path("bodyName").asText(),
                "the list joins the body name");
        assertTrue(row.path("imageUrl").asText().endsWith(".png"),
                "the list carries the uploaded base-map url");
        assertEquals("BLUE", row.path("tags").path(0).path("tagColor").asText(),
                "the nested tag list carries the pinned color field");
        assertEquals("BLUE", row.path("tags").path(0).path("tagColor").asText(),
                "tagColor is the pinned field");

        ResponseEntity<String> updated = putJson(TAGS_URL + "/" + tagId,
                "{\"bodyId\":" + bodyId + ",\"tagName\":\"息肉\",\"tagColor\":\"GREEN\","
                        + "\"coordX\":10,\"coordY\":20,\"sortNo\":2}",
                fullBodyMapToken());
        assertEquals("200", parse(updated).path("code").asText(),
                "the tag update succeeds: " + updated);
        assertEquals("GREEN", parse(updated).path("data").path("tagColor").asText(),
                "the update response carries the changed token");
    }

    @Test
    void paletteAndLiveNameRefusalsWriteNothing() throws Exception {
        long ts = System.currentTimeMillis();
        int bodyId = createBody("ENDO", "ut_bm_palette_" + ts);
        postJson(TAGS_URL, "{\"bodyId\":" + bodyId + ",\"tagName\":\"血\","
                + "\"tagColor\":\"BLUE\",\"coordX\":10,\"coordY\":10,\"sortNo\":1}",
                fullBodyMapToken());
        ResponseEntity<String> badColor = postJson(TAGS_URL,
                "{\"bodyId\":" + bodyId + ",\"tagName\":\"红\",\"tagColor\":\"RED\","
                        + "\"coordX\":20,\"coordY\":20,\"sortNo\":2}", fullBodyMapToken());
        assertEquals("A0400", parse(badColor).path("code").asText(),
                "RED is outside the three-color palette: " + badColor);
        ResponseEntity<String> duplicate = postJson(TAGS_URL,
                "{\"bodyId\":" + bodyId + ",\"tagName\":\"血\",\"tagColor\":\"GREEN\","
                        + "\"coordX\":30,\"coordY\":30,\"sortNo\":3}", fullBodyMapToken());
        assertEquals("A0400", parse(duplicate).path("code").asText(),
                "a second live same-name tag refuses: " + duplicate);
        Integer rows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM system.exam_body_lesion_tag WHERE body_id = ?",
                Integer.class, bodyId);
        assertEquals(Integer.valueOf(1), rows.intValue(), "only the accepted tag exists");
        deleteBody(bodyId);
    }

    @Test
    void tagPaletteAcceptsLiveDictionaryAndRefusesUnknownValues() throws Exception {
        long ts = System.currentTimeMillis();
        int bodyId = createBody("ENDO", "ut_bm_dict_palette_" + ts);

        ResponseEntity<String> cyan = postJson(TAGS_URL, "{\"bodyId\":" + bodyId
                + ",\"tagName\":\"青\",\"tagColor\":\"CYAN\",\"coordX\":10,"
                + "\"coordY\":10,\"sortNo\":1}", fullBodyMapToken());
        assertEquals("200", parse(cyan).path("code").asText(),
                "a seeded new palette value is accepted: " + cyan);

        ResponseEntity<String> red = postJson(TAGS_URL, "{\"bodyId\":" + bodyId
                + ",\"tagName\":\"红\",\"tagColor\":\"RED\",\"coordX\":20,"
                + "\"coordY\":20,\"sortNo\":2}", fullBodyMapToken());
        assertEquals("A0400", parse(red).path("code").asText(),
                "RED is not a live tagColor dictionary value: " + red);
        assertTrue(parse(red).path("msg").asText().contains("颜色必须来自标记颜色字典"),
                "the refusal names the tag-color dictionary: " + red);

        ResponseEntity<String> unknown = postJson(TAGS_URL, "{\"bodyId\":" + bodyId
                + ",\"tagName\":\"未知\",\"tagColor\":\"MAUVE\",\"coordX\":30,"
                + "\"coordY\":30,\"sortNo\":3}", fullBodyMapToken());
        assertEquals("A0400", parse(unknown).path("code").asText(),
                "an unknown token is refused: " + unknown);

        Integer liveRows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM system.exam_body_lesion_tag WHERE body_id = ? "
                        + "AND deleted = 0", Integer.class, bodyId);
        assertEquals(Integer.valueOf(1), liveRows.intValue(),
                "only the dictionary-backed tag exists");

        deleteBody(bodyId);
        jdbcTemplate.update("DELETE FROM system.exam_body_lesion_tag WHERE body_id = ?",
                bodyId);
        jdbcTemplate.update("DELETE FROM system.exam_body WHERE id = ?", bodyId);
    }

    @Test
    void missingWritePermissionRefusesAndWritesNothing() throws Exception {
        long ts = System.currentTimeMillis();
        int bodyId = createBody("ENDO", "ut_bm_perm_" + ts);
        ResponseEntity<String> refused = postJson(TAGS_URL, "{\"bodyId\":" + bodyId
                + ",\"tagName\":\"无权\",\"tagColor\":\"BLUE\",\"coordX\":5,"
                + "\"coordY\":5,\"sortNo\":1}", mintToken("setting:bodymap:list"));
        assertEquals("A0301", parse(refused).path("code").asText(),
                "missing setting:bodymap:create refuses: " + refused);
        assertEquals(0, countTagRows(bodyId), "the perm refusal writes no row");
        deleteBody(bodyId);
    }

    @Test
    void baseMapRemovalClearsOnlyTheMapRow() throws Exception {
        long ts = System.currentTimeMillis();
        int bodyId = createBody("ENDO", "ut_bm_remove_" + ts);
        uploadMap(bodyId, "remove.png", "remove");
        ResponseEntity<String> tag = postJson(TAGS_URL, "{\"bodyId\":" + bodyId
                + ",\"tagName\":\"保留\",\"tagColor\":\"BLUE\",\"coordX\":2,"
                + "\"coordY\":3,\"sortNo\":1}", fullBodyMapToken());
        assertEquals("200", parse(tag).path("code").asText(), "the tag fixture succeeds: "
                + tag);
        ResponseEntity<String> removed = deleteMap(bodyId);
        assertEquals("200", parse(removed).path("code").asText(),
                "the base-map removal succeeds: " + removed);
        JsonNode row = findBodyRow(parse(getJson(MAPS_URL + "/list?modality=ENDO",
                fullBodyMapToken())).path("data"), bodyId);
        assertTrue(row.path("id").isNull() && row.path("imageUrl").isNull(),
                "the live map row leaves the list: " + row);
        assertEquals("保留", row.path("tags").path(0).path("tagName").asText(),
                "the lesion tags stay configured");

        ResponseEntity<String> recreated = uploadMap(bodyId, "again.png", "again");
        assertEquals("200", parse(recreated).path("code").asText(),
                "a later upload recreates the map: " + recreated);
        assertEquals(1, countMapRows(bodyId), "the recreated row is unique");
        deleteBody(bodyId);
        jdbcTemplate.update("DELETE FROM system.exam_body_map WHERE body_id = ?", bodyId);
        jdbcTemplate.update("DELETE FROM system.exam_body_lesion_tag WHERE body_id = ?",
                bodyId);
        jdbcTemplate.update("DELETE FROM system.exam_body WHERE id = ?", bodyId);
    }

    @Test
    void baseMapRemovalRequiresDeletePermission() throws Exception {
        long ts = System.currentTimeMillis();
        int bodyId = createBody("ENDO", "ut_bm_perm_remove_" + ts);
        uploadMap(bodyId, "perm-remove.png", "map");
        ResponseEntity<String> refused = deleteMapWithToken(bodyId,
                mintToken("setting:bodymap:list"));
        assertEquals("A0301", parse(refused).path("code").asText(),
                "missing setting:bodymap:delete refuses: " + refused);
        assertEquals(1, countMapRows(bodyId), "a perms refusal leaves the map live");
        deleteBody(bodyId);
        jdbcTemplate.update("DELETE FROM system.exam_body_map WHERE body_id = ?", bodyId);
        jdbcTemplate.update("DELETE FROM system.exam_body WHERE id = ?", bodyId);
    }

    @Test
    void bodyDeleteSoftDeletesMapAndTagsInTheSameFlow() throws Exception {
        long ts = System.currentTimeMillis();
        int bodyId = createBody("ENDO", "ut_bm_cascade_" + ts);
        uploadMap(bodyId, "map.png", "map");
        postJson(TAGS_URL, "{\"bodyId\":" + bodyId + ",\"tagName\":\"残留\","
                + "\"tagColor\":\"AMBER\",\"coordX\":1,\"coordY\":1,\"sortNo\":1}",
                fullBodyMapToken());
        deleteBody(bodyId);
        Integer liveMap = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM system.exam_body_map WHERE body_id = ? "
                        + "AND deleted = 0", Integer.class, bodyId);
        Integer liveTags = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM system.exam_body_lesion_tag WHERE body_id = ? "
                        + "AND deleted = 0", Integer.class, bodyId);
        assertEquals(Integer.valueOf(0), liveMap.intValue(), "the body-delete cascades map");
        assertEquals(Integer.valueOf(0), liveTags.intValue(), "the body-delete cascades tags");
        // hard-delete the whole fixture family for the shared-server ruling
        jdbcTemplate.update("DELETE FROM system.exam_body_map WHERE body_id = ?", bodyId);
        jdbcTemplate.update("DELETE FROM system.exam_body_lesion_tag WHERE body_id = ?",
                bodyId);
        jdbcTemplate.update("DELETE FROM system.exam_body WHERE id = ?", bodyId);
    }

    private int createBody(String modality, String name) throws Exception {
        JsonNode created = parse(postJson(BODIES_URL, "{\"modality\":\"" + modality
                + "\",\"upId\":null,\"name\":\"" + name + "\",\"code\":\"" + name
                + "\",\"enable\":1}", mintToken("setting:body:list",
                "setting:body:create")));
        assertEquals("200", created.path("code").asText(), "the fixture body creates: "
                + created);
        return created.path("data").asInt(-1);
    }

    private void deleteBody(int id) {
        restTemplate.exchange(BODIES_URL + "/" + id, HttpMethod.DELETE, withJson(null,
                mintToken("setting:body:list", "setting:body:delete")), String.class);
    }

    private ResponseEntity<String> deleteMap(int bodyId) {
        return deleteMapWithToken(bodyId, fullBodyMapToken());
    }

    private ResponseEntity<String> deleteMapWithToken(int bodyId, String token) {
        return restTemplate.exchange(MAPS_URL + "/" + bodyId, HttpMethod.DELETE,
                withJson(null, token), String.class);
    }

    private ResponseEntity<String> uploadMap(int bodyId, String filename, String content) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);
        headers.set(AUTH_HEADER, "Bearer " + fullBodyMapToken());
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", new ByteArrayResource(content.getBytes(StandardCharsets.UTF_8)) {
            @Override public String getFilename() {
                return filename;
            }
        });
        return restTemplate.exchange(MAPS_URL + "/" + bodyId, HttpMethod.PUT,
                new HttpEntity<>(body, headers), String.class);
    }

    private JsonNode findBodyRow(JsonNode rows, int bodyId) {
        for (JsonNode row : rows) {
            if (row.path("bodyId").asInt(-1) == bodyId) {
                return row;
            }
        }
        return rows.path(0).path("__missing__");
    }

    private String fullBodyMapToken() {
        return mintToken("setting:bodymap:list", "setting:bodymap:create",
                "setting:bodymap:update", "setting:bodymap:delete",
                "setting:body:list", "setting:body:create", "setting:body:delete");
    }

    private int countMapRows(int bodyId) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM system.exam_body_map WHERE body_id = ? "
                        + "AND deleted = 0", Integer.class, bodyId);
    }

    private int countTagRows(int bodyId) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM system.exam_body_lesion_tag WHERE body_id = ? "
                        + "AND deleted = 0", Integer.class, bodyId);
    }

    private ResponseEntity<String> postJson(String url, String json, String token) {
        return restTemplate.exchange(url, HttpMethod.POST, withJson(json, token),
                String.class);
    }

    private ResponseEntity<String> putJson(String url, String json, String token) {
        return restTemplate.exchange(url, HttpMethod.PUT, withJson(json, token),
                String.class);
    }

    private ResponseEntity<String> getJson(String url, String token) {
        return restTemplate.exchange(url, HttpMethod.GET, withJson(null, token),
                String.class);
    }

    private HttpEntity<String> withJson(String json, String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set(AUTH_HEADER, "Bearer " + token);
        return new HttpEntity<>(json, headers);
    }

    private JsonNode parse(ResponseEntity<String> response) throws Exception {
        return objectMapper.readTree(response.getBody());
    }
}
