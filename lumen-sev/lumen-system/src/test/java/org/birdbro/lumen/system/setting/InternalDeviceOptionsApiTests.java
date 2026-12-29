package org.birdbro.lumen.system.setting;

import java.util.List;
import java.util.Map;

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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Proves the internal ENDO device-options provider returns the slim live feed.
 *
 * @author birdbro
 */
class InternalDeviceOptionsApiTests extends SettingIntegrationTestBase {

    private static final String URL = "/api/v1/system/internal/org-devices/list";
    private static final String KEY = "nr-tests-internal-key";
    private static final String CODE_PREFIX = "ut_endo_device_";

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @AfterEach
    void sweep() {
        jdbcTemplate.update(
                "DELETE FROM system.org_device WHERE code LIKE ? || '%'", CODE_PREFIX);
    }

    @Test
    void internalListReturnsLiveEndoDeviceProjections() throws Exception {
        long ts = System.currentTimeMillis();
        insertDevice("第一内镜", "EG-1", "ENDO", ts);
        insertDevice("肠镜", "EC-1", "ENDO", ts + 1);
        insertDevice("超声主机", "US-1", "US", ts + 2);

        ResponseEntity<String> answer = restTemplate.exchange(URL, HttpMethod.GET,
                withKey(), String.class);
        assertEquals(200, answer.getStatusCodeValue(), "the internal feed responds: "
                + answer);
        JsonNode feed = objectMapper.readTree(answer.getBody()).path("data");
        assertTrue(feed.isArray(), "the feed is an array");
        List<Integer> ids = List.of(
                jdbcTemplate.queryForObject(
                        "SELECT id FROM system.org_device WHERE code = ?", Integer.class,
                        CODE_PREFIX + ts),
                jdbcTemplate.queryForObject(
                        "SELECT id FROM system.org_device WHERE code = ?", Integer.class,
                        CODE_PREFIX + (ts + 1)));
        JsonNode first = findById(feed, ids.get(0));
        assertEquals("第一内镜", first.path("name").asText(), "name rides the projection");
        assertEquals("EG-1", first.path("model").asText(), "model rides the projection");
        assertEquals("ENDO", first.path("type").asText(), "the type rides the projection");
        JsonNode second = findById(feed, ids.get(1));
        assertEquals("肠镜", second.path("name").asText(), "the second ENDO row rides");
        assertTrue(findById(feed, jdbcTemplate.queryForObject(
                "SELECT id FROM system.org_device WHERE code = ?", Integer.class,
                CODE_PREFIX + (ts + 2))).isMissingNode(),
                "non-ENDO rows stay out of the report options feed");
    }

    private void insertDevice(String name, String model, String type, long ts) {
        jdbcTemplate.update("INSERT INTO system.org_device "
                        + "(code, name, type, status, tag, model, oid)"
                        + " VALUES (?, ?, ?, 1, 1, ?, 1)",
                CODE_PREFIX + ts, name, type, model);
    }

    private JsonNode findById(JsonNode feed, Integer id) {
        for (JsonNode row : feed) {
            if (row.path("id").asInt(-1) == id.intValue()) {
                return row;
            }
        }
        return feed.path(-1);
    }

    private HttpEntity<Void> withKey() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("X-Internal-Key", KEY);
        return new HttpEntity<>(headers);
    }
}
