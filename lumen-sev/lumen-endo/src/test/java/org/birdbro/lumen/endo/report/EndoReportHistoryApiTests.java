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
import org.birdbro.lumen.endo.EndoIntegrationTestBase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;

/**
 * The cross-order history-compare proof (endo-report-workflow-sev batch 4, tasks
 * 4.2-4.4; specs/exam-report "Cross-Order History Read" - the two WHEN/THEN scenarios
 * ARE the acceptance gate), REAL HTTP through the test-server bootstrap under the REAL
 * security chain: the history read answers the patient's ALL COMPLETED reports (any
 * modality order the patient owns - no modality filter) newest first with the
 * compare-drawer list fields, the same-name read answers OTHER patients' COMPLETED
 * reports sharing the name (the current patient's own reports excluded) newest first,
 * and the detail read carries content + paste list with NO lock and NO status side
 * effects (a missing or non-COMPLETED report refuses the not-found shape). The reads
 * ride the V63 {@code endo:report:history} node; patient identity/exam item come from
 * the ORDER aggregate (the exam-time snapshot jsonb + the item name snapshots - the
 * patient-domain no-redundant-snapshot decision, never a copied patient row), the
 * 报告医师 name joins through the system user directory seam ({@code @MockBean}).
 *
 * <p>Fixtures ride the suite's {@code ENDRPT-H} accession family and the
 * {@code ENDRPT患者} snapshot-name family (the {@code EndoReportFixtures} sweep keys) -
 * hard DELETE only (user ruling 2026-11-07).</p>
 *
 * @author birdbro
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class EndoReportHistoryApiTests extends EndoApiTestBase {

    private static final String HISTORY_URL = "/api/v1/endo/reports/history";

    /**
     * The seeded report's content document (the detail round-trip yardstick): a
     * two-sided range measure, findingsText and impression prose.
     */
    private static final String REPORT_CONTENT_JSON = "{"
            + "\"version\":1,"
            + "\"sections\":[{\"name\":\"心脏\",\"measures\":["
            + "{\"code\":\"AO\",\"label\":\"主动脉根部内径\",\"unit\":\"mm\","
            + "\"normal\":{\"kind\":\"range\",\"min\":19,\"max\":40},\"value\":\"34.5\"}"
            + "]}],"
            + "\"findingsText\":\"ENDRPT 历史所见文本\","
            + "\"impression\":\"ENDRPT 历史意见\"}";

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeAll
    static void noteSuiteFamily() {
        System.out.println("[endo-report-test-hook] history suite family ENDRPT-H / ENDRPT患者H");
    }

    @BeforeEach
    void sweepBeforeTest() {
        EndoReportFixtures.sweep(jdbcTemplate);
    }

    @AfterAll
    void sweepAfterClass() {
        EndoReportFixtures.sweep(jdbcTemplate);
    }

    // ------------------------------------- 4.2 the patient's completed reports

    @Test
    void historyListsThisPatientsCompletedReportsNewestFirst() throws Exception {
        long stamp = stamp();
        int patUid = STUB_UID_BASE + 7100;
        int doctorUid = (int) (runUserId() + 5000);
        stubUserName(doctorUid, "李历史甲");

        int olderOrderId = seedHistoryOrder(patUid, "ENDRPT患者H" + stamp, 1, "34岁",
                "ENDRPT-H" + stamp + "-A", "ENDO",
                "COMPLETED", doctorUid, "2026-11-01 09:30:00");
        int newerOrderId = seedHistoryOrder(patUid, "ENDRPT患者H" + stamp, 1, "34岁",
                "ENDRPT-H" + stamp + "-B", "ENDO",
                "COMPLETED", doctorUid, "2026-12-01 10:00:00");
        int draftingOrderId = seedHistoryOrder(patUid, "ENDRPT患者H" + stamp, 1, "34岁",
                "ENDRPT-H" + stamp + "-C", "ENDO",
                "IN_DIAGNOSIS", null, null);

        JsonNode response = parse(exchangeJson(HttpMethod.GET,
                HISTORY_URL + "?patUid=" + patUid, null, historyToken()));
        assertEquals("200", response.path("code").asText(),
                "the history read must succeed through the real chain: " + response);
        JsonNode rows = response.path("data");
        assertEquals(2, rows.size(),
                "every COMPLETED report returns - the in-diagnosis one is absent");
        JsonNode first = rows.get(0);
        JsonNode second = rows.get(1);
        assertEquals(newerOrderId, first.path("orderId").asInt(-1),
                "the NEWEST diagnosed report answers first (signed_at descending)");
        assertEquals(olderOrderId, second.path("orderId").asInt(-1),
                "the older report answers second");
        assertTrue(first.path("reportId").asInt(-1) > 0,
                "the row carries the reportId anchor of the detail read");
        assertEquals("ENDRPT-H" + stamp + "-B", first.path("accessionNo").asText(),
                "the 检查号 rides the row");
        assertEquals("ENDRPT", first.path("patId").asText(),
                "the 影像号 rides the order snapshot for the compare card");
        assertEquals("李历史甲", first.path("signedByName").asText(),
                "the 报告医生 resolves through the system user directory");
        assertEquals(doctorUid, first.path("signedBy").asInt(-1),
                "the signed-by uid round-trips");
        assertFalse(first.path("signedAt").isNull() || first.path("signedAt").isMissingNode(),
                "the 诊断时刻 rides the row");
        assertEquals("ENDRPT患者H" + stamp, first.path("patientName").asText(),
                "the patient identity comes from the ORDER's exam-time snapshot (no "
                        + "redundant copy)");
        assertEquals("ENDRPT项目B", first.path("examItemName").asText(),
                "the 检查项目 rides the order's exam_items name snapshot");
        assertEquals(patUid, first.path("patUid").asInt(-1),
                "the patUid round-trips");
    }

    @Test
    void historyCoversEveryModalityOrderThePatientOwns() throws Exception {
        // "any modality order the patient owns" - the list carries NO modality filter:
        // a DR-token order's COMPLETED report returns beside the ENDO ones
        long stamp = stamp();
        int patUid = STUB_UID_BASE + 7101;
        int doctorUid = (int) (runUserId() + 5000);
        stubUserName(doctorUid, "李历史乙");

        seedHistoryOrder(patUid, "ENDRPT患者H" + stamp, 2, "28岁",
                "ENDRPT-H" + stamp + "-D", "ENDO",
                "COMPLETED", doctorUid, "2026-11-02 09:30:00");
        seedHistoryOrder(patUid, "ENDRPT患者H" + stamp, 2, "28岁",
                "ENDRPT-H" + stamp + "-E", "DR",
                "COMPLETED", doctorUid, "2026-11-03 09:30:00");

        JsonNode response = parse(exchangeJson(HttpMethod.GET,
                HISTORY_URL + "?patUid=" + patUid, null, historyToken()));
        assertEquals("200", response.path("code").asText(), "the read succeeds: " + response);
        assertEquals(2, response.path("data").size(),
                "the patient's COMPLETED reports return regardless of the order's item "
                        + "modality token");
    }

    // --------------------------------- 4.3 the same-name OTHER patients' reports

    @Test
    void sameNameQueryReturnsOtherPatientsSharingTheNameExcludingSelf() throws Exception {
        long stamp = stamp();
        int selfUid = STUB_UID_BASE + 7200;
        int otherUid = STUB_UID_BASE + 7201;
        int thirdUid = STUB_UID_BASE + 7202;
        int doctorUid = (int) (runUserId() + 5000);
        stubUserName(doctorUid, "李历史丙");

        // the SELF patient: same name, one COMPLETED report - must be EXCLUDED
        seedHistoryOrder(selfUid, "ENDRPT患者H" + stamp, 1, "40岁",
                "ENDRPT-H" + stamp + "-S", "ENDO",
                "COMPLETED", doctorUid, "2026-11-05 09:30:00");
        // the OTHER patient: same name - must return
        int otherOrderId = seedHistoryOrder(otherUid, "ENDRPT患者H" + stamp, 2, "31岁",
                "ENDRPT-H" + stamp + "-O", "ENDO",
                "COMPLETED", doctorUid, "2026-11-06 09:30:00");
        // the THIRD patient: different name - must be absent
        seedHistoryOrder(thirdUid, "ENDRPT患者H他名" + stamp, 1, "55岁",
                "ENDRPT-H" + stamp + "-T", "ENDO",
                "COMPLETED", doctorUid, "2026-11-07 09:30:00");

        JsonNode response = parse(exchangeJson(HttpMethod.GET,
                HISTORY_URL + "?name=ENDRPT患者H" + stamp + "&patUid=" + selfUid, null,
                historyToken()));
        assertEquals("200", response.path("code").asText(),
                "the same-name read must succeed: " + response);
        JsonNode rows = response.path("data");
        assertEquals(1, rows.size(),
                "exactly the OTHER same-name patient's COMPLETED reports return");
        assertEquals(otherOrderId, rows.get(0).path("orderId").asInt(-1),
                "the current patient's own reports are excluded");
        assertEquals(otherUid, rows.get(0).path("patUid").asInt(-1),
                "the row carries the OTHER patient's identity");
        assertEquals(2, rows.get(0).path("gender").asInt(-1),
                "the exam-time gender rides the order snapshot (the drawer's identity "
                        + "column)");
        assertEquals("ENDRPT", rows.get(0).path("patId").asText(),
                "the 影像号 rides the order snapshot for the compare card");
    }

    @Test
    void sameNameQueryOrdersNewestFirst() throws Exception {
        long stamp = stamp();
        int selfUid = STUB_UID_BASE + 7203;
        int otherUid = STUB_UID_BASE + 7204;
        int doctorUid = (int) (runUserId() + 5000);
        stubUserName(doctorUid, "李历史丁");

        seedHistoryOrder(selfUid, "ENDRPT患者H" + stamp, 1, "40岁",
                "ENDRPT-H" + stamp + "-S2", "ENDO",
                "COMPLETED", doctorUid, "2026-11-05 09:30:00");
        seedHistoryOrder(otherUid, "ENDRPT患者H" + stamp, 1, "44岁",
                "ENDRPT-H" + stamp + "-O1", "ENDO",
                "COMPLETED", doctorUid, "2026-11-01 09:30:00");
        seedHistoryOrder(otherUid, "ENDRPT患者H" + stamp, 1, "44岁",
                "ENDRPT-H" + stamp + "-O2", "ENDO",
                "COMPLETED", doctorUid, "2026-11-09 09:30:00");

        JsonNode response = parse(exchangeJson(HttpMethod.GET,
                HISTORY_URL + "?name=ENDRPT患者H" + stamp + "&patUid=" + selfUid, null,
                historyToken()));
        assertEquals(2, response.path("data").size(),
                "the other patient's two COMPLETED reports return");
        assertEquals("ENDRPT-H" + stamp + "-O2", response.path("data").get(0)
                        .path("accessionNo").asText(),
                "the NEWEST diagnosed same-name report answers first");
        assertEquals("ENDRPT-H" + stamp + "-O1", response.path("data").get(1)
                        .path("accessionNo").asText(),
                "the older one answers second");
    }

    @Test
    void historyRefusesAMissingQueryScope() throws Exception {
        // neither patUid nor name - the read has no scope and refuses
        JsonNode response = parse(exchangeJson(HttpMethod.GET,
                HISTORY_URL, null, historyToken()));
        assertEquals("A0400", response.path("code").asText(),
                "a scope-less history read refuses: " + response);
        assertTrue(response.path("data").isNull() || response.path("data").isMissingNode(),
                "the refusal carries no rows");
    }

    // -------------------------------- the booking-time window (1.1/1.2)

    @Test
    void sameNameWindowBoundsInclusively() throws Exception {
        long stamp = stamp();
        int selfUid = STUB_UID_BASE + 7400;
        int otherUid = STUB_UID_BASE + 7401;
        int doctorUid = (int) (runUserId() + 5000);
        stubUserName(doctorUid, "李历史己");

        // W1: the booking sits outside the window while the SIGN moment sits inside -
        // its absence pins the filter anchor to booking_time, never signed_at
        seedHistoryOrder(otherUid, "ENDRPT患者H" + stamp, 1, "40岁",
                "ENDRPT-H" + stamp + "-W1", "ENDO", "COMPLETED", doctorUid,
                "2026-12-03 10:00:00", "2026-11-30 23:00:00");
        int firstDayOrderId = seedHistoryOrder(otherUid, "ENDRPT患者H" + stamp, 1, "40岁",
                "ENDRPT-H" + stamp + "-W2", "ENDO", "COMPLETED", doctorUid,
                "2026-12-07 10:00:00", "2026-12-01 08:00:00");
        int lastDayOrderId = seedHistoryOrder(otherUid, "ENDRPT患者H" + stamp, 1, "40岁",
                "ENDRPT-H" + stamp + "-W3", "ENDO", "COMPLETED", doctorUid,
                "2026-12-01 09:00:00", "2026-12-07 23:59:59");
        seedHistoryOrder(otherUid, "ENDRPT患者H" + stamp, 1, "40岁",
                "ENDRPT-H" + stamp + "-W4", "ENDO", "COMPLETED", doctorUid,
                "2026-12-08 08:00:00", "2026-12-08 00:00:01");
        // the SELF patient booked inside the window: the window never widens the
        // mode's scope (the self exclusion rides with the filter)
        seedHistoryOrder(selfUid, "ENDRPT患者H" + stamp, 1, "40岁",
                "ENDRPT-H" + stamp + "-W5", "ENDO", "COMPLETED", doctorUid,
                "2026-12-02 09:00:00", "2026-12-02 09:00:00");

        JsonNode response = parse(exchangeJson(HttpMethod.GET,
                HISTORY_URL + "?name=ENDRPT患者H" + stamp + "&patUid=" + selfUid
                        + "&bookingStart=2026-12-01&bookingEnd=2026-12-07", null,
                historyToken()));
        assertEquals("200", response.path("code").asText(),
                "the windowed same-name read must succeed: " + response);
        JsonNode rows = response.path("data");
        assertEquals(2, rows.size(),
                "exactly the in-window bookings return - W1 signed INSIDE the window "
                        + "stays out (the window anchors booking_time, never signed_at), "
                        + "as do the day-after booking and the self patient");
        assertEquals(firstDayOrderId, rows.get(0).path("orderId").asInt(-1),
                "the first-day booking returns (inclusive lower bound)");
        assertEquals(lastDayOrderId, rows.get(1).path("orderId").asInt(-1),
                "the booking AT 23:59:59 on the last day returns (inclusive upper "
                        + "bound)");
        assertEquals("2026-12-01 08:00:00", rows.get(0).path("bookingTime").asText(),
                "the same-name row carries the order's 检查时间 (the window's anchor)");
        assertEquals("2026-12-07 23:59:59", rows.get(1).path("bookingTime").asText(),
                "the row's 检查时间 round-trips in house datetime shape");
    }

    @Test
    void ownModeWindowAppliesModeAgnostically() throws Exception {
        long stamp = stamp();
        int patUid = STUB_UID_BASE + 7402;
        int doctorUid = (int) (runUserId() + 5000);
        stubUserName(doctorUid, "李历史庚");

        int inWindowOrderId = seedHistoryOrder(patUid, "ENDRPT患者H" + stamp, 1, "50岁",
                "ENDRPT-H" + stamp + "-WO1", "ENDO", "COMPLETED", doctorUid,
                "2026-11-06 10:00:00", "2026-11-06 09:30:00");
        seedHistoryOrder(patUid, "ENDRPT患者H" + stamp, 1, "50岁",
                "ENDRPT-H" + stamp + "-WO2", "ENDO", "COMPLETED", doctorUid,
                "2026-09-01 10:00:00", "2026-09-01 09:30:00");

        JsonNode response = parse(exchangeJson(HttpMethod.GET,
                HISTORY_URL + "?patUid=" + patUid
                        + "&bookingStart=2026-11-01&bookingEnd=2026-11-30", null,
                historyToken()));
        assertEquals("200", response.path("code").asText(),
                "the windowed own read must succeed: " + response);
        JsonNode rows = response.path("data");
        assertEquals(1, rows.size(),
                "the window binds the OWN mode too (mode-agnostic predicate)");
        assertEquals(inWindowOrderId, rows.get(0).path("orderId").asInt(-1),
                "only the in-window report returns");
        assertEquals("2026-11-06 09:30:00", rows.get(0).path("bookingTime").asText(),
                "the history row carries the order's 检查时间 as well");
    }

    @Test
    void absentOrLoneBookingParamsKeepTheResultUnbounded() throws Exception {
        long stamp = stamp();
        int patUid = STUB_UID_BASE + 7403;
        int doctorUid = (int) (runUserId() + 5000);
        stubUserName(doctorUid, "李历史辛");

        int novemberOrderId = seedHistoryOrder(patUid, "ENDRPT患者H" + stamp, 1, "36岁",
                "ENDRPT-H" + stamp + "-WN1", "ENDO", "COMPLETED", doctorUid,
                "2026-11-06 10:00:00", "2026-11-06 09:30:00");
        int decemberOrderId = seedHistoryOrder(patUid, "ENDRPT患者H" + stamp, 1, "36岁",
                "ENDRPT-H" + stamp + "-WN2", "ENDO", "COMPLETED", doctorUid,
                "2026-12-06 10:00:00", "2026-12-06 09:30:00");

        JsonNode unbounded = parse(exchangeJson(HttpMethod.GET,
                HISTORY_URL + "?patUid=" + patUid, null, historyToken()));
        assertEquals("200", unbounded.path("code").asText(),
                "the plain read succeeds: " + unbounded);
        assertEquals(2, unbounded.path("data").size(),
                "absent booking params leave the result unbounded (regression)");
        assertEquals(decemberOrderId, unbounded.path("data").get(0)
                .path("orderId").asInt(-1), "newest first holds (unchanged)");
        assertEquals(novemberOrderId, unbounded.path("data").get(1)
                .path("orderId").asInt(-1), "the older report answers second");

        JsonNode loneStart = parse(exchangeJson(HttpMethod.GET,
                HISTORY_URL + "?patUid=" + patUid + "&bookingStart=2026-12-01", null,
                historyToken()));
        assertEquals(2, loneStart.path("data").size(),
                "a lone one-sided bookingStart never filters");
    }

    @Test
    void aMalformedBookingDateRefusesTheFrameworkBindingShape() throws Exception {
        // bookingStart=not-a-date fails LocalDate binding BEFORE the controller body
        // (the scope params never participate) - the framework's standard A0421
        // type-mismatch envelope, no dedicated code (D2)
        JsonNode response = parse(exchangeJson(HttpMethod.GET,
                HISTORY_URL + "?bookingStart=not-a-date", null, historyToken()));
        assertEquals("A0421", response.path("code").asText(),
                "a malformed booking date answers the framework binding shape: "
                        + response);
        assertEquals("参数格式不匹配", response.path("msg").asText(),
                "the refusal carries the standard type-mismatch message");
    }

    // ----------------------------------------------- 4.4 the history detail read

    @Test
    void historyDetailCarriesContentAndImagesWithoutSideEffects() throws Exception {
        long stamp = stamp();
        int patUid = STUB_UID_BASE + 7300;
        int doctorUid = (int) (runUserId() + 5000);
        stubUserName(doctorUid, "李历史戊");

        int orderId = seedHistoryOrder(patUid, "ENDRPT患者H" + stamp, 1, "60岁",
                "ENDRPT-H" + stamp + "-DT", "ENDO",
                "COMPLETED", doctorUid, "2026-11-10 09:30:00");
        int reportId = EndoReportFixtures.reportIdOf(jdbcTemplate, orderId);
        // an inert lock pair on the COMPLETED row (submit keeps the pair - batch-2 (e)):
        // the detail must read through it and touch NOTHING
        jdbcTemplate.update("UPDATE exam_report_document SET lock_owner_uid = ?, lock_at = NOW()"
                + " WHERE id = ?", doctorUid, reportId);
        int secondCapture = seedCaptureFor(orderId, stamp + 1);
        seedImage(reportId, secondCapture, 2, "ENDRPT-H" + stamp + "-DT-2.png");
        int firstCapture = seedCaptureFor(orderId, stamp);
        seedImage(reportId, firstCapture, 1, "ENDRPT-H" + stamp + "-DT-1.png");

        Map<String, Object> before = jdbcTemplate.queryForMap(
                "SELECT status, lock_owner_uid, lock_at, signed_by, signed_at"
                        + " FROM exam_report_document WHERE id = ?", reportId);

        JsonNode response = parse(exchangeJson(HttpMethod.GET,
                HISTORY_URL + "/" + reportId, null, historyToken()));
        assertEquals("200", response.path("code").asText(),
                "the detail read must succeed: " + response);
        JsonNode detail = response.path("data");
        assertEquals(reportId, detail.path("reportId").asInt(-1),
                "the detail carries the report id");
        assertEquals(orderId, detail.path("orderId").asInt(-1),
                "the detail carries the owning order id");
        assertEquals(1, detail.path("content").path("version").asInt(-1),
                "the content document round-trips");
        assertEquals("ENDRPT 历史所见文本", detail.path("content").path("findingsText").asText(),
                "the findingsText prose round-trips");
        assertEquals("ENDRPT 历史意见", detail.path("content").path("impression").asText(),
                "the impression prose round-trips");
        assertEquals("34.5", detail.path("content").path("sections").get(0)
                        .path("measures").get(0).path("value").asText(),
                "the measure value round-trips");
        assertEquals(2, detail.path("images").size(), "the paste list rides the detail");
        assertEquals(1, detail.path("images").get(0).path("numberNo").asInt(-1),
                "the paste list is numberNo ASCENDING (seeded 2,1 - the stored order)");
        assertEquals(2, detail.path("images").get(1).path("numberNo").asInt(-1),
                "the second image follows");

        // NO lock, NO status side effects: the row byte-unchanged after the read
        Map<String, Object> after = jdbcTemplate.queryForMap(
                "SELECT status, lock_owner_uid, lock_at, signed_by, signed_at"
                        + " FROM exam_report_document WHERE id = ?", reportId);
        assertEquals(before.get("status"), after.get("status"),
                "the status token is untouched by the detail read");
        assertEquals(before.get("lock_owner_uid"), after.get("lock_owner_uid"),
                "the lock pair is untouched (inert stamps stay)");
        assertEquals(before.get("lock_at"), after.get("lock_at"),
                "the lock moment is untouched");
        assertEquals(before.get("signed_by"), after.get("signed_by"),
                "the sign stamps are untouched");
        assertEquals(before.get("signed_at"), after.get("signed_at"),
                "the diagnose moment is untouched");
    }

    @Test
    void historyDetailRefusesANonCompletedReport() throws Exception {
        long stamp = stamp();
        int patUid = STUB_UID_BASE + 7301;
        int orderId = seedHistoryOrder(patUid, "ENDRPT患者H" + stamp, 1, "33岁",
                "ENDRPT-H" + stamp + "-ND", "ENDO",
                "IN_DIAGNOSIS", null, null);
        int reportId = EndoReportFixtures.reportIdOf(jdbcTemplate, orderId);

        JsonNode response = parse(exchangeJson(HttpMethod.GET,
                HISTORY_URL + "/" + reportId, null, historyToken()));
        assertEquals("A0400", response.path("code").asText(),
                "a non-COMPLETED report refuses the not-found shape: " + response);
        assertTrue(response.path("msg").asText().contains("已诊断"),
                "the refusal names the COMPLETED-only rule: " + response);
    }

    @Test
    void historyDetailRefusesAMissingReport() throws Exception {
        JsonNode response = parse(exchangeJson(HttpMethod.GET,
                HISTORY_URL + "/999999999", null, historyToken()));
        assertEquals("A0400", response.path("code").asText(),
                "a missing report refuses the not-found shape: " + response);
        assertTrue(response.path("msg").asText().contains("不存在"),
                "the refusal names the missing report: " + response);
    }

    // ---------------------------------------------------------------- perm gates

    @Test
    void historyReadsRideTheEndoReportHistoryPermNode() throws Exception {
        JsonNode tokenless = parse(exchangeJson(HttpMethod.GET,
                HISTORY_URL + "?patUid=" + (STUB_UID_BASE + 7399), null, null));
        assertEquals("203", tokenless.path("code").asText(),
                "a tokenless history read answers the entry point's 203: " + tokenless);
        JsonNode denied = parse(exchangeJson(HttpMethod.GET,
                HISTORY_URL + "?patUid=" + (STUB_UID_BASE + 7399), null, noPermToken()));
        assertEquals("A0301", denied.path("code").asText(),
                "an authenticated perm-less history read is denied A0301: " + denied);
        JsonNode deniedDetail = parse(exchangeJson(HttpMethod.GET,
                HISTORY_URL + "/999999999", null, noPermToken()));
        assertEquals("A0301", deniedDetail.path("code").asText(),
                "the detail read is gated endo:report:history too: " + deniedDetail);
    }

    // ------------------------------------------------------------------ fixtures

    /**
     * Seeds one live order + its exam_report_document row in the given report state (the history
     * fixtures ride DIRECT row inserts - the sweep family keeps them hard-deleted).
     * The order snapshot carries the exam-time identity (the name/gender/age the list
     * reads); the exam_items carry the item-name snapshot with the modality token. The
     * sign pair rides as real parameters (NULL when absent - never string-spliced SQL).
     *
     * @return the persisted order id
     */
    private int seedHistoryOrder(int patUid, String name, int gender, String age,
            String accession, String modalityToken, String reportStatus, Integer signedBy,
            String signedAt) {
        return seedHistoryOrder(patUid, name, gender, age, accession, modalityToken,
                reportStatus, signedBy, signedAt, null);
    }

    /** The overload carrying the order's booking_time (the window-query fixtures). */
    private int seedHistoryOrder(int patUid, String name, int gender, String age,
            String accession, String modalityToken, String reportStatus, Integer signedBy,
            String signedAt, String bookingTime) {
        jdbcTemplate.update(
                "INSERT INTO exam_order (accession_no, status, patient_uid, patient_snapshot,"
                        + " exam_items, registration_type, booking_time)"
                        + " VALUES (?, ?, ?, ?::jsonb, ?::jsonb, 'WALK_IN', ?)",
                accession, "COMPLETED", patUid,
                "{\"patId\":\"ENDRPT\",\"name\":\"" + name + "\",\"gender\":" + gender
                        + ",\"age\":\"" + age + "\"}",
                "[{\"itemId\":1024,\"itemName\":\"" + itemLabel(accession, modalityToken)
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

    /** The item-name snapshot per seeded order (distinct per accession, visible). */
    private String itemLabel(String accession, String modalityToken) {
        return modalityToken.equals("ENDO") ? "ENDRPT项目" + accession.substring(accession
                .length() - 1) : "ENDRPT项目X";
    }

    /** Seeds one staging-pool row for the order (the detail's image fixture parent). */
    private int seedCaptureFor(int orderId, long marker) {
        Integer id = jdbcTemplate.queryForObject(
                "INSERT INTO exam_capture_file (order_id, url, mime, file_name)"
                        + " VALUES (?, ?, 'image/png', ?) RETURNING id",
                Integer.class, orderId,
                "http://integration/us/captures/usrpt-h-" + marker + ".png",
                "usrpt-h-" + marker + ".png");
        return id;
    }

    /** Seeds one pasted report image (numberNo explicit - the order pin seeds 2,1). */
    private void seedImage(int reportId, int captureFileId, int numberNo, String fileName) {
        jdbcTemplate.update(
                "INSERT INTO exam_report_image (report_id, capture_file_id, url, number_no)"
                        + " VALUES (?, ?, ?, ?)",
                reportId, captureFileId, "http://integration/us/captures/" + fileName,
                numberNo);
    }

    /** Overrides the user-directory seam for the seeded doctor uid. */
    private void stubUserName(int uid, String name) {
        Mockito.reset(systemUserApi);
        Mockito.when(systemUserApi.listInternalByIds(any()))
                .thenAnswer(inv -> R.ofSuccess(java.util.Collections.singletonList(
                        UserInternalSummary.builder().id(uid).name(name).build())));
    }

    /** Token carrying the history node (the V63 family's 历史对比 entry). */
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
        if (token != null) {
            headers.set("Authorization", "Bearer " + token);
        }
        return restTemplate.exchange(url, method, new HttpEntity<>(json, headers),
                String.class);
    }

    private JsonNode parse(ResponseEntity<String> response) throws Exception {
        return objectMapper.readTree(response.getBody());
    }
}
