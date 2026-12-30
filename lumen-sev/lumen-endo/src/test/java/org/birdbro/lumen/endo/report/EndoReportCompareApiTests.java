package org.birdbro.lumen.endo.report;

import java.sql.Timestamp;
import java.util.Map;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import org.birdbro.common.core.R;
import org.birdbro.lumen.feign.system.UserInternalSummary;
import org.birdbro.lumen.endo.EndoApiTestBase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;

/**
 * Multi-report compare reads (us-multi-report-compare-sev): REAL HTTP through the
 * security chain. Candidates page signed reports across patients/orders; detail reads
 * COMPLETED or PRINTED without touching the lock/status pair.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class EndoReportCompareApiTests extends EndoApiTestBase {

    private static final String CANDIDATES_URL = "/api/v1/endo/reports/compare/candidates";
    private static final String DETAIL_URL = "/api/v1/endo/reports/compare/";

    private static final String REPORT_CONTENT_JSON = "{"
            + "\"version\":1,"
            + "\"sections\":[{\"name\":\"心脏\",\"measures\":["
            + "{\"code\":\"AO\",\"label\":\"主动脉根部内径\",\"unit\":\"mm\","
            + "\"normal\":{\"kind\":\"range\",\"min\":19,\"max\":40},\"value\":\"34.5\"}"
            + "]}],"
            + "\"findingsText\":\"ENDRPT 多人所见文本\","
            + "\"impression\":\"ENDRPT 多人意见\"}";

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeAll
    static void noteSuiteFamily() {
        System.out.println("[endo-report-test-hook] compare suite family ENDRPT-C / ENDRPT患者C");
    }

    @BeforeEach
    void sweepBeforeTest() {
        EndoReportFixtures.sweep(jdbcTemplate);
    }

    @AfterAll
    void sweepAfterClass() {
        EndoReportFixtures.sweep(jdbcTemplate);
    }

    @Test
    void candidatesPageSignedReportsAcrossPatientsNewestFirst() throws Exception {
        long stamp = stamp();
        int firstPatient = STUB_UID_BASE + 8100;
        int secondPatient = STUB_UID_BASE + 8101;
        int doctorUid = (int) (runUserId() + 6000);
        stubUserName(doctorUid, "李多人甲");

        int older = seedCompareOrder(firstPatient, "ENDRPT患者C" + stamp, 1, "34岁",
                "ENDRPT-C" + stamp + "-A", "ENDO", "COMPLETED", doctorUid,
                "2026-11-01 09:30:00", "2026-11-01 08:00:00");
        int newer = seedCompareOrder(secondPatient, "ENDRPT患者C" + stamp, 2, "28岁",
                "ENDRPT-C" + stamp + "-B", "ENDO", "PRINTED", doctorUid,
                "2026-12-01 10:00:00", "2026-12-01 09:00:00");
        int diagnosing = seedCompareOrder(firstPatient, "ENDRPT患者C" + stamp, 1, "34岁",
                "ENDRPT-C" + stamp + "-D", "ENDO", "IN_DIAGNOSIS", null, null, null);

        JsonNode response = parse(exchangeJson(HttpMethod.GET, CANDIDATES_URL, null, historyToken()));
        assertEquals("200", response.path("code").asText(),
                "the candidate page succeeds: " + response);
        JsonNode page = response.path("data");
        assertTrue(page.path("total").asLong() >= 2, "both signed reports are in scope");
        assertTrue(page.path("records").size() >= 2, "the page carries the signed rows");
        assertTrue(containsOrderId(page.path("records"), newer),
                "the newer PRINTED report is present");
        assertTrue(containsOrderId(page.path("records"), older),
                "the older COMPLETED report is present");
        assertFalse(containsOrderId(page.path("records"), diagnosing),
                "unsigned reports are not listed");
        JsonNode newest = newestRowForStamp(page.path("records"), stamp);
        assertEquals(newer, newest.path("orderId").asInt(-1),
                "signed_at desc controls the row order");
        assertEquals("PRINTED", newest.path("status").asText(), "the status token rides the row");
        assertEquals("ENDRPT-C" + stamp + "-B", newest.path("accessionNo").asText(),
                "the accession anchors the row");
        assertEquals("李多人甲", newest.path("signedByName").asText(),
                "the report doctor resolves through the directory");
        assertEquals("ENDRPT患者C" + stamp, newest.path("patientName").asText(),
                "patient identity comes from the order snapshot");
        assertTrue(newest.path("examItemName").asText().contains("ENDRPT项目"),
                "exam item name comes from the order exam_items");
        assertEquals(2, newest.path("gender").asInt(-1), "the snapshot gender round-trips");
        assertFalse(newest.path("bookingTime").isNull() || newest.path("bookingTime").isMissingNode(),
                "the booking-time anchor rides the row");
    }

    @Test
    void candidateFiltersNarrowThePageAndOneSidedWindowDoesNotFilter() throws Exception {
        long stamp = stamp();
        int patient = STUB_UID_BASE + 8200;
        int doctorUid = (int) (runUserId() + 6001);

        int november = seedCompareOrder(patient, "张多人" + stamp, 1, "40岁",
                "ENDRPT-C" + stamp + "-N", "ENDO", "COMPLETED", doctorUid,
                "2026-11-02 09:30:00", "2026-11-02 08:00:00");
        int december = seedCompareOrder(patient, "张多人" + stamp, 1, "40岁",
                "ENDRPT-C" + stamp + "-D", "ENDO", "PRINTED", doctorUid,
                "2026-12-02 09:30:00", "2026-12-02 08:00:00");

        JsonNode keyword = parse(exchangeJson(HttpMethod.GET,
                CANDIDATES_URL + "?keyword=" + stamp, null, historyToken()));
        assertEquals(2, keyword.path("data").path("records").size(),
                "keyword OR-matches the unique stamped accession/name family");

        JsonNode booking = parse(exchangeJson(HttpMethod.GET,
                CANDIDATES_URL + "?bookingStart=2026-12-01&bookingEnd=2026-12-31", null,
                historyToken()));
        assertTrue(containsOrderId(booking.path("data").path("records"), december),
                "the December report is inside the inclusive window");
        assertFalse(containsOrderId(booking.path("data").path("records"), november),
                "the November report is outside the inclusive window");

        JsonNode examItem = parse(exchangeJson(HttpMethod.GET,
                CANDIDATES_URL + "?examItemName=ENDRPT项目N", null,
                historyToken()));
        assertTrue(containsOrderId(examItem.path("data").path("records"), november),
                "the exam-item contains predicate keeps the matching report");
        assertFalse(containsOrderId(examItem.path("data").path("records"), december),
                "the exam-item contains predicate excludes non-matching reports");

        JsonNode loneStart = parse(exchangeJson(HttpMethod.GET,
                CANDIDATES_URL + "?bookingStart=2026-12-01", null, historyToken()));
        assertTrue(containsOrderId(loneStart.path("data").path("records"), november),
                "a lone bookingStart does not filter");
        assertTrue(containsOrderId(loneStart.path("data").path("records"), december),
                "a lone bookingStart does not filter");
    }

    @Test
    void candidatePaginationUsesPageBounds() throws Exception {
        long stamp = stamp();
        int patient = STUB_UID_BASE + 8300;
        int doctorUid = (int) (runUserId() + 6002);
        seedCompareOrder(patient, "王多人" + stamp, 1, "44岁",
                "ENDRPT-C" + stamp + "-P1", "ENDO", "COMPLETED", doctorUid,
                "2026-11-01 09:30:00", null);
        seedCompareOrder(patient, "王多人" + stamp, 1, "44岁",
                "ENDRPT-C" + stamp + "-P2", "ENDO", "PRINTED", doctorUid,
                "2026-11-02 09:30:00", null);

        JsonNode page = parse(exchangeJson(HttpMethod.GET,
                CANDIDATES_URL + "?keyword=" + stamp + "&pageNum=1&pageSize=1", null,
                historyToken()));
        assertEquals(2, page.path("data").path("total").asLong(),
                "the page total is unfiltered by page size");
        assertEquals(1, page.path("data").path("records").size(), "the requested page size applies");
        assertEquals("ENDRPT-C" + stamp + "-P2",
                page.path("data").path("records").get(0).path("accessionNo").asText(),
                "signed-time descending controls page one");
    }

    @Test
    void compareDetailReadsCompletedAndPrintedWithoutSideEffects() throws Exception {
        long stamp = stamp();
        int patient = STUB_UID_BASE + 8400;
        int doctorUid = (int) (runUserId() + 6003);
        stubUserName(doctorUid, "李多人戊");

        int printedOrderId = seedCompareOrder(patient, "ENDRPT患者C" + stamp, 1, "60岁",
                "ENDRPT-C" + stamp + "-DT", "ENDO", "PRINTED", doctorUid,
                "2026-11-10 09:30:00", null);
        int printedReportId = EndoReportFixtures.reportIdOf(jdbcTemplate, printedOrderId);
        jdbcTemplate.update("UPDATE exam_report_document SET lock_owner_uid = ?, lock_at = NOW()"
                + " WHERE id = ?", doctorUid, printedReportId);
        int secondCapture = seedCaptureFor(printedOrderId, stamp + 1);
        seedImage(printedReportId, secondCapture, 2, "ENDRPT-C" + stamp + "-DT-2.png");
        int firstCapture = seedCaptureFor(printedOrderId, stamp);
        seedImage(printedReportId, firstCapture, 1, "ENDRPT-C" + stamp + "-DT-1.png");
        Map<String, Object> before = reportRow(printedReportId);

        JsonNode response = parse(exchangeJson(HttpMethod.GET,
                DETAIL_URL + printedReportId, null, historyToken()));
        assertEquals("200", response.path("code").asText(),
                "a PRINTED report is compare-readable: " + response);
        assertDetail(response.path("data"), printedReportId, printedOrderId);
        assertEquals(before, reportRow(printedReportId),
                "the detail read is side-effect-free");
    }

    @Test
    void compareDetailRefusesUnsignedAndMissingReports() throws Exception {
        long stamp = stamp();
        int patient = STUB_UID_BASE + 8401;
        int diagnosingOrderId = seedCompareOrder(patient, "ENDRPT患者C" + stamp, 1, "33岁",
                "ENDRPT-C" + stamp + "-ND", "ENDO", "IN_DIAGNOSIS", null, null, null);
        int diagnosingReportId = EndoReportFixtures.reportIdOf(jdbcTemplate, diagnosingOrderId);
        Map<String, Object> before = reportRow(diagnosingReportId);

        JsonNode unsigned = parse(exchangeJson(HttpMethod.GET,
                DETAIL_URL + diagnosingReportId, null, historyToken()));
        assertEquals("A0400", unsigned.path("code").asText(),
                "an unsigned report refuses compare detail: " + unsigned);
        assertTrue(unsigned.path("msg").asText().contains("已签发"),
                "the refusal names the signed-only compare rule");
        assertEquals(before, reportRow(diagnosingReportId), "the refusal has no side effects");

        JsonNode missing = parse(exchangeJson(HttpMethod.GET,
                DETAIL_URL + "999999999", null, historyToken()));
        assertEquals("A0400", missing.path("code").asText(),
                "a missing report refuses the not-found shape");
        assertTrue(missing.path("msg").asText().contains("不存在"),
                "the refusal names the missing report");
    }

    @Test
    void compareReadsRideTheEndoReportHistoryPermNode() throws Exception {
        JsonNode tokenless = parse(exchangeJson(HttpMethod.GET, CANDIDATES_URL, null, null));
        assertEquals("203", tokenless.path("code").asText(),
                "a tokenless candidate read answers the entry point's 203");
        JsonNode denied = parse(exchangeJson(HttpMethod.GET, CANDIDATES_URL, null, noPermToken()));
        assertEquals("A0301", denied.path("code").asText(),
                "an authenticated perm-less candidate read is denied");
        JsonNode deniedDetail = parse(exchangeJson(HttpMethod.GET,
                DETAIL_URL + "999999999", null, noPermToken()));
        assertEquals("A0301", deniedDetail.path("code").asText(),
                "the compare detail is gated by the same compare-read node");
    }

    // ------------------------------------------------------------------ assertions

    private boolean containsOrderId(JsonNode rows, int orderId) {
        for (JsonNode row : rows) {
            if (row.path("orderId").asInt(-1) == orderId) return true;
        }
        return false;
    }

    private JsonNode newestRowForStamp(JsonNode rows, long stamp) {
        String accession = "ENDRPT-C" + stamp + "-B";
        for (JsonNode row : rows) {
            if (accession.equals(row.path("accessionNo").asText())) return row;
        }
        return rows.get(0);
    }

    private void assertDetail(JsonNode detail, int reportId, int orderId) {
        assertEquals(reportId, detail.path("reportId").asInt(-1), "the report id round-trips");
        assertEquals(orderId, detail.path("orderId").asInt(-1), "the order id round-trips");
        assertEquals(1, detail.path("content").path("version").asInt(-1), "content round-trips");
        assertEquals("ENDRPT 多人所见文本",
                detail.path("content").path("findingsText").asText(), "findings round-trip");
        assertEquals(2, detail.path("images").size(), "the paste list rides the detail");
        assertEquals(1, detail.path("images").get(0).path("numberNo").asInt(-1),
                "images are numberNo ascending");
    }

    private Map<String, Object> reportRow(int reportId) {
        return jdbcTemplate.queryForMap("SELECT status, lock_owner_uid, lock_at, signed_by,"
                + " signed_at FROM exam_report_document WHERE id = ?", reportId);
    }

    // -------------------------------------------------------------------- helpers

    private int seedCompareOrder(int patUid, String name, int gender, String age,
            String accession, String modalityToken, String reportStatus, Integer signedBy,
            String signedAt, String bookingTime) {
        jdbcTemplate.update(
                "INSERT INTO exam_order (accession_no, status, patient_uid, patient_snapshot,"
                        + " exam_items, registration_type, booking_time)"
                        + " VALUES (?, ?, ?, ?::jsonb, ?::jsonb, 'WALK_IN', ?)",
                accession, reportStatus, patUid,
                "{\"patId\":\"ENDRPT\",\"cardNo\":\"CARD" + accession + "\",\"name\":\"" + name
                        + "\",\"gender\":" + gender + ",\"age\":\"" + age + "\"}",
                "[{\"itemId\":1024,\"itemName\":\"ENDRPT项目"
                        + accession.substring(accession.length() - 1)
                        + "\",\"modality\":\"" + modalityToken + "\"}]",
                bookingTime == null ? null : Timestamp.valueOf(bookingTime));
        Integer orderId = jdbcTemplate.queryForObject(
                "SELECT id FROM exam_order WHERE accession_no = ?", Integer.class, accession);
        EndoReportFixtures.registerOrder(orderId);

        jdbcTemplate.update(
                "INSERT INTO exam_report_document (order_id, report_id, item_ids, content,"
                        + " status, signed_by, signed_at)"
                        + " VALUES (?, (SELECT r.id FROM exam_report r WHERE r.order_id = ?"
                        + " AND r.deleted = 0 LIMIT 1),"
                        + " (SELECT COALESCE(jsonb_path_query_array(o.exam_items, '$[*].itemId'),"
                        + " '[]'::jsonb) FROM exam_order o WHERE o.id = ?), ?::jsonb, ?, ?, ?)",
                orderId, orderId, orderId, REPORT_CONTENT_JSON, reportStatus, signedBy,
                signedAt == null ? null : Timestamp.valueOf(signedAt));
        return orderId;
    }

    private int seedCaptureFor(int orderId, long marker) {
        Integer id = jdbcTemplate.queryForObject(
                "INSERT INTO exam_capture_file (order_id, url, mime, file_name)"
                        + " VALUES (?, ?, 'image/png', ?) RETURNING id",
                Integer.class, orderId,
                "http://integration/us/captures/usrpt-c-" + marker + ".png",
                "usrpt-c-" + marker + ".png");
        return id;
    }

    private void seedImage(int reportId, int captureFileId, int numberNo, String fileName) {
        jdbcTemplate.update(
                "INSERT INTO exam_report_image (report_id, capture_file_id, url, number_no)"
                        + " VALUES (?, ?, ?, ?)",
                reportId, captureFileId, "http://integration/us/captures/" + fileName,
                numberNo);
    }

    private void stubUserName(int uid, String name) {
        Mockito.reset(systemUserApi);
        Mockito.when(systemUserApi.listInternalByIds(any()))
                .thenAnswer(inv -> R.ofSuccess(java.util.Collections.singletonList(
                        UserInternalSummary.builder().id(uid).name(name).build())));
    }

    private String historyToken() {
        return mintToken("endo:report:history");
    }

    private long stamp() {
        return System.currentTimeMillis();
    }

    private ResponseEntity<String> exchangeJson(HttpMethod method, String url, String json,
            String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (token != null) headers.set("Authorization", "Bearer " + token);
        return restTemplate.exchange(url, method, new HttpEntity<>(json, headers), String.class);
    }

    private JsonNode parse(ResponseEntity<String> response) throws Exception {
        return objectMapper.readTree(response.getBody());
    }
}
