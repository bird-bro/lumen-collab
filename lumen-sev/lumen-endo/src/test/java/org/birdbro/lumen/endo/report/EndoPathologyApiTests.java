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

    private static final String OPERATOR_D = "itendo3pd_" + System.currentTimeMillis();

    @AfterAll
    void sweepAfterClass() {
        EndoReportFixtures.sweep(jdbcTemplate);
        EndoReportFixtures.sweepOperator(jdbcTemplate, OPERATOR_D);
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
    void newDictValueIsAcceptedForEachResultCatalogue() throws Exception {
        long marker = stamp();
        String hpToken = "HP_TEST_" + marker % 10000000;
        String screenToken = "SCR_TEST_" + marker % 10000000;
        try {
            seedResultDictFixture(hpToken, screenToken);
            int orderId = seedDiagnosingOrder(marker);
            JsonNode saved = parse(putJson(REPORTS_URL + "/" + orderId + "/pathology",
                    "{\"hp\":\"" + hpToken + "\",\"hbsag\":\""
                            + screenToken + "\"}", operatorAToken()));
            assertEquals("200", saved.path("code").asText(),
                    "a live row from each dictionary passes: " + saved);
            assertEquals(1, countPathologyRows(orderId), "the dict-backed save creates one row");
            Integer rows = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM exam_report_pathology WHERE report_id = "
                            + "(SELECT id FROM exam_report_document WHERE order_id = ?) "
                            + "AND hp = ? AND hbsag = ?",
                    Integer.class, orderId, hpToken, screenToken);
            assertEquals(Integer.valueOf(1), rows.intValue(), "both dictionary values persist");
        }
        finally {
            sweepResultDictFixture(hpToken, screenToken);
        }
    }

    @Test
    void unknownTokenRefusesAndNamesItsResultDictionary() throws Exception {
        int hpOrderId = seedDiagnosingOrder(stamp());
        JsonNode hpRefused = parse(putJson(REPORTS_URL + "/" + hpOrderId + "/pathology",
                "{\"hp\":\"UNKNOWN\"}", operatorAToken()));
        assertEquals("A0400", hpRefused.path("code").asText(), "HP outside 1037 refuses: "
                + hpRefused);
        assertTrue(hpRefused.path("msg").asText().contains("幽门螺杆菌定性"),
                "the HP refusal names dictionary 1037: " + hpRefused);
        assertEquals(0, countPathologyRows(hpOrderId), "a refused HP save writes no row");

        int screenOrderId = seedDiagnosingOrder(stamp());
        JsonNode screenRefused = parse(putJson(REPORTS_URL + "/" + screenOrderId + "/pathology",
                "{\"hbsag\":\"UNKNOWN\"}", operatorAToken()));
        assertEquals("A0400", screenRefused.path("code").asText(), "screens outside 1036 refuse: "
                + screenRefused);
        assertTrue(screenRefused.path("msg").asText().contains("感染筛查定性"),
                "the screen refusal names dictionary 1036: " + screenRefused);
        assertEquals(0, countPathologyRows(screenOrderId), "a refused screen save writes no row");
    }

    @Test
    void legacyResultTokensRemainValid() throws Exception {
        int orderId = seedDiagnosingOrder(stamp());
        JsonNode saved = parse(putJson(REPORTS_URL + "/" + orderId + "/pathology",
                "{\"hp\":\"NOT_TESTED\",\"hbsag\":\"NEGATIVE\","
                        + "\"hcvAb\":\"POSITIVE\",\"hivAb\":\"NOT_CHECKED\","
                        + "\"tpAb\":\"NEGATIVE\"}", operatorAToken()));
        assertEquals("200", saved.path("code").asText(), "legacy tokens stay valid: " + saved);
        assertEquals("NOT_TESTED", saved.path("data").path("hp").asText(), "HP legacy token persists");
        assertEquals("NOT_CHECKED", saved.path("data").path("hivAb").asText(),
                "screen legacy token persists");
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
    void backfillTimelineRendersOperatorDetailAndStructuredChanges() throws Exception {
        int orderId = seedSignedOrder(stamp());
        JsonNode backfilled = parse(putJson(REPORTS_URL + "/" + orderId
                        + "/pathology/backfill",
                "{\"pathologyNo\":\"TL-1\",\"pathoFinding\":\"腺癌\","
                        + "\"pathoImpression\":\"中度分化\"}", operatorAToken()));
        assertEquals("200", backfilled.path("code").asText(), "the backfill succeeds: "
                + backfilled);
        org.mockito.Mockito.when(systemUserApi.listInternalByIds(
                org.mockito.ArgumentMatchers.any()))
                .thenAnswer(inv -> org.birdbro.common.core.R.ofSuccess(java.util.List.of(
                        org.birdbro.lumen.feign.system.UserInternalSummary.builder()
                                .id(runUserId().intValue())
                                .name("病理回填医生").build())));

        JsonNode operations = parse(getJson(REPORTS_URL + "/" + orderId + "/operations",
                operatorAToken()));
        JsonNode entry = findAction(operations.path("data"), "PATHOLOGY_BACKFILL");
        assertEquals("病理回填医生", entry.path("operatorName").asText(),
                "the timeline renders the resolved operator");
        assertEquals("TL-1", entry.path("detail").asText(),
                "the timeline renders the human pathology-number detail");
        String changes = entry.path("changes").toString();
        assertTrue(changes.contains("病理号") && changes.contains("TL-1")
                        && changes.contains("病理所见"),
                "the timeline renders structured result-section changes: " + changes);
        assertTrue(!entry.has("reportId") && !entry.has("pathologyId"),
                "internal report/pathology row ids do not surface: " + entry);
    }

    @Test
    void pathologySavesRefuseForeignOwnerOrSignedReportWithoutMutation() throws Exception {
        int orderId = seedDiagnosingOrder(stamp());
        JsonNode saved = parse(putJson(REPORTS_URL + "/" + orderId + "/pathology",
                "{\"pathologyNo\":\"P-OWNER\",\"biopsySite\":\"胃窦\","
                        + "\"hp\":\"POSITIVE\"}", operatorAToken()));
        assertEquals("200", saved.path("code").asText(), "the owner save succeeds: "
                + saved);
        int recordId = recordId(orderId);
        int oplogRows = countActionRows(orderId, "SAVE_DRAFT");

        JsonNode foreign = parse(putJson(REPORTS_URL + "/" + orderId + "/pathology",
                "{\"pathologyNo\":\"P-FOREIGN\"}", operatorDToken()));
        assertEquals("A0440", foreign.path("code").asText(),
                "a non-owner pathology save refuses: " + foreign);
        assertRecordUnchanged(orderId, recordId, "P-OWNER");
        assertEquals(oplogRows, countActionRows(orderId, "SAVE_DRAFT"),
                "a foreign-owner refusal writes no extra oplog row");

        parse(putJson(REPORTS_URL + "/" + orderId + "/draft", DRAFT_JSON,
                operatorAToken()));
        parse(postJson(REPORTS_URL + "/" + orderId + "/submit", null, operatorAToken()));
        int signedLogRows = countAllActionRows(orderId);
        JsonNode signed = parse(putJson(REPORTS_URL + "/" + orderId + "/pathology",
                "{\"pathologyNo\":\"P-SIGNED\"}", operatorAToken()));
        assertEquals("A0440", signed.path("code").asText(),
                "a signed-report diagnosis save refuses: " + signed);
        assertRecordUnchanged(orderId, recordId, "P-OWNER");
        assertEquals(signedLogRows, countAllActionRows(orderId),
                "a signed-report refusal writes no extra oplog row");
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

    private int recordId(int orderId) {
        return jdbcTemplate.queryForObject(
                "SELECT id FROM exam_report_pathology WHERE report_id = "
                        + "(SELECT id FROM exam_report_document WHERE order_id = ?)",
                Integer.class, orderId);
    }

    private void assertRecordUnchanged(int orderId, int recordId, String expectedNo) {
        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT id, pathology_no FROM exam_report_pathology WHERE id = ?", recordId);
        assertEquals(recordId, ((Number) row.get("id")).intValue(),
                "the refused save leaves the single record row");
        assertEquals(expectedNo, row.get("pathology_no"),
                "the refused save leaves the pathology number");
    }

    private int countAllActionRows(int orderId) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_order_operation_log WHERE order_id = ?",
                Integer.class, orderId);
    }

    private JsonNode findAction(JsonNode rows, String action) {
        for (JsonNode row : rows) {
            if (action.equals(row.path("action").asText())) {
                return row;
            }
        }
        return rows.path(-1);
    }

    private String operatorDToken() {
        Long uid = EndoReportFixtures.ensureOperatorClone(jdbcTemplate, OPERATOR_D);
        if (org.springframework.web.context.request.RequestContextHolder
                .getRequestAttributes() == null) {
            org.springframework.mock.web.MockHttpServletRequest mockRequest =
                    new org.springframework.mock.web.MockHttpServletRequest();
            mockRequest.addHeader("User-Agent", "endo-pathology-tests/1.0");
            mockRequest.setRemoteAddr("127.0.0.1");
            org.springframework.web.context.request.RequestContextHolder
                    .setRequestAttributes(
                            new org.springframework.web.context.request
                                    .ServletRequestAttributes(mockRequest));
        }
        org.birdbro.common.core.pojo.user.UserEntry entry =
                new org.birdbro.common.core.pojo.user.UserEntry();
        entry.setOid(RUN_OID);
        org.birdbro.common.core.pojo.user.UserSign sign =
                new org.birdbro.common.core.pojo.user.UserSign();
        sign.setUid(uid.intValue());
        sign.setAccount(OPERATOR_D);
        sign.setName("it-endo3 pathology operator D");
        sign.setEnable(1);
        sign.setEntry(entry);
        java.util.Set<String> perms = new java.util.LinkedHashSet<>();
        perms.add("endo:report:pathology");
        org.birdbro.common.core.pojo.user.UserLogin login =
                new org.birdbro.common.core.pojo.user.UserLogin(uid.intValue(), sign, perms);
        return tokenService.createToken(login);
    }

    private void seedResultDictFixture(String hpToken, String screenToken) {
        jdbcTemplate.update("INSERT INTO public.dict_detail "
                + "(id, ca_id, code, value, sort, enable, deleted) "
                + "VALUES (1037991, 1037, 103791, ?, 99, 1, 0)", hpToken);
        jdbcTemplate.update("INSERT INTO public.dict_detail "
                + "(id, ca_id, code, value, sort, enable, deleted) "
                + "VALUES (1036991, 1036, 103691, ?, 99, 1, 0)", screenToken);
    }

    private void sweepResultDictFixture(String hpToken, String screenToken) {
        jdbcTemplate.update("DELETE FROM public.dict_detail WHERE id IN (?, ?)",
                1037991, 1036991);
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
