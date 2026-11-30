package org.birdbro.lumen.manage;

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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The INTERNAL user-directory reads proof (us-order-registrar-column task 1.1;
 * spec delta us-station "Registration Surface" registrarName): the service-to-service
 * users family under {@code /api/v1/system/internal/users/**} is X-Internal-Key guarded
 * (the {@code AuthRoomInternalApiTests} precedent — NO JWT), the list answers the slim
 * {@code {id, name}} rows for the EXISTING ids only (missing/deleted ids omitted — the
 * unresolvable uid degrades to a null name downstream, never a failed page). Timestamped
 * fixtures, hard-deleted afterwards (user ruling 2026-11-07).
 */
class AuthUserInternalApiTests extends AuthIntegrationTestBase {

    private static final String INTERNAL_LIST_URL = "/api/v1/system/internal/users/list";

    /** The test key both sides agree on (application-test.yml, the /issue family). */
    private static final String INTERNAL_KEY = "nr-tests-internal-key";

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void internalUsersListAnswersExistingIdNameRowsOmittingMissing() throws Exception {
        long ts = System.currentTimeMillis();
        Integer first = seedUser("ut_user_il_a" + ts, "登记医生甲" + ts);
        Integer second = seedUser("ut_user_il_b" + ts, "登记医生乙" + ts);
        try {
            JsonNode data = parse(exchangeJson(HttpMethod.GET,
                    INTERNAL_LIST_URL + "?ids=" + first + "," + second + ",999999999",
                    null, INTERNAL_KEY));
            assertEquals("200", data.path("code").asText(),
                    "the internal user list must answer 200: " + data);
            assertEquals(2, data.path("data").size(),
                    "missing/deleted ids are OMITTED (the unresolvable uid degrades downstream)");
            JsonNode row = data.path("data").get(0);
            assertEquals(first.intValue(), row.path("id").asInt(-1), "the id round-trips");
            assertEquals("登记医生甲" + ts, row.path("name").asText(), "the display name round-trips");
        } finally {
            jdbcTemplate.update("DELETE FROM user_info WHERE id IN (?, ?)", first, second);
        }
    }

    @Test
    void keylessInternalUsersCallIsRefused401() throws Exception {
        // NO X-Internal-Key header - the guard refuses before the controller body runs
        // (the AuthRoomInternalApiTests guard assertion, verbatim semantics)
        ResponseEntity<String> response = exchangeJson(HttpMethod.GET,
                INTERNAL_LIST_URL + "?ids=1", null, null);
        assertEquals(401, response.getStatusCodeValue(),
                "a keyless internal call must be refused 401: " + response);
        assertTrue(parse(response).path("code").asText("").startsWith("401"),
                "the refusal rides the unified 401 envelope");
    }

    private Integer seedUser(String username, String name) {
        // the minimal directory row: the EntityBase audit cols ride the insert defaults
        jdbcTemplate.update("INSERT INTO user_info (username, name, password, deleted,"
                        + " create_by, create_time, update_by, update_time)"
                        + " VALUES (?, ?, 'x', 0, 0, NOW(), 0, NOW())",
                username, name);
        return jdbcTemplate.queryForObject(
                "SELECT id FROM user_info WHERE username = ?", Integer.class, username);
    }

    private ResponseEntity<String> exchangeJson(HttpMethod method, String url, String json,
            String internalKey) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (internalKey != null) {
            headers.set("X-Internal-Key", internalKey);
        }
        return restTemplate.exchange(url, method, new HttpEntity<>(json, headers), String.class);
    }

    private JsonNode parse(ResponseEntity<String> response) throws Exception {
        return objectMapper.readTree(response.getBody());
    }
}
