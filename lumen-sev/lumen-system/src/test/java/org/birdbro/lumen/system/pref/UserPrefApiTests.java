package org.birdbro.lumen.system.pref;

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

import org.birdbro.common.core.pojo.user.UserLogin;
import org.birdbro.common.core.pojo.user.UserSign;
import org.birdbro.lumen.system.setting.SettingIntegrationTestBase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The user-preference endpoint proof (report-print-template task 2.1, spec delta
 * system-data "User Preference Storage"): per-user persistence with cross-user
 * isolation, the registry rejecting unregistered keys and out-of-ladder values
 * (nothing stored), and the absent row reading as the null default carrier. The
 * second identity mints in the same synthetic uid band; rows hard-delete inline
 * (the shared-server ruling) - the base sweep is the safety net.
 *
 * @author birdbro
 */
class UserPrefApiTests extends SettingIntegrationTestBase {

    private static final String PREFS_URL = "/api/v1/system/user-prefs/";
    private static final String KEY = "us.report.editorFontSize";
    private static final String UNREGISTERED_KEY = "no.such.pref";
    /** The second session identity for the isolation scenario (same synthetic band). */
    private static final int USER_B_UID = RUN_UID + 1;

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void putThenGetReturnsTheStoredValueAndEachUserKeepsTheirOwn() throws Exception {
        String tokenA = mintToken();
        String tokenB = mintUserBToken();
        try {
            ResponseEntity<String> stored = put(tokenA, KEY, "{\"value\":16}");
            assertEquals("200", parse(stored).path("code").asText(),
                    "the ladder value must store cleanly: " + stored);

            JsonNode gotA = get(tokenA, KEY);
            assertEquals(KEY, gotA.path("data").path("key").asText());
            assertEquals("16", gotA.path("data").path("value").asText(null),
                    "the stored value reads back (spec persist scenario)");

            // another user writes a DIFFERENT value for the same key
            assertEquals("200", parse(put(tokenB, KEY, "{\"value\":13}")).path("code").asText(),
                    "user B's own write must succeed");
            assertEquals("13", get(tokenB, KEY).path("data").path("value").asText(null),
                    "user B reads their own row");
            assertEquals("16", get(tokenA, KEY).path("data").path("value").asText(null),
                    "user A still reads their own row (cross-user isolation)");
        } finally {
            hardDeletePref(RUN_UID);
            hardDeletePref(USER_B_UID);
        }
    }

    @Test
    void unregisteredKeyIsRejectedAndStoresNothing() throws Exception {
        String token = mintToken();
        try {
            JsonNode rejected = parse(put(token, UNREGISTERED_KEY, "{\"value\":16}"));
            assertEquals("A0400", rejected.path("code").asText(),
                    "an unregistered key must reject with the validation envelope: " + rejected);
            Integer rows = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM system.user_pref WHERE pref_key = ?",
                    Integer.class, UNREGISTERED_KEY);
            assertEquals(Integer.valueOf(0), rows, "nothing must store for the bad key");
        } finally {
            hardDeletePref(RUN_UID);
        }
    }

    @Test
    void outOfLadderValueIsRejectedAndThePreviousValueSurvives() throws Exception {
        String token = mintToken();
        try {
            assertEquals("200", parse(put(token, KEY, "{\"value\":16}")).path("code").asText(),
                    "the seeded ladder value must store cleanly");

            JsonNode rejected = parse(put(token, KEY, "{\"value\":14}"));
            assertEquals("A0400", rejected.path("code").asText(),
                    "14 is off the 13/15/16/18 ladder (spec scenario): " + rejected);
            assertEquals("16", get(token, KEY).path("data").path("value").asText(null),
                    "the previously stored value survives the rejection");
            Integer rows = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM system.user_pref WHERE user_id = ? AND pref_key = ?",
                    Integer.class, RUN_UID, KEY);
            assertEquals(Integer.valueOf(1), rows, "the upsert keeps ONE row per user+key");
        } finally {
            hardDeletePref(RUN_UID);
        }
    }

    @Test
    void absentPreferenceReadsAsNull() throws Exception {
        String token = mintUserBToken();
        try {
            hardDeletePref(USER_B_UID); // deterministic start: the user holds no row
            JsonNode got = get(token, KEY);
            assertEquals("200", got.path("code").asText(), "an absent row is NOT an error: " + got);
            assertTrue(got.path("data").path("value").isNull(),
                    "the response carries the null value (client applies the default 14): " + got);
            assertEquals(KEY, got.path("data").path("key").asText());
        } finally {
            hardDeletePref(USER_B_UID);
        }
    }

    // ===================== helpers =====================

    /**
     * Mints the SECOND session identity ({@link #USER_B_UID}) through the same real
     * {@code TokenService} - the base's {@code mintToken} pins {@link #RUN_UID}, and
     * the isolation scenario needs two simultaneous identities; no perms (the
     * endpoints are authenticated-only self-service).
     */
    private String mintUserBToken() {
        if (org.springframework.web.context.request.RequestContextHolder.getRequestAttributes()
                == null) {
            org.springframework.mock.web.MockHttpServletRequest mockRequest =
                    new org.springframework.mock.web.MockHttpServletRequest();
            mockRequest.addHeader("User-Agent", "pref-integration-tests/1.0");
            mockRequest.setRemoteAddr("127.0.0.1");
            org.springframework.web.context.request.RequestContextHolder.setRequestAttributes(
                    new org.springframework.web.context.request.ServletRequestAttributes(
                            mockRequest));
        }
        UserSign sign = new UserSign();
        sign.setUid(USER_B_UID);
        sign.setAccount("it-pref_" + USER_B_UID);
        sign.setName("it-pref user B");
        sign.setEnable(1);
        return tokenService.createToken(new UserLogin(USER_B_UID, sign,
                new java.util.LinkedHashSet<>()));
    }

    /** Hard-deletes the uid's pref rows (live OR soft-deleted) - the shared-server ruling. */
    private void hardDeletePref(int uid) {
        jdbcTemplate.update("DELETE FROM system.user_pref WHERE user_id = ?", uid);
    }

    private ResponseEntity<String> put(String token, String key, String bodyJson) {
        return exchangeJson(HttpMethod.PUT, PREFS_URL + key, entity(bodyJson), token);
    }

    private JsonNode get(String token, String key) throws Exception {
        return parse(exchangeJson(HttpMethod.GET, PREFS_URL + key, null, token));
    }

    private HttpEntity<String> entity(String json) {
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
        return restTemplate.exchange(url, method, new HttpEntity<>(
                entity != null ? entity.getBody() : null, headers), String.class);
    }

    private JsonNode parse(ResponseEntity<String> response) throws Exception {
        org.junit.jupiter.api.Assertions.assertNotNull(response.getBody(),
                "every call must carry an envelope body");
        return objectMapper.readTree(response.getBody());
    }
}
