package org.birdbro.lumen.us.report;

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

import org.birdbro.common.core.R;
import org.birdbro.lumen.feign.system.UserInternalSummary;
import org.birdbro.lumen.us.UsApiTestBase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The print-surface proof (report-print-template batch 3, tasks 3.2/3.3; specs/
 * exam-report "Report Print Action and Archive"), REAL HTTP through the test-server
 * bootstrap under the REAL security chain: the print VIEW reads the resolved
 * template config + the full report print data (patient strip, content with the
 * over-range verdicts, images in numberNo sequence, signing fields, repTempId) with
 * NO side effects; the print ACTION refuses an unsigned report with no log row,
 * flips the FIRST print COMPLETED → PRINTED (kernel machine) with its log row in one
 * transaction, appends a reprint's log row without touching the status, and records
 * the applied writing-template id on the draft save. The archive pipeline degrades
 * by default here (the sidecar seam answers NULL = unavailable - the degradation
 * suites own the full assertions).
 *
 * @author birdbro
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class UsReportPrintApiTests extends UsApiTestBase {

    private static final String REPORTS_URL = "/api/v1/us/reports";

    /** The seeded writing-template id the repTempId scenarios record. */
    private static final int APPLIED_TEMPLATE_ID = 505;

    /**
     * The drafted document: an in-range measure, a text normal, a single-sided range
     * EXCEEDED - the print-view verdicts assert BOTH the no-flag and the flag shapes.
     */
    private static final String DRAFT_JSON = "{"
            + "\"version\":1,"
            + "\"sections\":["
            + "{\"name\":\"心脏\",\"measures\":["
            + "{\"code\":\"AO\",\"label\":\"主动脉根部内径\",\"unit\":\"mm\","
            + "\"normal\":{\"kind\":\"range\",\"min\":19,\"max\":40},\"value\":\"34.5\"},"
            + "{\"label\":\"左房内径\",\"unit\":\"mm\","
            + "\"normal\":{\"kind\":\"text\",\"text\":\"阴性\"},\"value\":\"\"}"
            + "]},"
            + "{\"name\":\"肝脏\",\"measures\":["
            + "{\"label\":\"肝脏大小\",\"unit\":null,"
            + "\"normal\":{\"kind\":\"range\",\"min\":null,\"max\":5},\"value\":\"6\"}"
            + "]}"
            + "],"
            + "\"findingsText\":\"USRPT 打印所见文本\","
            + "\"impression\":\"USRPT 打印意见\"}";

    /** The same document carrying the APPLIED writing-template id (the record face). */
    private static final String DRAFT_JSON_REP = DRAFT_JSON.substring(0,
            DRAFT_JSON.length() - 1) + ",\"repTempId\":" + APPLIED_TEMPLATE_ID + "}";

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void sweepBeforeTest() {
        UsReportFixtures.sweep(jdbcTemplate);
    }

    @AfterAll
    void sweepAfterClass() {
        UsReportFixtures.sweep(jdbcTemplate);
    }

    // ----------------------------- 3.2 print view (no side effects)

    @Test
    void printViewServesResolvedConfigAndFullDataWithoutSideEffects() throws Exception {
        long marker = stamp();
        int orderId = seedSignedReport(marker, APPLIED_TEMPLATE_ID);
        int reportId = UsReportFixtures.reportIdOf(jdbcTemplate, orderId);
        // two pasted images seeded OUT of number order - the print sequence sorts
        UsReportFixtures.seedPastedImage(jdbcTemplate, reportId,
                UsReportFixtures.seedCaptureFile(jdbcTemplate, orderId, stamp()), 2, marker);
        UsReportFixtures.seedPastedImage(jdbcTemplate, reportId,
                UsReportFixtures.seedCaptureFile(jdbcTemplate, orderId, stamp()), 1, marker);
        // the 报告医师 name read answers the directory (the degraded default answers
        // null - this scenario pins the resolved face)
        org.mockito.Mockito.when(systemUserApi.listInternalByIds(
                        org.mockito.ArgumentMatchers.any()))
                .thenAnswer(inv -> R.ofSuccess(List.of(
                        UserInternalSummary.builder()
                                .id(((List<?>) inv.getArgument(0)).isEmpty() ? 0
                                        : (Integer) ((List<?>) inv.getArgument(0)).get(0))
                                .name("检查医生甲").build())));

        JsonNode view = parse(exchangeJson(HttpMethod.GET,
                REPORTS_URL + "/" + orderId + "/print-view", null, printToken()));
        assertEquals("200", view.path("code").asText(),
                "the print view must succeed on a signed report: " + view);
        JsonNode data = view.path("data");
        assertEquals("COMPLETED", data.path("status").asText(),
                "the print view never moves the status");
        assertEquals(1, data.path("template").path("id").asInt(-1),
                "the resolved template id rides (the seam's default resolution)");
        assertEquals(1, data.path("template").path("config").path("version").asInt(-1),
                "the FULL config rides (the renderer's knob object)");
        assertEquals(APPLIED_TEMPLATE_ID, data.path("repTempId").asInt(-1),
                "the recorded applied-template id rides the view");
        JsonNode strip = data.path("report").path("patientStrip");
        assertEquals("USRPT患者" + marker, strip.path("name").asText(),
                "the strip name rides the exam-time snapshot");
        assertEquals("男", strip.path("gender").asText(), "the gender dict renders 男/女");
        assertEquals("34岁", strip.path("age").asText(), "the strip age rides verbatim");
        assertEquals("USRPT-" + marker, strip.path("accno").asText(),
                "检查号 rides the order's accession");
        assertEquals("USRPT", strip.path("imgno").asText(),
                "影像号 rides the snapshot's patId");
        assertEquals("USRPT项目", strip.path("examitem").asText(),
                "检查项目 rides the item name snapshot");
        JsonNode sections = data.path("report").path("content").path("sections");
        assertEquals(2, sections.size(), "the sections ride document order");
        assertEquals("心脏", sections.get(0).path("name").asText());
        assertFalse(sections.get(0).path("measures").get(0).path("overRange").asBoolean(true),
                "the in-range measure never flags (34.5 within 19-40)");
        assertEquals("19-40", sections.get(0).path("measures").get(0).path("normal")
                        .asText(),
                "the range normal renders as the 参考范围 text");
        assertTrue(sections.get(1).path("measures").get(0).path("overRange").asBoolean(false),
                "the single-sided range exceeded flags (rule #10: print red)");
        assertEquals("USRPT 打印所见文本", data.path("report").path("content")
                        .path("findings").asText(),
                "findingsText rides under the renderer's findings key");
        JsonNode images = data.path("report").path("images");
        assertEquals(2, images.size(), "the paste list rides the print sequence");
        assertEquals(1, images.get(0).path("numberNo").asInt(-1),
                "images sort numberNo ASCENDING (ruling #5)");
        assertEquals(2, images.get(1).path("numberNo").asInt(-1));
        assertEquals("检查医生甲", data.path("report").path("signing")
                        .path("reportDoctor").asText(),
                "报告医师 resolves through the user directory");
        assertFalse(data.path("report").path("signing").path("reportTime").isNull(),
                "报告时间 rides the sign moment");

        // NO side effects: no log row, no status flip, no PRINT timeline row
        Integer logRows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM us_report_print_log WHERE report_id = ?",
                Integer.class, reportId);
        assertEquals(0, logRows.intValue(), "the print view creates NO log row");
        String orderStatus = jdbcTemplate.queryForObject(
                "SELECT status FROM exam_order WHERE id = ?", String.class, orderId);
        assertEquals("COMPLETED", orderStatus, "the print view leaves the order signed");
        Integer printOps = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM us_order_operation_log WHERE order_id = ? "
                + "AND action = 'PRINT'", Integer.class, orderId);
        assertEquals(0, printOps.intValue(), "the print view leaves NO PRINT timeline row");
    }

    @Test
    void printViewRefusesUnsignedAndMissingInstances() throws Exception {
        long marker = stamp();
        int orderId = UsReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, marker);
        JsonNode missing = parse(exchangeJson(HttpMethod.GET,
                REPORTS_URL + "/" + orderId + "/print-view", null, printToken()));
        assertEquals("A0440", missing.path("code").asText(),
                "a never-entered order refuses the missing-instance shape: " + missing);

        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/enter",
                null, printToken()));
        JsonNode unsigned = parse(exchangeJson(HttpMethod.GET,
                REPORTS_URL + "/" + orderId + "/print-view", null, printToken()));
        assertEquals("A0400", unsigned.path("code").asText(),
                "an unsigned (IN_DIAGNOSIS) report refuses the validation shape: "
                + unsigned);
        assertTrue(unsigned.path("msg").asText().contains("尚未签发"),
                "the refusal says the report is unsigned: " + unsigned);
        String status = jdbcTemplate.queryForObject(
                "SELECT status FROM exam_order WHERE id = ?", String.class, orderId);
        assertEquals("IN_DIAGNOSIS", status, "the refused view leaves the order alone");
    }

    // ----------------------------- 3.2 repTempId recording

    @Test
    void draftSaveRecordsTheAppliedTemplateIdAndOverwrites() throws Exception {
        int orderId = UsReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/enter",
                null, printToken()));
        parse(exchangeJson(HttpMethod.PUT, REPORTS_URL + "/" + orderId + "/draft",
                DRAFT_JSON_REP, printToken()));
        Integer recorded = jdbcTemplate.queryForObject(
                "SELECT rep_temp_id FROM us_report WHERE order_id = ?", Integer.class,
                orderId);
        assertEquals(APPLIED_TEMPLATE_ID, recorded.intValue(),
                "the draft save records the applied writing-template id");

        // re-applying a DIFFERENT template overwrites with the latest id
        String reApplied = "{\"version\":1,\"sections\":[],\"repTempId\":606}";
        parse(exchangeJson(HttpMethod.PUT, REPORTS_URL + "/" + orderId + "/draft",
                reApplied, printToken()));
        Integer overwritten = jdbcTemplate.queryForObject(
                "SELECT rep_temp_id FROM us_report WHERE order_id = ?", Integer.class,
                orderId);
        assertEquals(606, overwritten.intValue(), "the latest applied id overwrites");

        // a save without an applied template leaves the recorded id untouched (the
        // null-safe omission), and the content jsonb NEVER carries the anchor - the
        // column is its only store
        parse(exchangeJson(HttpMethod.PUT, REPORTS_URL + "/" + orderId + "/draft",
                DRAFT_JSON, printToken()));
        Integer untouched = jdbcTemplate.queryForObject(
                "SELECT rep_temp_id FROM us_report WHERE order_id = ?", Integer.class,
                orderId);
        assertEquals(606, untouched.intValue(), "the null-safe save never clears the id");
        String contentRaw = jdbcTemplate.queryForObject(
                "SELECT content::text FROM us_report WHERE order_id = ?", String.class,
                orderId);
        assertFalse(contentRaw.contains("repTempId"),
                "the content jsonb never persists the anchor field");
    }

    // ----------------------------- 3.3 print action

    @Test
    void firstPrintFlipsToPrintedAndLogsOneRowInOneTransaction() throws Exception {
        long marker = stamp();
        int orderId = seedSignedReport(marker, null);
        int reportId = UsReportFixtures.reportIdOf(jdbcTemplate, orderId);

        JsonNode printed = parse(exchangeJson(HttpMethod.POST,
                REPORTS_URL + "/" + orderId + "/print", null, printToken()));
        assertEquals("200", printed.path("code").asText(),
                "the first print must succeed: " + printed);
        assertEquals("PRINTED", printed.path("data").path("status").asText(),
                "the print response carries the post-action status");

        // the machine transition + the instance mirror + the log row landed together
        String orderStatus = jdbcTemplate.queryForObject(
                "SELECT status FROM exam_order WHERE id = ?", String.class, orderId);
        assertEquals("PRINTED", orderStatus,
                "the order token flips COMPLETED → PRINTED through the kernel machine");
        Map<String, Object> instance = jdbcTemplate.queryForMap(
                "SELECT status, lock_owner_uid FROM us_report WHERE order_id = ?", orderId);
        assertEquals("PRINTED", instance.get("status"),
                "the instance mirror follows the machine");
        assertNull(instance.get("lock_owner_uid"), "a signed report carries no enter lock");
        Map<String, Object> logRow = jdbcTemplate.queryForMap(
                "SELECT template_id, print_by, archive_status, pdf_url, print_time "
                + "FROM us_report_print_log WHERE report_id = ?", reportId);
        assertEquals(1, ((Number) logRow.get("template_id")).intValue(),
                "the log row records the resolved template id (the seam's default)");
        assertEquals(runUserIdA().intValue(),
                ((Number) logRow.get("print_by")).intValue(),
                "the log row records the printing operator");
        assertEquals("FAILED", logRow.get("archive_status"),
                "the default stubbed sidecar answers unavailable - the log row records "
                + "the honest failure state, the print never refused");
        assertNull(logRow.get("pdf_url"), "a failed archive carries no pdf url");
        assertNotNull(logRow.get("print_time"), "the log row records the print moment");
        // the print landed on the order timeline too (the full-lifecycle ruling)
        Integer printOps = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM us_order_operation_log WHERE order_id = ? "
                + "AND action = 'PRINT'", Integer.class, orderId);
        assertEquals(1, printOps.intValue(), "the print logs one PRINT timeline row");
    }

    @Test
    void printOnUnsignedReportIsRefusedWithNoLogRow() throws Exception {
        long marker = stamp();
        int orderId = UsReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, marker);
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/enter",
                null, printToken()));

        JsonNode refused = parse(exchangeJson(HttpMethod.POST,
                REPORTS_URL + "/" + orderId + "/print", null, printToken()));
        assertEquals("A0400", refused.path("code").asText(),
                "an unsigned report refuses the validation shape: " + refused);
        assertTrue(refused.path("msg").asText().contains("尚未签发"),
                "the refusal says the report is unsigned: " + refused);
        Integer logRows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM us_report_print_log WHERE report_id IN "
                + "(SELECT id FROM us_report WHERE order_id = ?)", Integer.class, orderId);
        assertEquals(0, logRows.intValue(), "no log row may ride a refused print");
        String status = jdbcTemplate.queryForObject(
                "SELECT status FROM exam_order WHERE id = ?", String.class, orderId);
        assertEquals("IN_DIAGNOSIS", status, "the refused print leaves the order alone");
    }

    @Test
    void reprintAppendsLogRowWithoutChangingStatus() throws Exception {
        long marker = stamp();
        int orderId = seedSignedReport(marker, null);
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/print",
                null, printToken()));
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/print",
                null, printToken()));

        String orderStatus = jdbcTemplate.queryForObject(
                "SELECT status FROM exam_order WHERE id = ?", String.class, orderId);
        assertEquals("PRINTED", orderStatus, "the reprint leaves the status PRINTED");
        Integer logRows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM us_report_print_log WHERE report_id = "
                + "(SELECT id FROM us_report WHERE order_id = ?)", Integer.class, orderId);
        assertEquals(2, logRows.intValue(),
                "each print appends its OWN log row (the reprint archive may regenerate)");
    }

    /**
     * The archive-URL read surface (report-print-template batch 6 task 6.1): the
     * newest log row answers with the log (pdf_url + archive_status + print_time);
     * an OLDER archived row never masks the newest one, and a report with no rows
     * (or no instance) answers the null carrier.
     */
    @Test
    void latestPrintLogReadsTheNewestRowAndAnswersNullWithoutRows() throws Exception {
        long marker = stamp();
        int orderId = seedSignedReport(marker, null);
        int reportId = UsReportFixtures.reportIdOf(jdbcTemplate, orderId);

        JsonNode noRows = parse(exchangeJson(HttpMethod.GET,
                REPORTS_URL + "/" + orderId + "/print-log/latest", null, printToken()));
        assertTrue(noRows.path("code").asText().equals("200") || noRows.path("code").asText().equals("204"),
                "the read never errors on an unprinted report: " + noRows);
        assertTrue(noRows.path("data").isMissingNode() || noRows.path("data").isNull(),
                "no log row answers the null carrier: " + noRows);

        JsonNode missing = parse(exchangeJson(HttpMethod.GET, REPORTS_URL + "/"
                + UsReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp())
                + "/print-log/latest", null, printToken()));
        assertTrue(missing.path("data").isMissingNode() || missing.path("data").isNull(),
                "a missing report instance answers the null carrier too: " + missing);
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/print",
                null, printToken()));
        // the FIRST row's archive lands (the pipeline's success face) - the stale
        // ARCHIVED row must never mask the newest one after a reprint
        jdbcTemplate.update("UPDATE us_report_print_log SET archive_status = 'ARCHIVED', "
                + "pdf_url = '/profile/print-pdf/usrpt-" + marker + ".pdf' WHERE report_id = ?",
                reportId);
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/print",
                null, printToken()));

        JsonNode latest = parse(exchangeJson(HttpMethod.GET,
                REPORTS_URL + "/" + orderId + "/print-log/latest", null, printToken()));
        assertEquals("200", latest.path("code").asText(), "the read succeeds: " + latest);
        assertEquals("FAILED", latest.path("data").path("archiveStatus").asText(),
                "the NEWEST row answers (the degraded stub sidecar) - the stale "
                + "ARCHIVED row never masks it");
        assertTrue(latest.path("data").path("pdfUrl").isNull(),
                "a FAILED archive carries no pdf url");
        assertNotNull(latest.path("data").path("printTime").asText(null),
                "the print moment rides the log row");
    }

    @Test
    void printEndpointsGateOnPerms() throws Exception {
        long marker = stamp();
        int orderId = seedSignedReport(marker, null);
        JsonNode tokenless = parse(exchangeJson(HttpMethod.POST,
                REPORTS_URL + "/" + orderId + "/print", null, null));
        assertEquals("203", tokenless.path("code").asText(),
                "a tokenless print answers the entry point's 203: " + tokenless);
        JsonNode deniedPrint = parse(exchangeJson(HttpMethod.POST,
                REPORTS_URL + "/" + orderId + "/print", null, noPermToken()));
        assertEquals("A0301", deniedPrint.path("code").asText(),
                "an authenticated perm-less print is denied A0301: " + deniedPrint);
        JsonNode deniedView = parse(exchangeJson(HttpMethod.GET,
                REPORTS_URL + "/" + orderId + "/print-view", null, noPermToken()));
        assertEquals("A0301", deniedView.path("code").asText(),
                "the print view gates the same family (the report page's own surface): "
                + deniedView);
        Integer logRows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM us_report_print_log WHERE report_id IN "
                + "(SELECT id FROM us_report WHERE order_id = ?)", Integer.class, orderId);
        assertEquals(0, logRows.intValue(), "the denied calls wrote nothing");
    }

    // ------------------------------------------------------------------ fixtures

    /**
     * Seeds one order driven to the signed landing: REGISTERED → enter → draft (the
     * applied-template id when given) → submit. The signed order stays signed for the
     * print scenarios.
     */
    private int seedSignedReport(long marker, Integer repTempId) throws Exception {
        int orderId = UsReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, marker);
        String token = printToken();
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/enter",
                null, token));
        parse(exchangeJson(HttpMethod.PUT, REPORTS_URL + "/" + orderId + "/draft",
                repTempId == null ? DRAFT_JSON : DRAFT_JSON_REP, token));
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/submit",
                null, token));
        return orderId;
    }

    /** Token carrying the report-page family (the print endpoints + the setup flow). */
    private String printToken() {
        return mintToken("us:report:enter", "us:report:draft", "us:report:submit");
    }

    /** Operator A's uid (the base run identity - the seeded print_by assertion). */
    private static Long runUserIdA() {
        return runUserId();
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
