package org.birdbro.lumen.patient;

import com.fasterxml.jackson.databind.JsonNode;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Patient-archive permission gate proof (patient-archive-correction-sev task 1.2; spec
 * delta patient-archive "Patient Archive Access Control"): the public archive surface
 * gates behind {@code patient:archive:*} — the page list + detail read
 * {@code patient:archive:list}, the demographics update + the merge confirmation
 * {@code patient:archive:update}; an authenticated perm-less caller answers the A0301
 * deny envelope over the HTTP-200 transport and a tokenless caller the "203" entry
 * point, both BEFORE any row changes. The internal Feign surface is UNTOUCHED (the
 * internal-key guard covers it — {@code PatientInternalApiTests} pins that surface).
 *
 * <p>House {@code AuthPermEnforcementTests} mechanics over the {@code
 * PatientApiTestBase} run identity: mint WITH the perm to prove the pass-through, mint
 * WITHOUT it to prove the refusal; timestamped fixtures + the {@code b4} registry sweep
 * (user ruling 2026-11-07). RED-first: while no {@code @PreAuthorize} stands on the
 * controller, every DENY assertion below fails (the endpoint answers 200); the
 * pass-through assertions are regression guards that pass before AND after.</p>
 *
 * @author birdbro
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PatientArchivePermGateTests extends PatientApiTestBase {

    private static final String PATIENTS_URL = "/api/v1/patient/patients";

    @Autowired
    private org.springframework.boot.test.web.client.TestRestTemplate restTemplate;

    @Autowired
    private com.fasterxml.jackson.databind.ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void sweepBeforeTest() {
        PatientB4Fixtures.sweep(jdbcTemplate);
    }

    @AfterAll
    static void sweepAfterClass() {
        // the base sweeps the run identity; the archive fixtures sweep here
        // (the PatientApiTests discipline — each suite deletes its own inline)
    }

    /** Creates one b4-marked archive through the ungated create route; returns the id. */
    private int createArchive(long ts, String suffix) throws Exception {
        String body = "{\"idType\":\"01\",\"idNo\":\"B4GATE-" + ts + suffix + "\","
                + "\"name\":\"b4门控" + suffix + ts + "\",\"gender\":1,\"phone\":\"138" + ts + "\"}";
        JsonNode created = parse(exchangeJson(HttpMethod.POST, PATIENTS_URL, body, mintToken()));
        assertEquals("200", created.path("code").asText(),
                "the ungated create must succeed: " + created);
        int id = created.path("data").path("id").asInt(-1);
        assertTrue(id > 0, "the create must return the archive id");
        PatientB4Fixtures.registerArchive(id);
        return id;
    }

    @Test
    void permLessCallerIsDeniedOnEveryArchiveRoute() throws Exception {
        long ts = System.currentTimeMillis();
        int archiveId = createArchive(ts, "a");
        String permLess = mintToken();
        String newName = "b4门控被拒" + ts;

        // the page list
        JsonNode page = parse(exchangeJson(HttpMethod.GET,
                PATIENTS_URL + "?pageNum=1&pageSize=10", null, permLess));
        assertEquals("A0301", page.path("code").asText(),
                "a perm-less page read must deny A0301: " + page);

        // the detail
        JsonNode detail = parse(exchangeJson(HttpMethod.GET,
                PATIENTS_URL + "/" + archiveId, null, permLess));
        assertEquals("A0301", detail.path("code").asText(),
                "a perm-less detail read must deny A0301: " + detail);

        // the update — the denial fires BEFORE the controller (no row change)
        JsonNode deniedUpdate = parse(exchangeJson(HttpMethod.PUT,
                PATIENTS_URL + "/" + archiveId,
                "{\"idType\":\"01\",\"name\":\"" + newName + "\"}", permLess));
        assertEquals("A0301", deniedUpdate.path("code").asText(),
                "a perm-less update must deny A0301: " + deniedUpdate);
        String storedName = jdbcTemplate.queryForObject(
                "SELECT name FROM patient.patient_master WHERE id = ?", String.class, archiveId);
        assertNotEquals(newName, storedName,
                "the denied update must not reach the controller (no row change)");

        // the merge confirmation
        int survivorId = createArchive(ts, "b");
        JsonNode deniedMerge = parse(exchangeJson(HttpMethod.POST,
                PATIENTS_URL + "/" + archiveId + "/resolve-or-merge",
                "{\"survivorId\":" + survivorId + ",\"reason\":\"门控拒绝\"}", permLess));
        assertEquals("A0301", deniedMerge.path("code").asText(),
                "a perm-less merge must deny A0301: " + deniedMerge);
        Integer mergedInto = jdbcTemplate.queryForObject(
                "SELECT merged_into FROM patient.patient_master WHERE id = ?",
                Integer.class, archiveId);
        assertTrue(mergedInto == null,
                "the denied merge must not reach the controller (no merge stamp)");
    }

    @Test
    void tokenlessCallerAnswersTheEntryPoint() throws Exception {
        // the "203" entry-point precedence (the house deny semantics — the framework
        // entry answers BEFORE the perm chain)
        org.springframework.http.ResponseEntity<String> tokenless = exchangeJson(
                HttpMethod.GET, PATIENTS_URL + "?pageNum=1&pageSize=10", null, null);
        JsonNode body = parse(tokenless);
        assertEquals("203", body.path("code").asText(),
                "a tokenless call must answer the entry point's 203: " + body);
    }

    @Test
    void listPermReadsPageAndDetail() throws Exception {
        long ts = System.currentTimeMillis();
        int archiveId = createArchive(ts, "c");
        String listPerm = mintToken("patient:archive:list");

        JsonNode page = parse(exchangeJson(HttpMethod.GET,
                PATIENTS_URL + "?pageNum=1&pageSize=10&idNo=B4GATE-" + ts + "c", null, listPerm));
        assertEquals("200", page.path("code").asText(),
                "the list perm must read the page: " + page);
        assertEquals(archiveId, page.path("data").path("records").path(0).path("id").asInt(-1),
                "the typed idNo filter must find the fixture");

        JsonNode detail = parse(exchangeJson(HttpMethod.GET,
                PATIENTS_URL + "/" + archiveId, null, listPerm));
        assertEquals("200", detail.path("code").asText(),
                "the list perm must read the detail: " + detail);
    }

    @Test
    void updatePermAmendsAndConfirmsMerge() throws Exception {
        long ts = System.currentTimeMillis();
        int archiveId = createArchive(ts, "d");
        int survivorId = createArchive(ts, "e");
        String updatePerm = mintToken("patient:archive:update");

        JsonNode updated = parse(exchangeJson(HttpMethod.PUT,
                PATIENTS_URL + "/" + archiveId,
                "{\"idType\":\"01\",\"name\":\"b4门控改后" + ts + "\",\"phone\":\"139" + ts + "\"}",
                updatePerm));
        assertEquals("200", updated.path("code").asText(),
                "the update perm must amend the archive: " + updated);
        String storedName = jdbcTemplate.queryForObject(
                "SELECT name FROM patient.patient_master WHERE id = ?", String.class, archiveId);
        assertEquals("b4门控改后" + ts, storedName,
                "the permitted update must reach the controller");

        JsonNode merged = parse(exchangeJson(HttpMethod.POST,
                PATIENTS_URL + "/" + archiveId + "/resolve-or-merge",
                "{\"survivorId\":" + survivorId + ",\"reason\":\"门控放行合并\"}", updatePerm));
        assertEquals("200", merged.path("code").asText(),
                "the update perm must confirm the merge: " + merged);
    }

    // ===================== helpers (the PatientApiTests token flavor) =====================

    private org.springframework.http.ResponseEntity<String> exchangeJson(
            HttpMethod method, String url, String json, String token) {
        org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
        headers.setContentType(org.springframework.http.MediaType.APPLICATION_JSON);
        if (token != null) {
            headers.set("Authorization", "Bearer " + token);
        }
        return restTemplate.exchange(url, method,
                new org.springframework.http.HttpEntity<>(json, headers), String.class);
    }

    private JsonNode parse(org.springframework.http.ResponseEntity<String> response)
            throws Exception {
        return objectMapper.readTree(response.getBody());
    }
}
