package org.birdbro.lumen.endo.report;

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
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The critical-value free-text closed-loop proof (endo-report-critical-value-sev): the
 * doctor-entered description persists as REPORTED, a pending description can be replaced,
 * confirmation closes it, and both REPORTED and CONFIRMED events can be explicitly revoked.
 *
 * @author birdbro
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class EndoReportCriticalValueApiTests extends EndoApiTestBase {

    private static final String REPORTS_URL = "/api/v1/endo/reports";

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
    void reportCreatesFreeTextEventAndPendingDescriptionCanBeReplaced() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        enter(orderId);
        Map<String, Object> first = report(orderId, "门静脉主干内径 16mm，提示危急值");
        assertEquals("REPORTED", first.get("status"));
        assertEquals("门静脉主干内径 16mm，提示危急值", first.get("critical_text"));
        assertEquals("REPORTED", jdbcTemplate.queryForObject(
                "SELECT status FROM exam_report_critical_value WHERE order_id = ?",
                String.class, orderId));

        report(orderId, "大量腹腔积液，疑活动性出血");
        Integer liveRows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_report_critical_value WHERE order_id = ? AND deleted = 0",
                Integer.class, orderId);
        assertEquals(Integer.valueOf(1), liveRows, "only the replacement stays live");
        String text = jdbcTemplate.queryForObject(
                "SELECT critical_text FROM exam_report_critical_value WHERE order_id = ? AND deleted = 0",
                String.class, orderId);
        assertEquals("大量腹腔积液，疑活动性出血", text);
        Integer rows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_order_operation_log WHERE order_id = ?"
                        + " AND action IN ('CRITICAL_REPORT', 'CRITICAL_REPLACE', 'CRITICAL_CONFIRM')",
                Integer.class, orderId);
        assertEquals(Integer.valueOf(3), rows, "report, supersede, replacement report");
    }

    @Test
    void confirmationClosesTheEventAndConfirmedIsImmutable() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        enter(orderId);
        report(orderId, "可疑睾丸扭转");

        JsonNode confirmed = parse(exchangeJson(HttpMethod.POST,
                REPORTS_URL + "/" + orderId + "/critical-value/confirm", null,
                operatorToken()));
        assertEquals("200", confirmed.path("code").asText(), "confirm must succeed: " + confirmed);
        assertEquals("CONFIRMED", confirmed.path("data").path("criticalValue")
                .path("status").asText());
        assertNotNull(confirmed.path("data").path("criticalValue").path("confirmedAt")
                .asText(null), "confirmation rides its moment");
        assertEquals("CONFIRMED", jdbcTemplate.queryForObject(
                "SELECT status FROM exam_report_critical_value WHERE order_id = ? AND deleted = 0",
                String.class, orderId));

        JsonNode refused = parse(exchangeJson(HttpMethod.POST,
                REPORTS_URL + "/" + orderId + "/critical-value",
                json(Map.of("criticalText", "重复上报")), operatorToken()));
        assertEquals("A0400", refused.path("code").asText(),
                "a confirmed event cannot be replaced without explicit revocation: " + refused);

        JsonNode cancelled = parse(exchangeJson(HttpMethod.POST,
                REPORTS_URL + "/" + orderId + "/critical-value/cancel", null,
                operatorToken()));
        assertEquals("200", cancelled.path("code").asText(),
                "a confirmed event must be revocable: " + cancelled);
        assertEquals("CANCELLED", cancelled.path("data").path("criticalValue")
                .path("status").asText());
        assertNotNull(cancelled.path("data").path("criticalValue").path("cancelledAt")
                .asText(null), "revocation rides its moment");
        assertEquals("CANCELLED", jdbcTemplate.queryForObject(
                "SELECT status FROM exam_report_critical_value WHERE order_id = ? AND deleted = 0",
                String.class, orderId));

        Map<String, Object> reReported = report(orderId, "重复上报");
        assertEquals("REPORTED", reReported.get("status"),
                "a cancelled event allows a new live report");
        Integer rows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_order_operation_log WHERE order_id = ?"
                        + " AND action IN ('CRITICAL_REPORT', 'CRITICAL_CONFIRM', 'CRITICAL_CANCEL')",
                Integer.class, orderId);
        assertEquals(Integer.valueOf(4), rows, "report, confirm, cancel, new report");
    }

    @Test
    void reportedEventCanBeCancelled() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        enter(orderId);
        report(orderId, "大量腹腔积液，疑活动性出血");

        JsonNode cancelled = parse(exchangeJson(HttpMethod.POST,
                REPORTS_URL + "/" + orderId + "/critical-value/cancel", null,
                operatorToken()));
        assertEquals("200", cancelled.path("code").asText(),
                "the reported event must be revocable: " + cancelled);
        assertEquals("CANCELLED", cancelled.path("data").path("criticalValue")
                .path("status").asText());
        Integer rows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_order_operation_log WHERE order_id = ?"
                        + " AND action = 'CRITICAL_CANCEL'",
                Integer.class, orderId);
        assertEquals(Integer.valueOf(1), rows, "cancellation leaves its audit row");
    }

    @Test
    void cancellingWithoutLiveEventRefuses() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        enter(orderId);
        JsonNode refused = parse(exchangeJson(HttpMethod.POST,
                REPORTS_URL + "/" + orderId + "/critical-value/cancel", null,
                operatorToken()));
        assertEquals("A0400", refused.path("code").asText(),
                "a report without a live event cannot be cancelled: " + refused);
    }

    @Test
    void blankDescriptionRefuses() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        enter(orderId);
        JsonNode refused = parse(exchangeJson(HttpMethod.POST,
                REPORTS_URL + "/" + orderId + "/critical-value",
                json(Map.of("criticalText", "   ")), operatorToken()));
        assertEquals("A0400", refused.path("code").asText(),
                "blank free text must refuse: " + refused);
        Integer rows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_report_critical_value WHERE order_id = ?",
                Integer.class, orderId);
        assertEquals(Integer.valueOf(0), rows, "the refusal persists no event");
    }

    @Test
    void ordinaryReadAndReEnterProjectTheLiveEvent() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        enter(orderId);
        report(orderId, "门静脉主干内径 16mm，提示危急值");

        JsonNode read = parse(exchangeJson(HttpMethod.GET,
                REPORTS_URL + "/" + orderId, null, operatorToken()));
        assertEquals("200", read.path("code").asText(), "the read must succeed: " + read);
        assertEquals("REPORTED", read.path("data").path("criticalValue")
                .path("status").asText(), "the ordinary read projects the live event");
        assertEquals("门静脉主干内径 16mm，提示危急值", read.path("data")
                .path("criticalValue").path("criticalText").asText());

        JsonNode reEntered = parse(exchangeJson(HttpMethod.POST,
                REPORTS_URL + "/" + orderId + "/enter", null, operatorToken()));
        assertEquals("200", reEntered.path("code").asText(), "re-enter must succeed: " + reEntered);
        JsonNode reEnteredInstance = reEntered.path("data").path("instances").path(0);
        assertEquals("REPORTED", reEnteredInstance.path("criticalValue")
                .path("status").asText(), "refresh/order-switch keeps the persisted event");
        assertEquals("门静脉主干内径 16mm，提示危急值", reEnteredInstance
                .path("criticalValue").path("criticalText").asText());
    }

    // ---------------------------------------------------------------- helpers

    private void enter(int orderId) throws Exception {
        JsonNode entered = parse(exchangeJson(HttpMethod.POST,
                REPORTS_URL + "/" + orderId + "/enter", null, operatorToken()));
        assertEquals("200", entered.path("code").asText(), "enter must succeed: " + entered);
    }

    /** Submits free text and returns the live event row mapped from the database. */
    private Map<String, Object> report(int orderId, String text) throws Exception {
        JsonNode response = parse(exchangeJson(HttpMethod.POST,
                REPORTS_URL + "/" + orderId + "/critical-value",
                json(Map.of("criticalText", text)), operatorToken()));
        assertEquals("200", response.path("code").asText(), "report must succeed: " + response);
        assertNotNull(response.path("data").path("criticalValue").path("id").asInt(-1),
                "the returned instance carries the live event");
        return jdbcTemplate.queryForMap(
                "SELECT critical_text, status, reported_by FROM "
                        + "exam_report_critical_value WHERE order_id = ? AND deleted = 0",
                orderId);
    }

    private String operatorToken() {
        return mintToken("endo:report:enter", "endo:report:draft");
    }

    private String json(Map<String, Object> body) throws Exception {
        return objectMapper.writeValueAsString(body);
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
