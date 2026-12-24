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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Body endpoint proof (body-tree-unify batch 1; spec deltas exam-setting ADDED
 * "Body Endpoints" / MODIFIED "Exam Body Columns"): GET /list returns the WHOLE
 * up_id-nested forest (the retired groupId filter is IGNORED - former groups are
 * ordinary top-level nodes), same-modality parent validation, D9 null-aware updates,
 * and the delete guards that name their blocking reference. Timestamped fixtures,
 * hard-deleted afterwards (user ruling 2026-11-07).
 */
class AuthExamBodyApiTests extends SettingIntegrationTestBase {

    private static final String BODIES_URL = "/api/v1/setting/exam-bodies";

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void bodyForestReturnsTheWholeTreeAndIgnoresTheRetiredGroupFilter() throws Exception {
        long ts = System.currentTimeMillis();
        int parent = createBody("CT", "ut_exb_胸部_" + ts, null);
        int lung = createBody("CT", "ut_exb_肺_" + ts, parent);
        int usBody = createBody("US", "ut_exb_肝_" + ts, null);

        // The groupId query param is RETIRED: passing one must not filter the forest
        // (the pre-merge code would have reduced this to an empty tree).
        JsonNode tree = parse(exchangeJson(HttpMethod.GET,
                BODIES_URL + "/list?modality=CT&groupId=99999999", null, fullPermToken()));
        assertEquals("200", tree.path("code").asText(), "the body forest must succeed");
        JsonNode parentNode = findBodyNode(tree.path("data"), parent);
        assertTrue(parentNode.path("id").asInt(-1) == parent,
                "the whole modality forest must carry the fixture root: " + tree);
        assertEquals(1, parentNode.path("children").size(),
                "the child must nest under its parent");
        assertEquals("ut_exb_肺_" + ts,
                parentNode.path("children").get(0).path("name").asText(),
                "the child node must carry its own fields");

        JsonNode usTree = parse(exchangeJson(HttpMethod.GET,
                BODIES_URL + "/list?modality=US", null, fullPermToken()));
        assertTrue(usTree.path("data").toString().contains("ut_exb_肝_" + ts),
                "the modality-scoped list must cover the modality's bodies");

        hardDeleteBody(lung);
        hardDeleteBody(parent);
        hardDeleteBody(usBody);
    }

    @Test
    void bodyCreateValidatesModalityAndParentScope() throws Exception {
        long ts = System.currentTimeMillis();
        int ctParent = createBody("CT", "ut_exb_父部位_" + ts, null);
        int mrParent = createBody("MR", "ut_exb_对照部位_" + ts, null);

        ResponseEntity<String> unknownModality = exchangeJson(HttpMethod.POST, BODIES_URL,
                body("{\"modality\":\"XX\",\"name\":\"ut_exb_野模态_" + ts + "\",\"enable\":1}"),
                fullPermToken());
        assertEquals("A0400", parse(unknownModality).path("code").asText(),
                "a modality absent from dict 1024 must reject A0400: " + unknownModality);

        ResponseEntity<String> deadParent = exchangeJson(HttpMethod.POST, BODIES_URL,
                body("{\"modality\":\"CT\",\"upId\":99999999,\"name\":\"ut_exb_错父_"
                        + ts + "\",\"enable\":1}"), fullPermToken());
        assertEquals("A0400", parse(deadParent).path("code").asText(),
                "a parent that misses every body must reject A0400: " + deadParent);

        ResponseEntity<String> foreignParent = exchangeJson(HttpMethod.POST, BODIES_URL,
                body("{\"modality\":\"CT\",\"upId\":" + mrParent
                        + ",\"name\":\"ut_exb_跨模态父_" + ts + "\",\"enable\":1}"),
                fullPermToken());
        assertEquals("A0400", parse(foreignParent).path("code").asText(),
                "the parent must be a body of the SAME modality: " + foreignParent);

        hardDeleteBody(ctParent);
        hardDeleteBody(mrParent);
    }

    @Test
    void bodyUpdateIsNullAwareAndDeleteIsGuardedByChildrenAndItems() throws Exception {
        String token = fullPermToken();
        long ts = System.currentTimeMillis();
        int parent = createBody("CT", "ut_exb_父_" + ts, null);
        int child = createBody("CT", "ut_exb_子_" + ts, parent);

        // D9 null-aware full-replace: an update without code CLEARS it.
        ResponseEntity<String> updated = exchangeJson(HttpMethod.PUT, BODIES_URL + "/" + child,
                body("{\"modality\":\"CT\",\"upId\":" + parent
                        + ",\"name\":\"ut_exb_子_" + ts + "\",\"sort\":3,\"enable\":1}"), token);
        assertEquals("200", parse(updated).path("code").asText(),
                "the null-aware update must succeed: " + updated);
        String code = jdbcTemplate.queryForObject(
                "SELECT code FROM system.exam_body WHERE id = ?", String.class, child);
        assertEquals(null, code, "an absent code must CLEAR (D9), not survive");

        // The child blocks the parent's deletion and names the reference.
        ResponseEntity<String> blocked = exchangeJson(HttpMethod.DELETE,
                BODIES_URL + "/" + parent, null, token);
        assertEquals("A0400", parse(blocked).path("code").asText(),
                "a body with live children must refuse deletion: " + blocked);

        // An item bound to the body blocks deletion even with no children.
        hardDeleteBody(child);
        int item = createItemFixture(parent, ts);
        ResponseEntity<String> itemBlocked = exchangeJson(HttpMethod.DELETE,
                BODIES_URL + "/" + parent, null, token);
        JsonNode itemBlockedBody = parse(itemBlocked);
        assertEquals("A0400", itemBlockedBody.path("code").asText(),
                "a body referenced by an item must refuse deletion: " + itemBlocked);
        assertTrue(itemBlockedBody.path("msg").asText().contains("项目"),
                "the refusal must name the item reference: " + itemBlockedBody);

        hardDeleteItem(item);
        hardDeleteBody(parent);
    }

    @Test
    void remarkRoundTripsOnBody() throws Exception {
        String token = fullPermToken();
        long ts = System.currentTimeMillis();

        // create WITH remark -> the tree carries it; a remark-less full-replace CLEARs it (D9).
        int body = createBodyWithRemark("CT", "ut_exb_备注_" + ts, "肺尖备注");
        ResponseEntity<String> updated = exchangeJson(HttpMethod.PUT, BODIES_URL + "/" + body,
                body("{\"modality\":\"CT\",\"upId\":null,\"name\":\"ut_exb_备注_" + ts
                        + "\",\"sort\":1,\"enable\":1}"), token);
        assertEquals("200", parse(updated).path("code").asText(),
                "the remark-less body update must succeed: " + updated);
        JsonNode tree = parse(exchangeJson(HttpMethod.GET,
                BODIES_URL + "/list?modality=CT", null, token));
        JsonNode node = findBodyNode(tree.path("data"), body);
        assertTrue(node.path("remark").isNull(),
                "the absent remark must CLEAR the column (D9): " + node);

        hardDeleteBody(body);
    }

    @Test
    void deviceFieldsEchoAndStayNullable() throws Exception {
        // exam-body-device-field-cleanup: the single DICOM body-part term rides the
        // tree list (BodyTreeNode extends the entity); the Latin-name field is gone
        long ts = System.currentTimeMillis();

        ResponseEntity<String> mapped = exchangeJson(HttpMethod.POST, BODIES_URL,
                body("{\"modality\":\"CT\",\"upId\":null,\"name\":\"ut_exb_设备甲_" + ts
                        + "\",\"code\":\"ut_exb_" + ts + "_d1\","
                        + "\"deviceBodyPart\":\"HEAD\","
                        + "\"sort\":1,\"enable\":1}"), fullPermToken());
        assertEquals("200", parse(mapped).path("code").asText(),
                "the device-field create must succeed: " + mapped);
        int withFields = parse(mapped).path("data").asInt(-1);
        int bare = createBody("CT", "ut_exb_设备乙_" + ts, null);

        JsonNode list = parse(exchangeJson(HttpMethod.GET,
                BODIES_URL + "/list?modality=CT", null, fullPermToken()));
        JsonNode mappedNode = findBodyNode(list.path("data"), withFields);
        assertEquals("HEAD", mappedNode.path("deviceBodyPart").asText(),
                "the tree node must echo the Body Part term verbatim: " + mappedNode);
        assertTrue(mappedNode.path("deviceName").isMissingNode(),
                "the Latin-name field no longer exists on the wire: " + mappedNode);
        JsonNode bareNode = findBodyNode(list.path("data"), bare);
        assertTrue(bareNode.path("deviceBodyPart").isNull()
                        || bareNode.path("deviceBodyPart").isMissingNode(),
                "a body created without the device field must echo NULL: " + bareNode);

        hardDeleteBody(withFields);
        hardDeleteBody(bare);
    }

    // ===================== fixture + call helpers =====================

    private JsonNode findBodyNode(JsonNode nodes, int bodyId) {
        for (JsonNode node : nodes) {
            if (node.path("id").asInt(-1) == bodyId) {
                return node;
            }
            JsonNode child = findBodyNode(node.path("children"), bodyId);
            if (!child.isMissingNode() && child.path("id").asInt(-1) == bodyId) {
                return child;
            }
        }
        return nodes.path(0).path("__missing__");
    }

    private int createBodyWithRemark(String modality, String name, String remark)
            throws Exception {
        ResponseEntity<String> created = exchangeJson(HttpMethod.POST, BODIES_URL,
                body("{\"modality\":\"" + modality + "\",\"upId\":null,\"name\":\"" + name
                        + "\",\"code\":\"" + name + "\",\"sort\":1,\"enable\":1,"
                        + "\"remark\":\"" + remark + "\"}"),
                fullPermToken());
        JsonNode createdBody = parse(created);
        assertEquals("200", createdBody.path("code").asText(),
                "the fixture body must create cleanly: " + created);
        return createdBody.path("data").asInt(-1);
    }

    private int createBody(String modality, String name, Integer upId) throws Exception {
        String payload = "{\"modality\":\"" + modality + "\""
                + (upId != null ? ",\"upId\":" + upId : ",\"upId\":null")
                + ",\"name\":\"" + name + "\",\"code\":\"" + name + "\",\"enable\":1}";
        ResponseEntity<String> created = exchangeJson(HttpMethod.POST, BODIES_URL,
                body(payload), fullPermToken());
        JsonNode createdBody = parse(created);
        assertEquals("200", createdBody.path("code").asText(),
                "the fixture body must create cleanly: " + created);
        return createdBody.path("data").asInt(-1);
    }

    /** Direct item-row fixture (the delete guard needs the binding, not the item API). */
    private int createItemFixture(int bodyId, long ts) {
        jdbcTemplate.update("INSERT INTO system.exam_item (modality, exam, code, body_id, "
                        + "enable) VALUES ('CT', ?, ?, ?, 1)",
                "ut_exi_守卫项目_" + ts, "ut_exi_" + ts, bodyId);
        return jdbcTemplate.queryForObject(
                "SELECT id FROM system.exam_item WHERE code = ?", Integer.class,
                "ut_exi_" + ts);
    }

    private void hardDeleteBody(int id) {
        jdbcTemplate.update("DELETE FROM system.exam_body WHERE id = ?", id);
    }

    private void hardDeleteItem(int id) {
        jdbcTemplate.update("DELETE FROM system.exam_item_method WHERE exam_id = ?", id);
        jdbcTemplate.update("DELETE FROM system.exam_item WHERE id = ?", id);
    }

    private HttpEntity<String> body(String json) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return new HttpEntity<>(json, headers);
    }

    private ResponseEntity<String> exchangeJson(HttpMethod method, String url,
            HttpEntity<String> entity, String token) {
        return restTemplate.exchange(url, method, withToken(entity, token), String.class);
    }

    private HttpEntity<String> withToken(HttpEntity<String> entity, String token) {
        HttpHeaders headers = new HttpHeaders();
        if (entity != null && entity.getHeaders() != null) {
            headers.addAll(entity.getHeaders());
        }
        headers.set(AUTH_HEADER, "Bearer " + token);
        return new HttpEntity<>(entity != null ? entity.getBody() : null, headers);
    }

    private JsonNode parse(ResponseEntity<String> response) throws Exception {
        assertNotNull(response.getBody(), "every call must carry an envelope body");
        return objectMapper.readTree(response.getBody());
    }
}
