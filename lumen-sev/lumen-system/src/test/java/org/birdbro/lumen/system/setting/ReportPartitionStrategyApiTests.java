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
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The report partition strategy proof (report-partition-sev tasks 2.2/2.3; spec delta
 * exam-setting ADDED "Report Partition Strategy Config"): the switch semantics -
 * MERGE_ALL upserts exactly one live row per modality, SPLIT_ALL deletes it (the
 * no-row split default is structural, the table never carries a SPLIT_ALL state) -
 * the internal map read answers configured rows only, X-Internal-Key gated.
 * Timestamped fixtures, hard-deleted afterwards (user ruling 2026-11-07).
 */
class ReportPartitionStrategyApiTests extends SettingIntegrationTestBase {

    private static final String URL = "/api/v1/setting/partition-strategies";
    private static final String INTERNAL_URL = "/api/v1/setting/internal/partition-strategies";

    /** The test key both sides agree on (application-test.yml, the /issue family). */
    private static final String INTERNAL_KEY = "nr-tests-internal-key";

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @org.junit.jupiter.api.AfterEach
    void sweepFixtures() {
        // the timestamped-fixture ruling: hard-delete the UT* residue after each test
        jdbcTemplate.update("DELETE FROM report_partition_strategy WHERE modality LIKE 'UT%'");
    }

    @Test
    void switchSemanticsUpsertOnceDeleteAndAbsorbFlips() throws Exception {
        String modality = "UT" + System.currentTimeMillis();

        // flip ON: MERGE_ALL inserts the row
        JsonNode flip = put(modality, "MERGE_ALL");
        assertEquals("200", flip.path("code").asText(), "the MERGE flip must succeed");
        assertEquals(1, liveRows(modality), "the MERGE flip lands exactly one live row");

        // flip ON again: the upsert never duplicates (the per-modality uniqueness)
        put(modality, "MERGE_ALL");
        assertEquals(1, liveRows(modality), "a repeated MERGE flip must not duplicate");

        // flip OFF: SPLIT_ALL deletes the row - the no-row split default is structural
        JsonNode off = put(modality, "SPLIT_ALL");
        assertEquals("200", off.path("code").asText(), "the SPLIT flip must succeed");
        assertEquals(0, liveRows(modality), "the SPLIT flip removes the row");

        // flip OFF again with no row: a no-op success, never an error
        JsonNode offAgain = put(modality, "SPLIT_ALL");
        assertEquals("200", offAgain.path("code").asText(),
                "SPLIT on an absent row is a no-op success");
    }

    @Test
    void unknownTokenRefused() throws Exception {
        String modality = "UT" + System.currentTimeMillis();
        JsonNode refused = put(modality, "FOO_ALL");
        assertTrue(!"200".equals(refused.path("code").asText()),
                "an unknown strategy token must be refused: " + refused);
        assertEquals(0, liveRows(modality), "a refused flip must not write any row");
    }

    @Test
    void internalMapAnswersConfiguredRowsOnlyBehindTheKey() throws Exception {
        String modality = "UT" + System.currentTimeMillis();

        // without the internal key the map read is refused (the interceptor gate)
        JsonNode gateless = parse(exchangeJson(HttpMethod.GET, INTERNAL_URL, null, null));
        assertTrue(!"200".equals(gateless.path("code").asText()),
                "the internal map must stay behind the X-Internal-Key gate");

        put(modality, "MERGE_ALL");
        JsonNode keyed = parse(exchangeJson(HttpMethod.GET, INTERNAL_URL, null, internalHeaders()));
        assertEquals("200", keyed.path("code").asText(), "the keyed map read must succeed");
        assertEquals("MERGE_ALL", keyed.path("data").path(modality).asText(),
                "the map carries the configured modality verbatim");

        // a deleted row leaves the map - absence IS the split default
        put(modality, "SPLIT_ALL");
        JsonNode after = parse(exchangeJson(HttpMethod.GET, INTERNAL_URL, null, internalHeaders()));
        assertTrue(after.path("data").path(modality).isMissingNode(),
                "the map must omit the deleted modality (absence = split default)");
    }

    private JsonNode put(String modality, String strategy) throws Exception {
        HttpHeaders headers = bearer(fullPermToken());
        headers.setContentType(MediaType.APPLICATION_JSON);
        return parse(exchangeJson(HttpMethod.PUT, URL + "/" + modality,
                "{\"strategy\":\"" + strategy + "\"}", headers));
    }

    private int liveRows(String modality) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM report_partition_strategy "
                + "WHERE modality = ? AND deleted = 0", Integer.class, modality);
        return count == null ? 0 : count;
    }

    private HttpHeaders internalHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Internal-Key", INTERNAL_KEY);
        return headers;
    }

    /** The JWT helper returns the bare token string - the Bearer prefix rides here. */
    private HttpHeaders bearer(String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.set("Authorization", "Bearer " + token);
        return headers;
    }

    private ResponseEntity<String> exchangeJson(HttpMethod method, String url, String body,
            HttpHeaders headers) {
        HttpEntity<String> entity = new HttpEntity<>(body, headers);
        return restTemplate.exchange(url, method, entity, String.class);
    }

    private JsonNode parse(ResponseEntity<String> response) throws Exception {
        assertTrue(response.getStatusCode().is2xxSuccessful(), "HTTP transport must succeed");
        return objectMapper.readTree(response.getBody());
    }
}
