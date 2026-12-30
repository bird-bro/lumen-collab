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

import org.birdbro.common.core.R;
import org.birdbro.lumen.feign.system.UserInternalSummary;
import org.birdbro.lumen.endo.EndoApiTestBase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The print-surface proof (report-print-template batch 3, tasks 3.2/3.3;
 * report-pdf-at-complete re-homes the archive; specs/exam-report "Report Print
 * Action and Archive"), REAL HTTP through the test-server bootstrap under the REAL
 * security chain: the print VIEW reads the resolved template config + the full
 * report print data (patient strip, content with the over-range verdicts, images in
 * numberNo sequence, signing fields, repTempId) with NO side effects; the print
 * ACTION refuses an un-entered report with no log row, flips the FIRST print
 * COMPLETED → PRINTED (kernel machine) with its log row in one transaction, appends
 * a reprint's log row without touching the status, and records the applied
 * writing-template id on the draft save. The print log's archive columns are
 * DORMANT (report-pdf-at-complete design D4): new rows carry null archive fields -
 * the archive face lives on the PDF-version chain (the degradation suites own the
 * full assertions). The archive pipeline degrades by default here (the sidecar seam
 * answers NULL = unavailable).
 *
 * @author birdbro
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class EndoReportPrintApiTests extends EndoApiTestBase {

    private static final String REPORTS_URL = "/api/v1/endo/reports";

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
            + "\"findingsText\":\"ENDRPT 打印所见文本\","
            + "\"impression\":\"ENDRPT 打印意见\"}";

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
        EndoReportFixtures.sweep(jdbcTemplate);
    }

    @AfterAll
    void sweepAfterClass() {
        EndoReportFixtures.sweep(jdbcTemplate);
    }

    // ----------------------------- 3.2 print view (no side effects)

    @Test
    void printViewServesResolvedConfigAndFullDataWithoutSideEffects() throws Exception {
        long marker = stamp();
        int orderId = seedSignedReport(marker, APPLIED_TEMPLATE_ID);
        int reportId = EndoReportFixtures.reportIdOf(jdbcTemplate, orderId);
        // two pasted images seeded OUT of number order - the print sequence sorts
        EndoReportFixtures.seedPastedImage(jdbcTemplate, reportId,
                EndoReportFixtures.seedCaptureFile(jdbcTemplate, orderId, stamp()), 2, marker);
        EndoReportFixtures.seedPastedImage(jdbcTemplate, reportId,
                EndoReportFixtures.seedCaptureFile(jdbcTemplate, orderId, stamp()), 1, marker);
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
        assertEquals("ENDRPT患者" + marker, strip.path("name").asText(),
                "the strip name rides the exam-time snapshot");
        assertEquals("男", strip.path("gender").asText(), "the gender dict renders 男/女");
        assertEquals("34岁", strip.path("age").asText(), "the strip age rides verbatim");
        assertEquals(EndoReportFixtures.accessionOf(jdbcTemplate, orderId),
                strip.path("accno").asText(),
                "检查号 rides the order's accession");
        assertEquals("ENDRPT", strip.path("imgno").asText(),
                "影像号 rides the snapshot's patId");
        assertEquals("ENDRPT项目", strip.path("examitem").asText(),
                "检查项目 rides the item name snapshot");
        JsonNode sections = data.path("report").path("content").path("sections");
        assertEquals(2, sections.size(), "the sections ride document order");
        assertEquals("心脏", sections.get(0).path("name").asText());
        assertFalse(sections.get(0).path("measures").get(0).path("overRange").asBoolean(true),
                "the in-range measure never flags (34.5 within 19-40)");
        assertTrue(sections.get(0).path("measures").get(0).path("direction").asText("").isEmpty(),
                "the in-range measure carries no arrow direction");
        assertEquals("19-40", sections.get(0).path("measures").get(0).path("normal")
                        .asText(),
                "the range normal renders as the 参考范围 text");
        assertTrue(sections.get(1).path("measures").get(0).path("overRange").asBoolean(false),
                "the single-sided range exceeded flags (rule #10: print red)");
        assertEquals("high", sections.get(1).path("measures").get(0).path("direction").asText(),
                "the over-max value rides the high direction (the print arrow)");
        assertEquals("ENDRPT 打印所见文本", data.path("report").path("content")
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
                "SELECT COUNT(*) FROM exam_report_print_log WHERE report_id = ?",
                Integer.class, reportId);
        assertEquals(0, logRows.intValue(), "the print view creates NO log row");
        String orderStatus = jdbcTemplate.queryForObject(
                "SELECT status FROM exam_order WHERE id = ?", String.class, orderId);
        assertEquals("COMPLETED", orderStatus, "the print view leaves the order signed");
        Integer printOps = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_order_operation_log WHERE order_id = ? "
                + "AND action = 'PRINT'", Integer.class, orderId);
        assertEquals(0, printOps.intValue(), "the print view leaves NO PRINT timeline row");
    }

    @Test
    void multiItemOrderResolvesOnePrintTemplateChain() throws Exception {
        long marker = stamp();
        int orderId = seedSignedReport(marker, APPLIED_TEMPLATE_ID);
        jdbcTemplate.update("UPDATE exam_order SET exam_items = ?::jsonb WHERE id = ?",
                "[{\"itemId\":1024,\"itemName\":\"ENDRPT项目\",\"modality\":\"ENDO\"},"
                        + "{\"itemId\":1025,\"itemName\":\"ENDRPT项目二\",\"modality\":\"ENDO\"}]",
                orderId);
        org.mockito.Mockito.when(settingPrintTemplateApi.resolveInternal("ENDO"))
                .thenReturn(R.ofSuccess(
                        org.birdbro.lumen.feign.system.PrintTemplateResolved.builder()
                                .id(995).name("内镜多项目模板").title("内镜检查报告单")
                                .enable(1)
                                .config(java.util.Map.of("version", 1))
                                .build()));
        // the sign-time PDF archive already resolved once; this closure pins the
        // operator-facing print view itself, not the post-sign archive chain
        org.mockito.Mockito.clearInvocations(settingPrintTemplateApi);

        JsonNode view = parse(exchangeJson(HttpMethod.GET,
                REPORTS_URL + "/" + orderId + "/print-view", null, printToken()));
        assertEquals("200", view.path("code").asText(),
                "the multi-item print view succeeds: " + view);
        assertEquals(995, view.path("data").path("template").path("id").asInt(-1),
                "the one report chain resolves the selected template");
        assertEquals(APPLIED_TEMPLATE_ID, view.path("data").path("repTempId").asInt(-1),
                "the report's applied-template id remains the print anchor");
        assertTrue(view.path("data").path("report").path("patientStrip")
                .path("examitem").asText().contains("ENDRPT项目二"),
                "both items ride one report print face");
        org.mockito.Mockito.verify(settingPrintTemplateApi,
                org.mockito.Mockito.times(1)).resolveInternal("ENDO");
    }

    @Test
    void printViewServesMissingInstanceRefusalAndEveryReportState() throws Exception {
        long marker = stamp();
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, marker);
        JsonNode missing = parse(exchangeJson(HttpMethod.GET,
                REPORTS_URL + "/" + orderId + "/print-view", null, printToken()));
        assertEquals("A0440", missing.path("code").asText(),
                "a never-entered order refuses the missing-instance shape: " + missing);

        // the ALL-STATE read (user ruling 2026-12-10): the print view serves the
        // unsigned IN_DIAGNOSIS draft too - a look at the print style changes nothing
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/enter",
                null, printToken()));
        JsonNode draft = parse(exchangeJson(HttpMethod.GET,
                REPORTS_URL + "/" + orderId + "/print-view", null, printToken()));
        assertEquals("200", draft.path("code").asText(),
                "the print view serves the 诊断中 draft: " + draft);
        assertEquals(orderId, draft.path("data").path("orderId").asInt(),
                "the view answers the order id");
        String status = jdbcTemplate.queryForObject(
                "SELECT status FROM exam_order WHERE id = ?", String.class, orderId);
        assertEquals("IN_DIAGNOSIS", status, "the view leaves the order alone");
        Integer printOps = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_order_operation_log WHERE order_id = ? "
                + "AND action = 'PRINT'", Integer.class, orderId);
        assertEquals(0, printOps.intValue(), "the view leaves NO PRINT timeline row");
    }

    @Test
    void compoundPrintOnBlankFindingsRefusesBeforeAnyStateChange() throws Exception {
        // user ruling 2026-12-10: the compound print signs, so a blank 所见 refuses
        // BEFORE the sign - no COMPLETED flip, no version row, no log, no SUBMIT row
        long marker = stamp();
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, marker);
        String token = printToken();
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/enter",
                null, token));

        JsonNode refused = parse(exchangeJson(HttpMethod.POST,
                REPORTS_URL + "/" + orderId + "/print", null, token));
        assertEquals("A0400", refused.path("code").asText(),
                "the blank-findings compound print refuses the validation shape: " + refused);
        assertTrue(refused.path("msg").asText().contains("所见"),
                "the refusal names the empty findings: " + refused);
        String status = jdbcTemplate.queryForObject(
                "SELECT status FROM exam_order WHERE id = ?", String.class, orderId);
        assertEquals("IN_DIAGNOSIS", status, "the refused print signs nothing");
        // scoped to THIS order's report (pdf-archive-latest-pending verify round):
        // the shared test server holds cross-session orphan log rows no sweep
        // family reaches - a GLOBAL count would assert on strangers' data
        Integer logRows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_report_print_log WHERE report_id = ?",
                Integer.class, EndoReportFixtures.reportIdOf(jdbcTemplate, orderId));
        assertEquals(0, logRows.intValue(), "no print log rides the refusal");
        Integer versionRows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_report_pdf_version WHERE report_id = ?",
                Integer.class, EndoReportFixtures.reportIdOf(jdbcTemplate, orderId));
        assertEquals(0, versionRows.intValue(), "no PDF-version row rides the refusal");
        Integer submitOps = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_order_operation_log WHERE order_id = ? "
                + "AND action = 'SUBMIT'", Integer.class, orderId);
        assertEquals(0, submitOps.intValue(), "no SUBMIT timeline row rides the refusal");
    }

    // ----------------------------- 3.2 repTempId recording

    @Test
    void draftSaveRecordsTheAppliedTemplateIdAndOverwrites() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/enter",
                null, printToken()));
        parse(exchangeJson(HttpMethod.PUT, REPORTS_URL + "/" + orderId + "/draft",
                DRAFT_JSON_REP, printToken()));
        Integer recorded = jdbcTemplate.queryForObject(
                "SELECT rep_temp_id FROM exam_report_document WHERE order_id = ?", Integer.class,
                orderId);
        assertEquals(APPLIED_TEMPLATE_ID, recorded.intValue(),
                "the draft save records the applied writing-template id");

        // re-applying a DIFFERENT template overwrites with the latest id
        String reApplied = "{\"version\":1,\"sections\":[],\"repTempId\":606}";
        parse(exchangeJson(HttpMethod.PUT, REPORTS_URL + "/" + orderId + "/draft",
                reApplied, printToken()));
        Integer overwritten = jdbcTemplate.queryForObject(
                "SELECT rep_temp_id FROM exam_report_document WHERE order_id = ?", Integer.class,
                orderId);
        assertEquals(606, overwritten.intValue(), "the latest applied id overwrites");

        // a save without an applied template leaves the recorded id untouched (the
        // null-safe omission), and the content jsonb NEVER carries the anchor - the
        // column is its only store
        parse(exchangeJson(HttpMethod.PUT, REPORTS_URL + "/" + orderId + "/draft",
                DRAFT_JSON, printToken()));
        Integer untouched = jdbcTemplate.queryForObject(
                "SELECT rep_temp_id FROM exam_report_document WHERE order_id = ?", Integer.class,
                orderId);
        assertEquals(606, untouched.intValue(), "the null-safe save never clears the id");
        String contentRaw = jdbcTemplate.queryForObject(
                "SELECT content::text FROM exam_report_document WHERE order_id = ?", String.class,
                orderId);
        assertFalse(contentRaw.contains("repTempId"),
                "the content jsonb never persists the anchor field");
    }

    // ----------------------------- 3.3 print action

    @Test
    void firstPrintFlipsToPrintedAndLogsOneRowInOneTransaction() throws Exception {
        long marker = stamp();
        int orderId = seedSignedReport(marker, null);
        int reportId = EndoReportFixtures.reportIdOf(jdbcTemplate, orderId);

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
                "SELECT status, lock_owner_uid FROM exam_report_document WHERE order_id = ?", orderId);
        assertEquals("PRINTED", instance.get("status"),
                "the instance mirror follows the machine");
        assertNull(instance.get("lock_owner_uid"), "a signed report carries no enter lock");
        Map<String, Object> logRow = jdbcTemplate.queryForMap(
                "SELECT template_id, print_by, archive_status, pdf_url, print_time "
                + "FROM exam_report_print_log WHERE report_id = ?", reportId);
        assertEquals(1, ((Number) logRow.get("template_id")).intValue(),
                "the log row records the resolved template id (the seam's default)");
        assertEquals(runUserIdA().intValue(),
                ((Number) logRow.get("print_by")).intValue(),
                "the log row records the printing operator");
        assertNull(logRow.get("archive_status"),
                "the print log's archive face is DORMANT (design D4) - the archive "
                + "state lives on the PDF-version chain");
        assertNull(logRow.get("pdf_url"), "the dormant log row carries no pdf url");
        assertNotNull(logRow.get("print_time"), "the log row records the print moment");
        // the version chain: the SIGN (the fixture's submit) owns row 1 - the print
        // creates NO version (signed content is frozen; report-pdf-at-complete D3)
        Map<String, Object> version = jdbcTemplate.queryForMap(
                "SELECT version, trigger_source, archive_status FROM exam_report_pdf_version "
                + "WHERE report_id = ?", reportId);
        assertEquals(1, ((Number) version.get("version")).intValue(),
                "the sign event owns exactly version 1");
        assertEquals("SUBMIT", version.get("trigger_source"),
                "the fixture's plain submit carries the SUBMIT trigger");
        assertEquals("FAILED", version.get("archive_status"),
                "the default stubbed sidecar answers unavailable - the version row "
                + "records the honest failure state, the sign never refused");
        // the print landed on the order timeline too (the full-lifecycle ruling)
        Integer printOps = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_order_operation_log WHERE order_id = ? "
                + "AND action = 'PRINT'", Integer.class, orderId);
        assertEquals(1, printOps.intValue(), "the print logs one PRINT timeline row");
    }

    @Test
    void printOnUnEnteredReportIsRefusedWithNoLogRow() throws Exception {
        long marker = stamp();
        // a REGISTERED order never entered: no instance row exists - the print
        // refuses the missing-instance shape (the compound verb needs the 诊断中
        // instance; the unsigned-and-entered shape IS the compound success now)
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, marker);

        JsonNode refused = parse(exchangeJson(HttpMethod.POST,
                REPORTS_URL + "/" + orderId + "/print", null, printToken()));
        assertEquals("A0440", refused.path("code").asText(),
                "an un-entered report refuses the missing-instance shape: " + refused);
        Integer logRows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_report_print_log WHERE report_id IN "
                + "(SELECT id FROM exam_report_document WHERE order_id = ?)", Integer.class, orderId);
        assertEquals(0, logRows.intValue(), "no log row may ride a refused print");
        String status = jdbcTemplate.queryForObject(
                "SELECT status FROM exam_order WHERE id = ?", String.class, orderId);
        assertEquals("REGISTERED", status, "the refused print leaves the order alone");
    }

    @Test
    void compoundPrintFromDiagnosisSignsPrintsInOneClick() throws Exception {
        // report-pdf-at-complete design D3: the dominant operator habit - 打印 while
        // 诊断中 = the COMPOUND 完成-and-print verb; one click lands sign + flip +
        // log row (the PDF-version archive rides the sign inside the same tx)
        long marker = stamp();
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, marker);
        String token = printToken();
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/enter",
                null, token));
        parse(exchangeJson(HttpMethod.PUT, REPORTS_URL + "/" + orderId + "/draft",
                DRAFT_JSON, token));

        JsonNode printed = parse(exchangeJson(HttpMethod.POST,
                REPORTS_URL + "/" + orderId + "/print", null, token));
        assertEquals("200", printed.path("code").asText(),
                "the compound print from 诊断中 must succeed: " + printed);
        assertEquals("PRINTED", printed.path("data").path("status").asText(),
                "the compound print ends 已打印");
        String orderStatus = jdbcTemplate.queryForObject(
                "SELECT status FROM exam_order WHERE id = ?", String.class, orderId);
        assertEquals("PRINTED", orderStatus,
                "the compound print lands sign (COMPLETED) then flip (PRINTED)");
        Integer lockOwner = jdbcTemplate.queryForObject(
                "SELECT lock_owner_uid FROM exam_report_document WHERE order_id = ?",
                Integer.class, orderId);
        assertNull(lockOwner, "the compound print releases the lock on the sign landing");
        int reportId = EndoReportFixtures.reportIdOf(jdbcTemplate, orderId);
        Map<String, Object> version = jdbcTemplate.queryForMap(
                "SELECT version, trigger_source, generated_by FROM exam_report_pdf_version "
                + "WHERE report_id = ?", reportId);
        assertEquals(1, ((Number) version.get("version")).intValue(),
                "the compound sign owns version 1");
        assertEquals("COMPOUND_PRINT", version.get("trigger_source"),
                "the compound sign carries the COMPOUND_PRINT trigger");
        assertEquals(runUserIdA().intValue(),
                ((Number) version.get("generated_by")).intValue(),
                "the version row records the signing operator");
        Integer logRows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_report_print_log WHERE report_id = ?",
                Integer.class, reportId);
        assertEquals(1, logRows.intValue(), "the compound print appends its log row");
        Integer submitOps = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_order_operation_log WHERE order_id = ? "
                + "AND action = 'SUBMIT'", Integer.class, orderId);
        assertEquals(1, submitOps.intValue(),
                "the compound print leaves the SUBMIT timeline row too");
    }

    @Test
    void compoundPrintByANonOwnerRefusesWithTheLockConflict() throws Exception {
        // the compound verb rides the submit CAS: a foreign lock owner refuses the
        // print with the lock-conflict shape (no sign, no log row, no version row)
        long marker = stamp();
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, marker);
        String token = printToken();
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/enter",
                null, token));
        // the blank-findings gate precedes the CAS (2026-12-10) - the draft lands
        // the findings so the print reaches the lock-conflict refusal
        parse(exchangeJson(HttpMethod.PUT, REPORTS_URL + "/" + orderId + "/draft",
                DRAFT_JSON, token));
        // simulate a rival doctor holding the lock (the CAS predicate's own input)
        jdbcTemplate.update("UPDATE exam_report_document SET lock_owner_uid = 987654 "
                + "WHERE order_id = ?", orderId);

        JsonNode refused = parse(exchangeJson(HttpMethod.POST,
                REPORTS_URL + "/" + orderId + "/print", null, token));
        assertEquals("A0440", refused.path("code").asText(),
                "the non-owner compound print refuses the lock-conflict shape: "
                        + refused);
        assertTrue(refused.path("msg").asText().contains("987654"),
                "the refusal carries the foreign owner's identity: " + refused);
        String status = jdbcTemplate.queryForObject(
                "SELECT status FROM exam_order WHERE id = ?", String.class, orderId);
        assertEquals("IN_DIAGNOSIS", status, "the refused compound print signs nothing");
        Integer versionRows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_report_pdf_version WHERE report_id IN "
                + "(SELECT id FROM exam_report_document WHERE order_id = ?)", Integer.class, orderId);
        assertEquals(0, versionRows.intValue(), "no version row rides a refused sign");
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
                "SELECT COUNT(*) FROM exam_report_print_log WHERE report_id = "
                + "(SELECT id FROM exam_report_document WHERE order_id = ?)", Integer.class, orderId);
        assertEquals(2, logRows.intValue(), "each print appends its OWN log row");
        Integer versionRows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_report_pdf_version WHERE report_id = "
                + "(SELECT id FROM exam_report_document WHERE order_id = ?)", Integer.class, orderId);
        assertEquals(1, versionRows.intValue(),
                "prints never fork versions (the sign owns the chain)");
    }

    /**
     * The print-log latest read (report-print-template batch 6 task 6.1;
     * report-pdf-at-complete design D4 - the log's archive face is DORMANT): the
     * newest row answers with the log (print_time rides; archive_status/pdf_url are
     * null for every post-deploy row), and a report with no rows (or no instance)
     * answers the null carrier.
     */
    @Test
    void latestPrintLogReadsTheNewestRowAndAnswersNullWithoutRows() throws Exception {
        long marker = stamp();
        int orderId = seedSignedReport(marker, null);

        JsonNode noRows = parse(exchangeJson(HttpMethod.GET,
                REPORTS_URL + "/" + orderId + "/print-log/latest", null, printToken()));
        assertTrue(noRows.path("code").asText().equals("200") || noRows.path("code").asText().equals("204"),
                "the read never errors on an unprinted report: " + noRows);
        assertTrue(noRows.path("data").isMissingNode() || noRows.path("data").isNull(),
                "no log row answers the null carrier: " + noRows);

        JsonNode missing = parse(exchangeJson(HttpMethod.GET, REPORTS_URL + "/"
                + EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp())
                + "/print-log/latest", null, printToken()));
        assertTrue(missing.path("data").isMissingNode() || missing.path("data").isNull(),
                "a missing report instance answers the null carrier too: " + missing);
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/print",
                null, printToken()));
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/print",
                null, printToken()));

        JsonNode latest = parse(exchangeJson(HttpMethod.GET,
                REPORTS_URL + "/" + orderId + "/print-log/latest", null, printToken()));
        assertEquals("200", latest.path("code").asText(), "the read succeeds: " + latest);
        assertTrue(latest.path("data").path("archiveStatus").isNull(),
                "the log's archive face is dormant - every post-deploy row answers null");
        assertTrue(latest.path("data").path("pdfUrl").isNull(),
                "the dormant row carries no pdf url");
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
                "SELECT COUNT(*) FROM exam_report_print_log WHERE report_id IN "
                + "(SELECT id FROM exam_report_document WHERE order_id = ?)", Integer.class, orderId);
        assertEquals(0, logRows.intValue(), "the denied calls wrote nothing");
    }

    @Test
    void printCriticalMarkUsesTheLiveEventSnapshot() throws Exception {
        long marker = stamp();
        int orderId = seedSignedReport(marker, null);
        int reportId = EndoReportFixtures.reportIdOf(jdbcTemplate, orderId);
        jdbcTemplate.update(
                "INSERT INTO exam_report_critical_value (order_id, report_id,"
                + " critical_text, status, reported_by, reported_at)"
                + " VALUES (?, ?, 'ENDRPT 危急值', 'REPORTED', ?, NOW())",
                orderId, reportId, runUserIdA());
        JsonNode reported = parse(exchangeJson(HttpMethod.GET,
                REPORTS_URL + "/" + orderId + "/print-view", null, printToken()));
        assertEquals("ENDRPT 危急值", reported.path("data").path("report").path("critical")
                .asText(null), "the REPORTED marker renders the snapshot only");

        jdbcTemplate.update(
                "UPDATE exam_report_critical_value SET status = 'CONFIRMED', confirmed_by = ?,"
                + " confirmed_at = NOW() WHERE report_id = ?", runUserIdA(), reportId);
        JsonNode confirmed = parse(exchangeJson(HttpMethod.GET,
                REPORTS_URL + "/" + orderId + "/print-view", null, printToken()));
        String critical = confirmed.path("data").path("report").path("critical").asText();
        assertTrue(critical.startsWith("ENDRPT 危急值"),
                "the CONFIRMED marker retains the snapshot: " + critical);
        assertTrue(critical.contains("已确认临床"),
                "the CONFIRMED marker carries the confirmation phrase: " + critical);
    }

    @Test
    void printCriticalMarkStaysNullWithoutALiveEvent() throws Exception {
        long marker = stamp();
        int orderId = seedSignedReport(marker, null);
        JsonNode view = parse(exchangeJson(HttpMethod.GET,
                REPORTS_URL + "/" + orderId + "/print-view", null, printToken()));
        assertTrue(view.path("data").path("report").path("critical").isNull(),
                "no live event leaves the print marker null");
    }

    // ------------------------------------------------------------------ fixtures

    /**
     * Seeds one order driven to the signed landing: REGISTERED → enter → draft (the
     * applied-template id when given) → submit. The signed order stays signed for the
     * print scenarios.
     */
    private int seedSignedReport(long marker, Integer repTempId) throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, marker);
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
        return mintToken("endo:report:enter", "endo:report:draft", "endo:report:submit");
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
