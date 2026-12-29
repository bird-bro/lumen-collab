package org.birdbro.lumen.endo.report;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import cn.hutool.core.codec.Base64;
import cn.hutool.core.io.FileUtil;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.AfterAll;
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
import org.birdbro.lumen.endo.EndoApiTestBase;
import org.birdbro.lumen.endo.EndoIntegrationTestBase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The PDF-version archive proof (report-pdf-at-complete, task 3.3; specs/exam-report
 * "Versioned PDF Archive" + specs/report-print-pipeline "Renderer Sidecar Contract
 * and PDF Archive"), the sidecar STUBBED at the Feign seam (the base's @MockBean
 * family): the archive rides the SIGN event, never the plain print - the SUCCESS
 * path assembles the fully self-contained HTML (the payload seam injected with
 * config + report, the pasted images embedded as base64 data URIs read from the
 * upload tree), renders through the sidecar and stores the PDF under upload.home
 * print-pdf/yyyy/MM/dd/ with the version row settled ARCHIVED; the UNREACHABLE and
 * DEGRADED-SHELL paths leave the sign standing (COMPLETED committed) with the
 * version row's failure state and NO file - repair is a re-sign (version N+1). The
 * COMPOUND 诊断中 print signs + prints + archives in one click (COMPOUND_PRINT
 * trigger); a re-sign after 修改报告 appends version N+1 and NEVER rewrites version
 * N; the plain print of a signed report creates no version and leaves the log row's
 * archive columns dormant.
 *
 * @author birdbro
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class EndoReportPrintArchiveTests extends EndoApiTestBase {

    private static final String REPORTS_URL = "/api/v1/endo/reports";

    /** The stubbed sidecar's PDF answer (the storage assertion keys on it). */
    private static final byte[] PDF_BYTES =
            "%PDF-1.4 endo-report-print-archive-test".getBytes(StandardCharsets.UTF_8);

    /**
     * The assembled HTML captured from the sidecar seam (the self-contained-assembly
     * assertion source - the storage only proves bytes landed).
     */
    private final AtomicReference<String> renderedHtml = new AtomicReference<>();

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void sweepAndStubSidecar() {
        EndoReportFixtures.sweep(jdbcTemplate);
        // the SUCCESS-path sidecar stub: capture the assembled HTML, answer PDF bytes
        renderedHtml.set(null);
        Mockito.when(renderClient.render(Mockito.any()))
                .thenAnswer(inv -> {
                    renderedHtml.set(inv.getArgument(0));
                    return PDF_BYTES;
                });
    }

    @AfterAll
    void sweepAfterClass() {
        EndoReportFixtures.sweep(jdbcTemplate);
    }

    @Test
    void submitArchivesVersionOneAsTheSelfContainedDocument() throws Exception {
        long marker = stamp();
        int orderId = seedSignedReport(marker);
        int reportId = EndoReportFixtures.reportIdOf(jdbcTemplate, orderId);
        // a REAL capture file in the upload tree - the dataUri conversion reads it
        String imageUrl = "/profile/captures/print-arch-" + marker + "/usrpt-1.png";
        byte[] pngBytes = "fake-png-bytes-for-print-archive".getBytes(StandardCharsets.UTF_8);
        FileUtil.writeBytes(pngBytes,
                EndoIntegrationTestBase.uploadTestHome() + imageUrl);
        int captureId = seedCaptureRow(orderId, imageUrl, marker);
        // the pasted image carries the REAL upload-tree url (the fixture helper seeds
        // its own http face - the dataUri conversion reads THIS row's url)
        jdbcTemplate.update(
                "INSERT INTO exam_report_image (report_id, capture_file_id, url, number_no)"
                        + " VALUES (?, ?, ?, 1)",
                reportId, captureId, imageUrl);
        // the seeded report signed BEFORE the image landed - re-archiving needs a
        // re-sign; the paste happened pre-sign here, so re-sign once to archive it
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/reopen",
                null, printToken()));
        parse(exchangeJson(HttpMethod.PUT, REPORTS_URL + "/" + orderId + "/draft",
                "{\"version\":1,\"sections\":[],\"findingsText\":\"ENDRPT 归档所见\"}",
                printToken()));
        renderedHtml.set(null);
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/submit",
                null, printToken()));

        // the assembled HTML is the SELF-CONTAINED document (the sidecar needs no
        // network access and no auth): the payload seam injected + the image embedded
        String html = renderedHtml.get();
        assertNotNull(html, "the sidecar must receive the assembled HTML");
        assertTrue(html.contains("window.__PRINT_DATA__ = {\"config\":"),
                "the payload seam carries the config (design D1)");
        assertTrue(html.contains("data:image/png;base64,"
                        + Base64.encode(pngBytes)),
                "the pasted image embeds as a data URI from the upload tree");
        assertTrue(html.contains("\"accno\":\""
                        + EndoReportFixtures.accessionOf(jdbcTemplate, orderId) + "\""),
                "the report data rides the payload");

        // the version row settles ARCHIVED with the stored url; the PDF file is real
        Map<String, Object> version = jdbcTemplate.queryForMap(
                "SELECT version, pdf_url, archive_status, trigger_source, generated_by "
                + "FROM exam_report_pdf_version WHERE report_id = ? ORDER BY version DESC LIMIT 1",
                reportId);
        assertEquals(2, ((Number) version.get("version")).intValue(),
                "the re-sign owns version 2 (version 1 archived pre-image)");
        assertEquals("ARCHIVED", version.get("archive_status"),
                "a successful archive settles the version row ARCHIVED");
        assertEquals("SUBMIT", version.get("trigger_source"),
                "the plain submit carries the SUBMIT trigger");
        String pdfUrl = String.valueOf(version.get("pdf_url"));
        assertTrue(pdfUrl.matches("^/profile/print-pdf/\\d{4}/\\d{2}/\\d{2}/.+\\.pdf$"),
                "the archived PDF lives under print-pdf/yyyy/MM/dd/: " + pdfUrl);
        byte[] stored = FileUtil.readBytes(
                EndoIntegrationTestBase.uploadTestHome() + pdfUrl);
        assertTrue(stored != null && stored.length == PDF_BYTES.length
                && new String(stored, StandardCharsets.UTF_8).startsWith("%PDF"),
                "the stored file carries the sidecar's PDF bytes");
    }

    @Test
    void unreachableSidecarRecordsTheFailureStateAndTheSignStands() throws Exception {
        long marker = stamp();
        // the UNREACHABLE sidecar BEFORE the sign: the honest fallback answer (null)
        Mockito.when(renderClient.render(Mockito.any())).thenAnswer(inv -> null);
        int orderId = seedSignedReport(marker);
        int reportId = EndoReportFixtures.reportIdOf(jdbcTemplate, orderId);
        int pdfFilesBefore = archivedPdfCount();

        Map<String, Object> version = jdbcTemplate.queryForMap(
                "SELECT version, pdf_url, archive_status FROM exam_report_pdf_version "
                + "WHERE report_id = ?", reportId);
        assertEquals(1, ((Number) version.get("version")).intValue(),
                "the sign owns version 1");
        assertEquals("FAILED", version.get("archive_status"),
                "the version row records the archive failure state");
        assertNull(version.get("pdf_url"), "a failed archive carries no pdf url");
        String orderStatus = jdbcTemplate.queryForObject(
                "SELECT status FROM exam_order WHERE id = ?", String.class, orderId);
        assertEquals("COMPLETED", orderStatus, "the sign never rolls back on a degrade");
        assertEquals(pdfFilesBefore, archivedPdfCount(),
                "no PDF file may land on a failed archive");

        // the plain print still works and touches NEITHER the chain nor the log face
        JsonNode printed = parse(exchangeJson(HttpMethod.POST,
                REPORTS_URL + "/" + orderId + "/print", null, printToken()));
        assertEquals("200", printed.path("code").asText(),
                "the print action still completes when the archive failed: " + printed);
        assertEquals("PRINTED", printed.path("data").path("status").asText(),
                "the status transition is unaffected by the archive degrade");
        Map<String, Object> logRow = jdbcTemplate.queryForMap(
                "SELECT archive_status, pdf_url FROM exam_report_print_log WHERE report_id = ?",
                reportId);
        assertNull(logRow.get("archive_status"),
                "the print log's archive face is dormant (design D4)");
        assertNull(logRow.get("pdf_url"), "the dormant log row carries no pdf url");
        Integer versionRows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_report_pdf_version WHERE report_id = ?",
                Integer.class, reportId);
        assertEquals(1, versionRows.intValue(), "the plain print creates NO version");
    }

    @Test
    void degradedShellRecordsTheFailureStateAndNeverRenders() throws Exception {
        long marker = stamp();
        // the renderer asset degrade BEFORE the sign: the shell read answers null -
        // the archive fail-closes on the omission and never reaches the sidecar
        Mockito.when(settingPrintTemplateApi.getRendererShell()).thenReturn(null);
        int orderId = seedSignedReport(marker);
        int reportId = EndoReportFixtures.reportIdOf(jdbcTemplate, orderId);
        int pdfFilesBefore = archivedPdfCount();

        Map<String, Object> version = jdbcTemplate.queryForMap(
                "SELECT pdf_url, archive_status FROM exam_report_pdf_version "
                + "WHERE report_id = ?", reportId);
        assertEquals("FAILED", version.get("archive_status"),
                "the version row records the archive failure state");
        assertNull(renderedHtml.get(),
                "the sidecar is never called without the shell");
        assertEquals(pdfFilesBefore, archivedPdfCount(),
                "no PDF file may land on a failed archive");
    }

    @Test
    void compoundPrintFromDiagnosisArchivesVersionOneWithTheCompoundTrigger()
            throws Exception {
        long marker = stamp();
        // the COMPOUND verb: enter → draft → PRINT (no submit step) - one click signs
        // (version row inside the tx) + flips + logs; the archive lands after commit
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, marker);
        String token = printToken();
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/enter",
                null, token));
        parse(exchangeJson(HttpMethod.PUT, REPORTS_URL + "/" + orderId + "/draft",
                "{\"version\":1,\"sections\":[],\"findingsText\":\"ENDRPT 复合打印所见\"}",
                token));
        renderedHtml.set(null);

        JsonNode printed = parse(exchangeJson(HttpMethod.POST,
                REPORTS_URL + "/" + orderId + "/print", null, token));
        assertEquals("200", printed.path("code").asText(),
                "the compound print must succeed: " + printed);
        assertEquals("PRINTED", printed.path("data").path("status").asText(),
                "the compound print ends 已打印");

        int reportId = EndoReportFixtures.reportIdOf(jdbcTemplate, orderId);
        Map<String, Object> version = jdbcTemplate.queryForMap(
                "SELECT version, trigger_source, archive_status, pdf_url FROM "
                + "exam_report_pdf_version WHERE report_id = ?", reportId);
        assertEquals(1, ((Number) version.get("version")).intValue(),
                "the compound sign owns version 1");
        assertEquals("COMPOUND_PRINT", version.get("trigger_source"),
                "the compound sign carries the COMPOUND_PRINT trigger");
        assertEquals("ARCHIVED", version.get("archive_status"),
                "the reachable sidecar settles the compound sign's archive");
        assertNotNull(version.get("pdf_url"), "the archived url rides the version row");
        assertNotNull(renderedHtml.get(), "the compound sign's archive renders");
    }

    @Test
    void reSignAfterReopenAppendsANewVersionAndKeepsHistory() throws Exception {
        long marker = stamp();
        int orderId = seedSignedReport(marker);
        int reportId = EndoReportFixtures.reportIdOf(jdbcTemplate, orderId);
        Map<String, Object> versionOne = jdbcTemplate.queryForMap(
                "SELECT version, pdf_url, archive_status FROM exam_report_pdf_version "
                + "WHERE report_id = ? AND version = 1", reportId);
        assertEquals("ARCHIVED", versionOne.get("archive_status"),
                "version 1 archived under the success stub");
        String versionOneUrl = String.valueOf(versionOne.get("pdf_url"));

        // 修改报告 → edit → complete again: version 2 appends, version 1 is IMMUTABLE
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/reopen",
                null, printToken()));
        parse(exchangeJson(HttpMethod.PUT, REPORTS_URL + "/" + orderId + "/draft",
                "{\"version\":1,\"sections\":[],\"findingsText\":\"ENDRPT 修订所见\"}",
                printToken()));
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/submit",
                null, printToken()));

        Integer versionCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_report_pdf_version WHERE report_id = ?",
                Integer.class, reportId);
        assertEquals(2, versionCount.intValue(), "the re-sign appends version 2");
        Map<String, Object> versionOneAfter = jdbcTemplate.queryForMap(
                "SELECT pdf_url, archive_status, generated_time FROM exam_report_pdf_version "
                + "WHERE report_id = ? AND version = 1", reportId);
        assertEquals(versionOneUrl, versionOneAfter.get("pdf_url"),
                "version 1's archived url is untouched (immutable history)");
        assertEquals("ARCHIVED", versionOneAfter.get("archive_status"),
                "version 1 stays ARCHIVED");
        Map<String, Object> versionTwo = jdbcTemplate.queryForMap(
                "SELECT pdf_url, archive_status FROM exam_report_pdf_version "
                + "WHERE report_id = ? AND version = 2", reportId);
        assertEquals("ARCHIVED", versionTwo.get("archive_status"),
                "version 2 archives too");
        assertFalse(versionTwo.get("pdf_url").equals(versionOneUrl),
                "each version stores its OWN pdf file");
    }

    @Test
    void latestPdfVersionReadAnswersTheNewestRowOfAnyStatus() throws Exception {
        long marker = stamp();
        // a never-signed order: no instance, no chain - the null carrier
        JsonNode missing = parse(exchangeJson(HttpMethod.GET, REPORTS_URL + "/"
                + EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp())
                + "/pdf-archive/latest", null, printToken()));
        assertTrue(missing.path("data").isMissingNode() || missing.path("data").isNull(),
                "a report with no version rows answers the null carrier: " + missing);

        // a FAILED-only chain answers the FAILED face - pdfUrl null (no archive
        // exists, but the newest row is the honest answer, not the null carrier)
        Mockito.when(renderClient.render(Mockito.any())).thenAnswer(inv -> null);
        int degradedOrderId = seedSignedReport(stamp() + 1);
        JsonNode degraded = parse(exchangeJson(HttpMethod.GET,
                REPORTS_URL + "/" + degradedOrderId + "/pdf-archive/latest",
                null, printToken()));
        assertEquals("200", degraded.path("code").asText(),
                "the read succeeds on a FAILED chain: " + degraded);
        assertEquals("FAILED", degraded.path("data").path("archiveStatus").asText(),
                "a FAILED newest row answers its face");
        assertTrue(degraded.path("data").path("pdfUrl").isNull(),
                "a FAILED newest row carries no pdf url");
        Mockito.when(renderClient.render(Mockito.any()))
                .thenAnswer(inv -> {
                    renderedHtml.set(inv.getArgument(0));
                    return PDF_BYTES;
                });

        // a PENDING newest row over an older ARCHIVED version: the honest in-flight
        // face - the older version's url is NEVER substituted (the stale-download
        // defect this change fixes; coordination doc pdf-archive-latest-pending)
        int orderId = seedSignedReport(marker);
        int reportId = EndoReportFixtures.reportIdOf(jdbcTemplate, orderId);
        jdbcTemplate.update(
                "INSERT INTO exam_report_pdf_version (report_id, version, archive_status, "
                        + "trigger_source) VALUES (?, 2, 'PENDING', 'SUBMIT')", reportId);
        JsonNode pending = parse(exchangeJson(HttpMethod.GET,
                REPORTS_URL + "/" + orderId + "/pdf-archive/latest", null, printToken()));
        assertEquals(2, pending.path("data").path("version").asInt(-1),
                "the PENDING newest row answers (never the older archived row)");
        assertEquals("PENDING", pending.path("data").path("archiveStatus").asText(),
                "the in-flight face carries the PENDING token");
        assertTrue(pending.path("data").path("pdfUrl").isNull(),
                "a PENDING newest row carries no pdf url - the older url never substitutes");

        // the same row settling FAILED keeps the null url (no older-version fallback)
        jdbcTemplate.update(
                "UPDATE exam_report_pdf_version SET archive_status = 'FAILED' "
                        + "WHERE report_id = ? AND version = 2", reportId);
        JsonNode failed = parse(exchangeJson(HttpMethod.GET,
                REPORTS_URL + "/" + orderId + "/pdf-archive/latest", null, printToken()));
        assertEquals("FAILED", failed.path("data").path("archiveStatus").asText(),
                "the FAILED face rides the newest row");
        assertTrue(failed.path("data").path("pdfUrl").isNull(),
                "a FAILED newest row over an older ARCHIVED version still answers no url");

        // the newest ARCHIVED version answers with its face (read-only, no writes):
        // the re-sign rides the fake FAILED row (next = max+1 = version 3)
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/reopen",
                null, printToken()));
        parse(exchangeJson(HttpMethod.PUT, REPORTS_URL + "/" + orderId + "/draft",
                "{\"version\":1,\"sections\":[],\"findingsText\":\"ENDRPT 修订所见\"}",
                printToken()));
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/submit",
                null, printToken()));
        JsonNode latest = parse(exchangeJson(HttpMethod.GET,
                REPORTS_URL + "/" + orderId + "/pdf-archive/latest", null, printToken()));
        assertEquals("200", latest.path("code").asText(), "the read succeeds: " + latest);
        assertEquals(3, latest.path("data").path("version").asInt(-1),
                "the NEWEST archived version answers (never an older one)");
        assertEquals("ARCHIVED", latest.path("data").path("archiveStatus").asText(),
                "the read face carries the archived token");
        assertTrue(String.valueOf(latest.path("data").path("pdfUrl").asText())
                .matches("^/profile/print-pdf/\\d{4}/\\d{2}/\\d{2}/.+\\.pdf$"),
                "the version's url rides the read");
        assertNotNull(latest.path("data").path("generatedTime").asText(null),
                "the sign moment rides the read");
        Integer versionRows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_report_pdf_version WHERE report_id = ?",
                Integer.class, reportId);
        assertEquals(3, versionRows.intValue(), "the read wrote nothing");
    }

    @Test
    void pdfArchiveLatestGatesOnPerms() throws Exception {
        long marker = stamp();
        int orderId = seedSignedReport(marker);
        JsonNode tokenless = parse(exchangeJson(HttpMethod.GET,
                REPORTS_URL + "/" + orderId + "/pdf-archive/latest", null, null));
        assertEquals("203", tokenless.path("code").asText(),
                "a tokenless read answers the entry point's 203: " + tokenless);
        JsonNode denied = parse(exchangeJson(HttpMethod.GET,
                REPORTS_URL + "/" + orderId + "/pdf-archive/latest", null, noPermToken()));
        assertEquals("A0301", denied.path("code").asText(),
                "an authenticated perm-less read is denied A0301: " + denied);
    }

    // ------------------------------------------------------------------ fixtures

    /** The archived-PDF files on disk (the no-file degrade assertion). */
    private int archivedPdfCount() {
        java.io.File dir = new java.io.File(
                EndoIntegrationTestBase.uploadTestHome() + "/profile/print-pdf");
        return dir.exists() && dir.isDirectory()
                ? FileUtil.listFileNames(dir.getAbsolutePath()).size() : 0;
    }

    /** One staging-pool row pointing at the REAL upload-tree file. */
    private int seedCaptureRow(int orderId, String url, long marker) {
        Integer id = jdbcTemplate.queryForObject(
                "INSERT INTO exam_capture_file (order_id, url, mime, file_name)"
                        + " VALUES (?, ?, 'image/png', ?) RETURNING id",
                Integer.class, orderId, url, "usrpt-" + marker + ".png");
        return id;
    }

    /** The signed landing: REGISTERED → enter → draft → submit. */
    private int seedSignedReport(long marker) throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, marker);
        String token = printToken();
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/enter",
                null, token));
        parse(exchangeJson(HttpMethod.PUT, REPORTS_URL + "/" + orderId + "/draft",
                "{\"version\":1,\"sections\":[],\"findingsText\":\"ENDRPT 归档所见\"}",
                token));
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/submit",
                null, token));
        return orderId;
    }

    private String printToken() {
        return mintToken("endo:report:enter", "endo:report:draft", "endo:report:submit");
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
