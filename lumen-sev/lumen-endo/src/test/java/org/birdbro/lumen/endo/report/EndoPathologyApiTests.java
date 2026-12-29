package org.birdbro.lumen.endo.report;

import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import org.birdbro.lumen.endo.EndoApiTestBase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Real-HTTP proof for the pathology record, backfill oplog and PDF re-version chain.
 *
 * @author birdbro
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class EndoPathologyApiTests extends EndoApiTestBase {

    private static final String REPORTS_URL = "/api/v1/endo/reports";
    private static final String DRAFT_JSON = "{\"version\":1,\"sections\":[],"
            + "\"findingsText\":\"病理套件所见\",\"impression\":\"病理套件意见\"}";

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void sweepBeforeTest() {
        EndoReportFixtures.sweep(jdbcTemplate);
    }

    @AfterAll
    void sweepAfterClass() {
        EndoReportFixtures.sweep(jdbcTemplate);
    }

    @Test
    void emptyReadAnswersAnEmptyFaceAndCreatesNoRow() throws Exception {
        int orderId = seedDiagnosingOrder(stamp());
        JsonNode read = parse(getJson(REPORTS_URL + "/" + orderId + "/pathology",
                operatorAToken()));
        assertEquals("200", read.path("code").asText(), "the empty read succeeds: " + read);
        assertTrue(read.path("data").path("pathologyNo").isMissingNode()
                        || read.path("data").path("pathologyNo").isNull(),
                "an absent record has no pathology number");
        assertEquals(0, countPathologyRows(orderId), "the empty read creates no row");
    }

    @Test
    void firstSaveCreatesTheSingleRowAndLaterSavesUpdateIt() throws Exception {
        int orderId = seedDiagnosingOrder(stamp());
        String body = "{\"pathologyNo\":\"P-1\",\"biopsySite\":\"胃窦\","
                + "\"pathoFinding\":\"慢性炎症\",\"pathoImpression\":\"浅表胃炎\","
                + "\"hp\":\"POSITIVE\",\"hbsag\":\"NEGATIVE\",\"hcvAb\":\"NOT_CHECKED\","
                + "\"hivAb\":\"NEGATIVE\",\"tpAb\":\"POSITIVE\"}";
        JsonNode saved = parse(putJson(REPORTS_URL + "/" + orderId + "/pathology",
                body, operatorAToken()));
        assertEquals("200", saved.path("code").asText(), "the first save succeeds: " + saved);
        assertEquals(1, countPathologyRows(orderId), "the first save creates exactly one row");
        JsonNode second = parse(putJson(REPORTS_URL + "/" + orderId + "/pathology",
                "{\"pathologyNo\":\"P-2\",\"biopsySite\":\"胃体\",\"pathoFinding\":\"溃疡\","
                        + "\"pathoImpression\":\"良性\",\"hp\":\"NEGATIVE\"}",
                operatorAToken()));
        assertEquals("P-2", second.path("data").path("pathologyNo").asText(),
                "the later save updates the same row");
        assertEquals(1, countPathologyRows(orderId), "never a second row");
        Integer logRows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_order_operation_log WHERE order_id = ? "
                        + "AND action = 'SAVE_DRAFT'", Integer.class, orderId);
        assertEquals(Integer.valueOf(2), logRows.intValue(),
                "diagnosis-window saves ride the SAVE_DRAFT envelope");
    }

    @Test
    void invalidClosedTokenRefusesAndWritesNoRow() throws Exception {
        int orderId = seedDiagnosingOrder(stamp());
        JsonNode refused = parse(putJson(REPORTS_URL + "/" + orderId + "/pathology",
                "{\"hp\":\"RED\"}", operatorAToken()));
        assertEquals("A0400", refused.path("code").asText(), "HP outside its token set refuses: "
                + refused);
        assertEquals(0, countPathologyRows(orderId), "a refused save leaves no row");
    }

    @Test
    void backfillOnCompletedAppendsOneVersionAndStructuredOplog() throws Exception {
        int orderId = seedSignedOrder(stamp());
        assertEquals(1, countPdfVersions(orderId), "the sign owns version 1");
        JsonNode backfilled = parse(putJson(REPORTS_URL + "/" + orderId
                        + "/pathology/backfill",
                "{\"pathologyNo\":\"BF-1\",\"pathoFinding\":\"腺癌\","
                        + "\"pathoImpression\":\"中度分化\"}", operatorAToken()));
        assertEquals("200", backfilled.path("code").asText(), "the backfill succeeds: "
                + backfilled);
        assertEquals("BF-1", backfilled.path("data").path("pathologyNo").asText(),
                "the result section persists");
        assertEquals("COMPLETED", reportStatus(orderId), "the report status stays COMPLETED");
        assertNotNull(backfilled.path("data").path("backfillAt"),
                "the face carries backfill attribution");
        List<Map<String, Object>> logs = jdbcTemplate.queryForList(
                "SELECT action, detail, changes FROM exam_order_operation_log "
                        + "WHERE order_id = ? AND action = 'PATHOLOGY_BACKFILL'", orderId);
        assertEquals(1, logs.size(), "one PATHOLOGY_BACKFILL row");
        assertEquals("BF-1", logs.get(0).get("detail"), "detail is the pathology number");
        String changes = String.valueOf(logs.get(0).get("changes"));
        assertTrue(changes.contains("病理号") && changes.contains("BF-1"),
                "the structured changes carry the result delta: " + changes);
        Map<String, Object> version = jdbcTemplate.queryForMap(
                "SELECT version, trigger_source, archive_status, generated_by "
                        + "FROM exam_report_pdf_version WHERE report_id = "
                        + "(SELECT id FROM exam_report_document WHERE order_id = ?) "
                        + "ORDER BY version DESC LIMIT 1", orderId);
        assertEquals(2, ((Number) version.get("version")).intValue(),
                "backfill appends version N+1");
        assertEquals("PATHOLOGY_BACKFILL", version.get("trigger_source"),
                "the version row carries the backfill trigger");
        assertEquals("FAILED", version.get("archive_status"),
                "the unreachable renderer settles FAILED after commit");
        assertNotNull(version.get("generated_by"), "the version row attributes the operator");
    }

    @Test
    void backfillAlsoWorksOnPrintedAndKeepsStatus() throws Exception {
        int orderId = seedSignedOrder(stamp());
        JsonNode printed = parse(postJson(REPORTS_URL + "/" + orderId + "/print", null,
                operatorAToken()));
        assertEquals("200", printed.path("code").asText(), "the print succeeds: " + printed);
        JsonNode backfilled = parse(putJson(REPORTS_URL + "/" + orderId
                        + "/pathology/backfill",
                "{\"pathologyNo\":\"BF-PRINT\"}", operatorAToken()));
        assertEquals("200", backfilled.path("code").asText(),
                "PRINTED accepts result-section backfill: " + backfilled);
        assertEquals("PRINTED", reportStatus(orderId), "backfill does not change PRINTED");
        assertEquals("BF-PRINT", backfilled.path("data").path("pathologyNo").asText(),
                "the result section persists");
    }

    @Test
    void unsignedBackfillRefusesWithoutLogOrVersion() throws Exception {
        int orderId = seedDiagnosingOrder(stamp());
        JsonNode refused = parse(putJson(REPORTS_URL + "/" + orderId + "/pathology/backfill",
                "{\"pathologyNo\":\"BF-X\"}", operatorAToken()));
        assertEquals("A0400", refused.path("code").asText(), "unsigned backfill refuses: "
                + refused);
        assertEquals(0, countActionRows(orderId, "PATHOLOGY_BACKFILL"),
                "a refused backfill writes no oplog row");
        assertEquals(0, countPdfVersions(orderId), "a refused backfill writes no version");
    }

    @Test
    void missingPermissionRefusesWithoutRowOrVersion() throws Exception {
        int orderId = seedSignedOrder(stamp());
        JsonNode refused = parse(putJson(REPORTS_URL + "/" + orderId + "/pathology/backfill",
                "{\"pathologyNo\":\"BF-P\"}", mintToken("endo:report:enter")));
        assertEquals("A0301", refused.path("code").asText(),
                "missing endo:report:backfill refuses: " + refused);
        assertEquals(0, countActionRows(orderId, "PATHOLOGY_BACKFILL"),
                "a permission refusal writes no oplog row");
        assertEquals(1, countPdfVersions(orderId), "only the sign-time version exists");
    }

    private int seedDiagnosingOrder(long marker) throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, marker);
        parse(postJson(REPORTS_URL + "/" + orderId + "/enter", null, operatorAToken()));
        return orderId;
    }

    private int seedSignedOrder(long marker) throws Exception {
        int orderId = seedDiagnosingOrder(marker);
        parse(putJson(REPORTS_URL + "/" + orderId + "/draft", DRAFT_JSON, operatorAToken()));
        parse(postJson(REPORTS_URL + "/" + orderId + "/submit", null, operatorAToken()));
        return orderId;
    }

    private int countPathologyRows(int orderId) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_report_pathology WHERE report_id = "
                        + "(SELECT id FROM exam_report_document WHERE order_id = ?)",
                Integer.class, orderId);
    }

    private int countActionRows(int orderId, String action) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_order_operation_log WHERE order_id = ? "
                        + "AND action = ?", Integer.class, orderId, action);
    }

    private int countPdfVersions(int orderId) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_report_pdf_version WHERE report_id = "
                        + "(SELECT id FROM exam_report_document WHERE order_id = ?)",
                Integer.class, orderId);
    }

    private String reportStatus(int orderId) {
        return jdbcTemplate.queryForObject(
                "SELECT status FROM exam_report_document WHERE order_id = ?",
                String.class, orderId);
    }

    private String operatorAToken() {
        return mintToken("endo:report:enter", "endo:report:draft", "endo:report:submit",
                "endo:report:pathology", "endo:report:backfill");
    }

    private ResponseEntity<String> getJson(String url, String token) {
        return exchangeJson(HttpMethod.GET, url, null, token);
    }

    private ResponseEntity<String> postJson(String url, String json, String token) {
        return exchangeJson(HttpMethod.POST, url, json, token);
    }

    private ResponseEntity<String> putJson(String url, String json, String token) {
        return exchangeJson(HttpMethod.PUT, url, json, token);
    }

    private ResponseEntity<String> exchangeJson(HttpMethod method, String url, String json,
            String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (token != null) {
            headers.set("Authorization", "Bearer " + token);
        }
        return restTemplate.exchange(url, method, new HttpEntity<>(json, headers),
                String.class);
    }

    private JsonNode parse(ResponseEntity<String> response) throws Exception {
        return objectMapper.readTree(response.getBody());
    }

    private long stamp() {
        return System.currentTimeMillis();
    }
}
