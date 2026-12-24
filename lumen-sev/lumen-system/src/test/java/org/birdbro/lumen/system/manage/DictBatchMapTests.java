package org.birdbro.lumen.system.manage;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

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
 * Dict batch map contract proof (dict-batch-map-sev): {@code GET /dicts/detail/map}
 * resolves EVERY live+enabled catalog in ONE call - catalog-id-keyed map of the slim
 * {@code {code, value, tag?}[]} projection, sort ascending per catalog; catalogs with
 * no enabled details are ABSENT; authenticated-only, no permission string; the single
 * lookups stay live. Seeded fixtures: V6 gender 1004, V55 登记单状态 1031 (exact six,
 * bridge family 103101-103106); throwaway catalogs hard-delete in cleanup.
 *
 * @author birdbro
 */
class DictBatchMapTests extends AuthIntegrationTestBase {

    private static final String LOGIN_URL = "/api/v1/system/login";
    private static final String MAP_URL = "/api/v1/system/dicts/detail/map";
    private static final String ITEMS_BY_ID_URL = "/api/v1/system/dicts/detail/items-by-id";
    private static final String CATAL_URL = "/api/v1/system/dicts/catal";
    private static final String DETAIL_URL = "/api/v1/system/dicts/detail";
    private static final String ROLES_URL = "/api/v1/system/roles";
    private static final String USERS_URL = "/api/v1/system/users";

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void batchMapResolvesTheWholeLiveRegistry() throws Exception {
        String token = adminToken();

        ResponseEntity<String> response = exchangeJson(HttpMethod.GET, MAP_URL, null, token);
        assertEquals(200, response.getStatusCodeValue());
        JsonNode body = parse(response);
        assertEquals("200", body.path("code").asText(),
                "the batch map must answer the success envelope: " + body);
        JsonNode data = body.path("data");
        assertTrue(data.isObject(), "data must be the catalog-keyed map: " + body);

        // The shared database may carry operator-added catalogs, so the seeded
        // catalogs assert PRESENCE, not exclusivity.
        assertTrue(data.has("1004") && data.has("1006") && data.has("1031"),
                "the seeded live catalogs ride the map: " + data.fieldNames());

        // 1031 登记单状态 (V55): the page-authoritative six, code = catalId*100 + seq
        // family 103101..103106, value = the 中文 label, tag = the color token.
        JsonNode statusItems = data.path("1031");
        assertTrue(statusItems.isArray() && statusItems.size() == 6,
                "the six seeded statuses ride the map: " + statusItems);
        List<String> expectedLabels = List.of("已登记", "检查中", "诊断中", "已完成", "已打印", "已取消");
        List<String> expectedTags = List.of("blue", "amber", "amber", "green", "green", "gray");
        for (int i = 0; i < statusItems.size(); i++) {
            JsonNode item = statusItems.get(i);
            assertEquals(3, item.size(),
                    "the tagged item carries code+value+tag (the color carrier): " + item);
            assertEquals(103101 + i, item.path("code").asInt(-1),
                    "the bridge code family rides in sort order at position " + i + ": "
                            + statusItems);
            assertEquals(expectedLabels.get(i), item.path("value").asText(),
                    "the label rides the dict sort order at position " + i + ": " + statusItems);
            assertEquals(expectedTags.get(i), item.path("tag").asText(),
                    "the DB-configured color token rides the tag at position " + i + ": "
                            + statusItems);
        }

        // 1004 性别 (V6): the seeded pair resolves in ascending sort order; operator
        // rows may follow but never precede the seeds.
        JsonNode genderItems = data.path("1004");
        assertTrue(genderItems.isArray() && genderItems.size() >= 2,
                "the seeded gender pair rides the map: " + genderItems);
        int male = -1;
        int female = -1;
        for (int i = 0; i < genderItems.size(); i++) {
            JsonNode item = genderItems.get(i);
            assertTrue(item.has("code") && item.has("value"),
                    "the slim shape is code+value (+ optional tag): " + item);
            if (item.path("code").asInt(-1) == 100401 && male < 0) {
                male = i;
                assertEquals("男", item.path("value").asText(),
                        "the seed value rides the item verbatim: " + item);
            }
            if (item.path("code").asInt(-1) == 100402 && female < 0) {
                female = i;
                assertEquals("女", item.path("value").asText(),
                        "the seed value rides the item verbatim: " + item);
            }
        }
        assertTrue(male >= 0 && female >= 0,
                "the seeded gender codes must resolve: " + genderItems);
        assertTrue(male < female, "sort order places 男 before 女: " + genderItems);

        // 1006 证件类型 (V6): the value-keyed catalog resolves too - presence only.
        Set<String> values = new HashSet<>();
        for (JsonNode item : data.path("1006")) {
            values.add(item.path("value").asText());
        }
        assertTrue(values.contains("居民身份证"),
                "the seeded 居民身份证 entry resolves by id: " + values);
    }

    @Test
    void catalogsWithoutEnabledDetailsAreAbsentFromTheMap() throws Exception {
        String token = adminToken();
        long ts = System.currentTimeMillis();

        // Fixture A: a LIVE catalog with an ENABLED detail -> its key must appear.
        int liveCatalId = createCatal(token, "批量映射目录_在册_" + ts);
        int liveDetailId = createDetail(token, liveCatalId, 1, "在册条目", 1);

        // Fixture B: a LIVE catalog whose only detail is disabled (zero enabled rows).
        int zeroRowsCatalId = createCatal(token, "批量映射目录_零行_" + ts);
        int zeroRowsDetailId = createDetail(token, zeroRowsCatalId, 1, "停用条目", 1);
        assertEquals("200", parse(exchangeJson(HttpMethod.PUT,
                DETAIL_URL + "/" + zeroRowsDetailId, "{\"enable\":0}", token))
                .path("code").asText(), "disabling the only detail must succeed");

        // Fixture C: a DISABLED catalog (the catalog gate excludes it outright).
        int disabledCatalId = createCatal(token, "批量映射目录_停用_" + ts);
        int disabledCatalDetailId = createDetail(token, disabledCatalId, 1, "活条目", 1);
        assertEquals("200", parse(exchangeJson(HttpMethod.PUT,
                CATAL_URL + "/" + disabledCatalId, "{\"enable\":0}", token))
                .path("code").asText(), "disabling the catalog must succeed");

        JsonNode body = parse(exchangeJson(HttpMethod.GET, MAP_URL, null, token));
        assertEquals("200", body.path("code").asText(),
                "the batch map must NOT error on unresolved catalogs: " + body);
        JsonNode data = body.path("data");
        assertTrue(data.has(String.valueOf(liveCatalId)),
                "the live catalog with enabled details carries its key: " + data.fieldNames());
        assertFalse(data.has(String.valueOf(zeroRowsCatalId)),
                "the zero-enabled-rows catalog is ABSENT: " + data.fieldNames());
        assertFalse(data.has(String.valueOf(disabledCatalId)),
                "the disabled catalog is ABSENT, never an error: " + data.fieldNames());

        cleanupCatalWithDetails(liveCatalId, liveDetailId);
        cleanupCatalWithDetails(zeroRowsCatalId, zeroRowsDetailId);
        cleanupCatalWithDetails(disabledCatalId, disabledCatalDetailId);
    }

    @Test
    void batchLookupNeedsNoPermissionStringButRejectsAnonymous() throws Exception {
        String adminToken = adminToken();
        long ts = System.currentTimeMillis();

        // A perm-less principal (role with no menus - the registered 无权角色_ family)
        // authenticates fine and reads the batch map...
        int roleId = createRole(adminToken, "无权角色_" + ts);
        String username = "noperm_u_" + ts;
        int userId = createUserWithRoles(adminToken, username, "无权用户_" + ts, roleId);
        String userToken = loginToken(username);

        JsonNode items = parse(exchangeJson(HttpMethod.GET, MAP_URL, null, userToken));
        assertEquals("200", items.path("code").asText(),
                "the batch lookup needs no permission string (city-dict class): " + items);
        assertTrue(items.path("data").has("1031"),
                "the perm-less principal reads the same map: " + items);

        // And an anonymous call is rejected outright - the copied OPS entry point
        // answers HTTP 200 with the envelope auth-failure code (203), not 401/403.
        ResponseEntity<String> anonymous = restTemplate.exchange(MAP_URL, HttpMethod.GET,
                new HttpEntity<>(new HttpHeaders()), String.class);
        JsonNode anonBody = parse(anonymous);
        assertEquals("203", anonBody.path("code").asText(),
                "an unauthenticated batch lookup must hit the auth entry point: " + anonBody);

        cleanupRoleAndUser(roleId, userId);
    }

    @Test
    void singleCatalogLookupsStayLive() throws Exception {
        // The additive-surface guard (spec scenario "Single-catalog lookups stay live"):
        // the by-id twin answers exactly as before the batch endpoint existed.
        String token = adminToken();
        JsonNode body = parse(exchangeJson(HttpMethod.GET, ITEMS_BY_ID_URL + "/1031", null, token));
        assertEquals("200", body.path("code").asText(),
                "the single by-id lookup must stay on the success envelope: " + body);
        JsonNode items = body.path("data");
        assertTrue(items.isArray() && items.size() == 6,
                "the six seeded statuses still ride the single lookup: " + items);
        assertEquals(103101, items.get(0).path("code").asInt(-1),
                "the first status still anchors the bridge family: " + items);
        assertFalse(body.path("data").isObject(),
                "the single lookup keeps its array shape: " + body);
    }

    // ===== helpers (the sibling-suite house style) =====

    private String adminToken() throws Exception {
        ResponseEntity<String> loginResponse = postJson(LOGIN_URL, runAdminLoginBody());
        JsonNode loginBody = parse(loginResponse);
        assertEquals("200", loginBody.path("code").asText(), "admin login must hand out the token");
        return loginBody.path("data").path("token").asText("");
    }

    private int createRole(String token, String roleName) throws Exception {
        ResponseEntity<String> createResponse = exchangeJson(HttpMethod.POST, ROLES_URL,
                "{\"name\":\"" + roleName + "\",\"type\":11}", token);
        JsonNode createBody = parse(createResponse);
        assertEquals("200", createBody.path("code").asText(),
                "the role create must succeed: " + createBody);
        return createBody.path("data").asInt(-1);
    }

    private int createUserWithRoles(String token, String username, String name, int roleId)
            throws Exception {
        ResponseEntity<String> createResponse = exchangeJson(HttpMethod.POST, USERS_URL,
                "{\"username\":\"" + username + "\",\"password\":\"" + encryptTestPassword("audit-pass-123") + "\","
                        + "\"name\":\"" + name + "\",\"roleIds\":[" + roleId + "]}", token);
        JsonNode createBody = parse(createResponse);
        assertEquals("200", createBody.path("code").asText(),
                "the user create with roleIds must succeed: " + createBody);
        return createBody.path("data").asInt(-1);
    }

    private String loginToken(String username) throws Exception {
        ResponseEntity<String> loginResponse = postJson(LOGIN_URL, loginBody(username, "audit-pass-123"));
        JsonNode loginBody = parse(loginResponse);
        assertEquals("200", loginBody.path("code").asText(), "login must hand out the token");
        return loginBody.path("data").path("token").asText("");
    }

    private int createCatal(String token, String name) throws Exception {
        ResponseEntity<String> createResponse = exchangeJson(HttpMethod.POST, CATAL_URL,
                "{\"name\":\"" + name + "\",\"enable\":1,\"sort\":99}", token);
        JsonNode createBody = parse(createResponse);
        assertEquals("200", createBody.path("code").asText(),
                "the catal create must succeed: " + createBody);
        return createBody.path("data").asInt(-1);
    }

    private int createDetail(String token, int caId, int code, String value, int sort)
            throws Exception {
        ResponseEntity<String> createResponse = exchangeJson(HttpMethod.POST, DETAIL_URL,
                "{\"caId\":" + caId + ",\"code\":" + code + ",\"value\":\"" + value
                        + "\",\"sort\":" + sort + ",\"enable\":1}", token);
        JsonNode createBody = parse(createResponse);
        assertEquals("200", createBody.path("code").asText(),
                "the detail create must succeed: " + createBody);
        return createBody.path("data").asInt(-1);
    }

    /** HARD-delete cleanup (user ruling 2026-11-07): details before their catalog. */
    private void cleanupCatalWithDetails(int catalId, int... detailIds) {
        for (int detailId : detailIds) {
            jdbcTemplate.update("DELETE FROM public.dict_detail WHERE id = ?", detailId);
        }
        jdbcTemplate.update("DELETE FROM public.dict_catal WHERE id = ?", catalId);
    }

    private void cleanupRoleAndUser(int roleId, int userId) {
        jdbcTemplate.update("DELETE FROM system.role_menu WHERE role_id = ?", roleId);
        jdbcTemplate.update("DELETE FROM system.user_role WHERE role_id = ?", roleId);
        jdbcTemplate.update("DELETE FROM system.role_info WHERE id = ?", roleId);
        jdbcTemplate.update("DELETE FROM system.user_role WHERE user_id = ?", userId);
        jdbcTemplate.update("DELETE FROM system.user_info WHERE id = ?", userId);
    }

    private ResponseEntity<String> postJson(String url, String json) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return restTemplate.exchange(url, HttpMethod.POST, new HttpEntity<>(json, headers), String.class);
    }

    private ResponseEntity<String> exchangeJson(HttpMethod method, String url, String json, String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", "Bearer " + token); // Constants.TOKEN_PREFIX
        return restTemplate.exchange(url, method, new HttpEntity<>(json, headers), String.class);
    }

    private JsonNode parse(ResponseEntity<String> response) throws Exception {
        return objectMapper.readTree(response.getBody());
    }
}
