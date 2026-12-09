package org.birdbro.lumen.us.report;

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
import org.birdbro.lumen.us.UsApiTestBase;
import org.birdbro.lumen.us.UsIntegrationTestBase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The PDF-archive pipeline proof (report-print-template batch 3, task 3.4; specs/
 * report-print-pipeline "Renderer Sidecar Contract and PDF Archive"), the sidecar
 * STUBBED at the Feign seam (the base's @MockBean family): the SUCCESS path assembles
 * the fully self-contained HTML - the payload seam injected with config + report and
 * the pasted images embedded as base64 data URIs read from the upload tree - renders
 * through the sidecar and stores the PDF under upload.home print-pdf/yyyy/MM/dd/ with
 * the log row settled ARCHIVED; the UNREACHABLE path (the sidecar answers null) and
 * the DEGRADED shell path leave the print standing (log + status committed) with the
 * log row's failure state recorded and NO file - a later print regenerates.
 *
 * @author birdbro
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class UsReportPrintArchiveTests extends UsApiTestBase {

    private static final String REPORTS_URL = "/api/v1/us/reports";

    /** The stubbed sidecar's PDF answer (the storage assertion keys on it). */
    private static final byte[] PDF_BYTES =
            "%PDF-1.4 us-report-print-archive-test".getBytes(StandardCharsets.UTF_8);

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
        UsReportFixtures.sweep(jdbcTemplate);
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
        UsReportFixtures.sweep(jdbcTemplate);
    }

    @Test
    void archiveSuccessEmbedsDataUrisStoresThePdfAndSettlesTheLogRow() throws Exception {
        long marker = stamp();
        int orderId = seedSignedReport(marker);
        // a REAL capture file in the upload tree - the dataUri conversion reads it
        String imageUrl = "/profile/captures/print-arch-" + marker + "/usrpt-1.png";
        byte[] pngBytes = "fake-png-bytes-for-print-archive".getBytes(StandardCharsets.UTF_8);
        FileUtil.writeBytes(pngBytes,
                UsIntegrationTestBase.uploadTestHome() + imageUrl);
        int captureId = seedCaptureRow(orderId, imageUrl, marker);
        // the pasted image carries the REAL upload-tree url (the fixture helper seeds
        // its own http face - the dataUri conversion reads THIS row's url)
        jdbcTemplate.update(
                "INSERT INTO us_report_image (report_id, capture_file_id, url, number_no)"
                        + " VALUES (?, ?, ?, 1)",
                UsReportFixtures.reportIdOf(jdbcTemplate, orderId), captureId, imageUrl);

        JsonNode printed = parse(exchangeJson(HttpMethod.POST,
                REPORTS_URL + "/" + orderId + "/print", null, printToken()));
        assertEquals("200", printed.path("code").asText(),
                "the print must succeed with a reachable sidecar: " + printed);

        // the assembled HTML is the SELF-CONTAINED document (the sidecar needs no
        // network access and no auth): the payload seam injected + the image embedded
        String html = renderedHtml.get();
        assertNotNull(html, "the sidecar must receive the assembled HTML");
        assertTrue(html.contains("window.__PRINT_DATA__ = {\"config\":"),
                "the payload seam carries the config (design D1)");
        assertTrue(html.contains("data:image/png;base64,"
                        + Base64.encode(pngBytes)),
                "the pasted image embeds as a data URI from the upload tree");
        assertTrue(html.contains("\"accno\":\"USRPT-" + marker + "\""),
                "the report data rides the payload");

        // the log row settles ARCHIVED with the stored url; the PDF file is real
        Map<String, Object> logRow = jdbcTemplate.queryForMap(
                "SELECT pdf_url, archive_status FROM us_report_print_log WHERE report_id "
                + "= (SELECT id FROM us_report WHERE order_id = ?)", orderId);
        assertEquals("ARCHIVED", logRow.get("archive_status"),
                "a successful archive settles the log row ARCHIVED");
        String pdfUrl = String.valueOf(logRow.get("pdf_url"));
        assertTrue(pdfUrl.matches("^/profile/print-pdf/\\d{4}/\\d{2}/\\d{2}/.+\\.pdf$"),
                "the archived PDF lives under print-pdf/yyyy/MM/dd/: " + pdfUrl);
        byte[] stored = FileUtil.readBytes(
                UsIntegrationTestBase.uploadTestHome() + pdfUrl);
        assertTrue(stored != null && stored.length == PDF_BYTES.length
                && new String(stored, StandardCharsets.UTF_8).startsWith("%PDF"),
                "the stored file carries the sidecar's PDF bytes");
    }

    @Test
    void unreachableSidecarRecordsTheFailureStateAndPrintStands() throws Exception {
        long marker = stamp();
        int orderId = seedSignedReport(marker);
        int pdfFilesBefore = archivedPdfCount();
        // the UNREACHABLE sidecar: the honest fallback answer (null) - the base's own
        // default; re-stub to keep this scenario independent of the success stub
        Mockito.when(renderClient.render(Mockito.any())).thenAnswer(inv -> null);

        JsonNode printed = parse(exchangeJson(HttpMethod.POST,
                REPORTS_URL + "/" + orderId + "/print", null, printToken()));
        assertEquals("200", printed.path("code").asText(),
                "the print action still completes when the sidecar is unreachable: "
                + printed);
        assertEquals("PRINTED", printed.path("data").path("status").asText(),
                "the status transition is unaffected by the archive degrade");

        Map<String, Object> logRow = jdbcTemplate.queryForMap(
                "SELECT pdf_url, archive_status FROM us_report_print_log WHERE report_id "
                + "= (SELECT id FROM us_report WHERE order_id = ?)", orderId);
        assertEquals("FAILED", logRow.get("archive_status"),
                "the log row records the archive failure state");
        assertNull(logRow.get("pdf_url"), "a failed archive carries no pdf url");
        String orderStatus = jdbcTemplate.queryForObject(
                "SELECT status FROM exam_order WHERE id = ?", String.class, orderId);
        assertEquals("PRINTED", orderStatus, "the print never rolls back on a degrade");
        assertEquals(pdfFilesBefore, archivedPdfCount(),
                "no PDF file may land on a failed archive");
    }

    @Test
    void degradedShellRecordsTheFailureStateAndNeverRenders() throws Exception {
        long marker = stamp();
        int orderId = seedSignedReport(marker);
        int pdfFilesBefore = archivedPdfCount();
        // the renderer asset degrade: the shell read answers null data - the archive
        // fail-closes on the omission and never reaches the sidecar
        Mockito.when(settingPrintTemplateApi.getRendererShell())
                .thenAnswer(inv -> R.ofSuccess(null));

        JsonNode printed = parse(exchangeJson(HttpMethod.POST,
                REPORTS_URL + "/" + orderId + "/print", null, printToken()));
        assertEquals("200", printed.path("code").asText(),
                "the print action still completes on a degraded shell: " + printed);
        Map<String, Object> logRow = jdbcTemplate.queryForMap(
                "SELECT pdf_url, archive_status FROM us_report_print_log WHERE report_id "
                + "= (SELECT id FROM us_report WHERE order_id = ?)", orderId);
        assertEquals("FAILED", logRow.get("archive_status"),
                "the log row records the archive failure state");
        assertNull(renderedHtml.get(),
                "the sidecar is never called without the shell");
        assertEquals(pdfFilesBefore, archivedPdfCount(),
                "no PDF file may land on a failed archive");
    }

    // ------------------------------------------------------------------ fixtures

    /** The archived-PDF files on disk (the no-file degrade assertion). */
    private int archivedPdfCount() {
        java.io.File dir = new java.io.File(
                UsIntegrationTestBase.uploadTestHome() + "/profile/print-pdf");
        return dir.exists() && dir.isDirectory()
                ? FileUtil.listFileNames(dir.getAbsolutePath()).size() : 0;
    }

    /** One staging-pool row pointing at the REAL upload-tree file. */
    private int seedCaptureRow(int orderId, String url, long marker) {
        Integer id = jdbcTemplate.queryForObject(
                "INSERT INTO us_capture_file (order_id, url, mime, file_name)"
                        + " VALUES (?, ?, 'image/png', ?) RETURNING id",
                Integer.class, orderId, url, "usrpt-" + marker + ".png");
        return id;
    }

    /** The signed landing: REGISTERED → enter → draft → submit. */
    private int seedSignedReport(long marker) throws Exception {
        int orderId = UsReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, marker);
        String token = printToken();
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/enter",
                null, token));
        parse(exchangeJson(HttpMethod.PUT, REPORTS_URL + "/" + orderId + "/draft",
                "{\"version\":1,\"sections\":[],\"findingsText\":\"USRPT 归档所见\"}",
                token));
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/submit",
                null, token));
        return orderId;
    }

    private String printToken() {
        return mintToken("us:report:enter", "us:report:draft", "us:report:submit");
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
