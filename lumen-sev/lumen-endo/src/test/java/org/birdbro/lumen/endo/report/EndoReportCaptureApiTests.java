package org.birdbro.lumen.endo.report;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import org.birdbro.common.core.pojo.user.UserEntry;
import org.birdbro.common.core.pojo.user.UserLogin;
import org.birdbro.common.core.pojo.user.UserSign;

import org.birdbro.lumen.endo.EndoApiTestBase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The capture staging pool proof (endo-report-workflow-sev batch 3, task 3.1; specs/
 * exam-report "Capture Staging Pool" - the two WHEN/THEN scenarios ARE the acceptance
 * gate), REAL HTTP multipart through the real security chain: the upload
 * ({@code POST /api/v1/endo/captures}, PNG/JPG/WebM with the orderId) stores the bytes on the
 * org-logo-upload storage convention (FileUtils under {@code upload.home}, the returned
 * {@code /profile/captures/...} value served anonymously) and persists the pool row;
 * the per-order list and the single delete complete the surface. The acceptance
 * cornerstone is the 免锁旁路 (staging bypasses the report lock): a capture uploaded
 * WHILE ANOTHER OPERATOR holds the report lock lands and lists - no lock check, no
 * token change; the pool delete cascades pasted images with a hole-free renumber
 * (design decision 5), and staging files survive abandon and re-enter.
 *
 * <p><b>Two operator contexts</b> (the brief's hard rule): operator A is the run
 * identity from {@code EndoApiTestBase} (the lock holder); operator C is a SECOND
 * run-scoped clone ({@code itus3c_} family, distinct from the lifecycle suite's
 * {@code itus3b_} family) minted and swept by this suite - the bypass needs a writer
 * who is NOT the lock owner.</p>
 *
 * <p>Fixtures hard-DELETE on the {@code ENDRPT-} family (never the registration suites'
 * {@code ENDO3-} keys - the two suites share the long-lived database).</p>
 *
 * @author birdbro
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class EndoReportCaptureApiTests extends EndoApiTestBase {

    private static final String CAPTURES_URL = "/api/v1/endo/captures";
    private static final String REPORTS_URL = "/api/v1/endo/reports";

    /** The stored value shape: the upload.capture prefix + yyyy/MM/dd + uuid.ext. */
    private static final Pattern RETURNED_URL = Pattern.compile(
            "^/profile/captures/\\d{4}/\\d{2}/\\d{2}/[0-9a-f-]{36}\\.(png|jpg|jpeg|webm)$");

    /**
     * Operator C's run-scoped identity: the {@code itus3c_} family (distinct from the
     * lifecycle suite's {@code itus3b_} and the base's {@code itus3_} families), cloned
     * from the seeded admin the same way.
     */
    private static final String RUN_ACCOUNT_C = "itus3c_" + System.currentTimeMillis();

    /** Id of operator C's user row; null until {@link #operatorCToken()} ensures it. */
    private static volatile Long runUserIdC;

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** The test upload root (the base's dynamic property - a per-JVM temp dir). */
    @Value("${upload.home}")
    private String uploadHome;

    @BeforeEach
    void sweepBeforeTest() {
        EndoReportFixtures.sweep(jdbcTemplate);
    }

    @AfterAll
    void sweepAfterClass() {
        EndoReportFixtures.sweep(jdbcTemplate);
        EndoReportFixtures.sweepOperator(jdbcTemplate, RUN_ACCOUNT_C);
    }

    // ---------------------------------- 3.1 upload (multipart, row + disk + read-back)

    @Test
    void uploadPersistsRowDiskBytesAndServesAnonymously() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        Path frame = writeTemp("usrpt-cap.png", content(1024, (byte) 7));

        JsonNode response = parse(postCapture(frame, orderId, operatorAToken()));
        assertEquals("200", response.path("code").asText(),
                "the png upload must succeed through the real chain: " + response);
        JsonNode item = response.path("data");
        int captureId = item.path("id").asInt(-1);
        assertTrue(captureId > 0, "the pool row id rides the upload response: " + item);
        String url = item.path("url").asText("");
        assertTrue(RETURNED_URL.matcher(url).matches(),
                "the stored value is the /profile/captures/<yyyy/MM/dd>/<uuid>.png shape: " + url);
        assertEquals("image/png", item.path("mime").asText(),
                "the mime rides the extension mapping");
        assertEquals("usrpt-cap.png", item.path("fileName").asText(),
                "the original display name is kept");

        // the pool row: the order anchor + the carried url/mime/fileName
        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT order_id, url, mime, file_name FROM exam_capture_file WHERE id = ?",
                captureId);
        assertEquals(orderId, ((Number) row.get("order_id")).intValue(),
                "the pool row anchors the order");
        assertEquals(url, row.get("url"), "the stored value is the returned url");
        assertEquals("image/png", row.get("mime"), "the mime column carries the mapping");
        assertEquals("usrpt-cap.png", row.get("file_name"), "the display name persists");

        // the bytes are on disk under upload.home and serve anonymously via /profile/**
        Path onDisk = Path.of(uploadHome).resolve(url.substring(1));
        assertTrue(Files.exists(onDisk), "the uploaded bytes must exist: " + onDisk);
        assertEquals(1024, Files.size(onDisk), "the stored file keeps the posted size");
        ResponseEntity<byte[]> readBack = restTemplate.getForEntity(url, byte[].class);
        assertEquals(200, readBack.getStatusCode().value(),
                "the stored path serves anonymously (no token, no envelope)");
        assertEquals(1024, readBack.getBody() == null ? -1 : readBack.getBody().length,
                "the read-back serves the identical bytes");
    }

    @Test
    void jpgUploadCarriesTheJpegMime() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        Path frame = writeTemp("usrpt-cap.jpg", content(64, (byte) 3));

        JsonNode response = parse(postCapture(frame, orderId, operatorAToken()));
        assertEquals("200", response.path("code").asText(),
                "the jpg upload must succeed (JPG is the endpoint's accepted set): "
                        + response);
        assertEquals("image/jpeg", response.path("data").path("mime").asText(),
                "jpg/jpeg map to image/jpeg");
    }

    @Test
    void webmUploadCarriesTheVideoMime() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        Path recording = writeTemp("usrpt-record.webm", content(256, (byte) 8));

        JsonNode response = parse(postCapture(recording, orderId, operatorAToken()));
        assertEquals("200", response.path("code").asText(),
                "the WebM upload must succeed through the real chain: " + response);
        JsonNode item = response.path("data");
        int captureId = item.path("id").asInt(-1);
        assertTrue(captureId > 0, "the video pool row id rides the upload response: " + item);
        String url = item.path("url").asText("");
        assertTrue(RETURNED_URL.matcher(url).matches(),
                "the WebM value keeps the capture-pool URL shape: " + url);
        assertEquals("video/webm", item.path("mime").asText(),
                "the WebM extension maps to video/webm");
        assertEquals("usrpt-record.webm", item.path("fileName").asText(),
                "the original display name is kept");

        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT order_id, url, mime, file_name FROM exam_capture_file WHERE id = ?",
                captureId);
        assertEquals(orderId, ((Number) row.get("order_id")).intValue(),
                "the video row anchors the order");
        assertEquals("video/webm", row.get("mime"), "the mime column carries video/webm");
        Path onDisk = Path.of(uploadHome).resolve(url.substring(1));
        assertTrue(Files.exists(onDisk), "the video bytes must exist: " + onDisk);
        assertEquals(256, Files.size(onDisk), "the stored file keeps the posted size");
    }

    @Test
    void recordingUploadIdIsIdempotentAcrossRetries() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        String uploadId = UUID.randomUUID().toString();
        Path first = writeTemp("usrpt-rec-first.webm", content(128, (byte) 9));
        Path retry = writeTemp("usrpt-rec-retry.webm", content(96, (byte) 10));

        JsonNode created = parse(postCapture(first, orderId, operatorAToken(), uploadId));
        assertEquals("200", created.path("code").asText(),
                "the first recording upload must succeed: " + created);
        JsonNode item = created.path("data");
        int captureId = item.path("id").asInt(-1);
        String url = item.path("url").asText("");
        assertEquals(uploadId, item.path("uploadId").asText(""),
                "the response carries the retry key");
        assertEquals("video/webm", item.path("mime").asText(), "the recording maps to WebM");

        JsonNode retried = parse(postCapture(retry, orderId, operatorAToken(), uploadId));
        assertEquals("200", retried.path("code").asText(),
                "a response-lost retry is a no-op, never A0400/5xx: " + retried);
        JsonNode retriedItem = retried.path("data");
        assertEquals(captureId, retriedItem.path("id").asInt(-1),
                "the retry returns the original pool row");
        assertEquals(url, retriedItem.path("url").asText(), "the retry does not create a second URL");
        assertEquals("usrpt-rec-first.webm", retriedItem.path("fileName").asText(),
                "the original row is authoritative");

        Integer rows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_capture_file WHERE order_id = ? AND upload_id = ?",
                Integer.class, orderId, uploadId);
        assertEquals(Integer.valueOf(1), rows, "upload_id deduplicates exactly one row");
    }

    @Test
    void uploadRefusesNonPngJpgExtensionsAndEmptyFiles() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        Integer before = poolCount(orderId);

        Path gif = writeTemp("usrpt-cap.gif", content(64, (byte) 1));
        JsonNode refused = parse(postCapture(gif, orderId, operatorAToken()));
        assertEquals("A0400", refused.path("code").asText(),
                "an extension outside png/jpg/jpeg/webm must be rejected: " + refused);
        assertTrue(refused.path("msg").asText().contains("png/jpg"),
                "the refusal names the accepted set: " + refused);

        Path empty = writeTemp("usrpt-empty.png", new byte[0]);
        JsonNode emptyRefused = parse(postCapture(empty, orderId, operatorAToken()));
        assertEquals("A0400", emptyRefused.path("code").asText(),
                "an empty file must be rejected: " + emptyRefused);

        assertEquals(before, poolCount(orderId),
                "the rejected uploads must persist NOTHING");
    }

    @Test
    void uploadRefusesAMissingOrder() throws Exception {
        Path frame = writeTemp("usrpt-orphan.png", content(64, (byte) 2));

        JsonNode refused = parse(postCapture(frame, 2100000000, operatorAToken()));
        assertEquals("A0400", refused.path("code").asText(),
                "a capture for a missing order refuses: " + refused);
        assertTrue(refused.path("msg").asText().contains("检查单不存在"),
                "the refusal names the missing order: " + refused);
    }

    @Test
    void stagingVerbsLeaveNoOperationRow() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());

        Path frame = writeTemp("usrpt-nooplog.png", content(64, (byte) 7));
        JsonNode uploaded = parse(postCapture(frame, orderId, operatorAToken()));
        assertEquals("200", uploaded.path("code").asText(), "the capture lands");
        int captureId = uploaded.path("data").path("id").asInt(-1);
        assertTrue(captureId > 0, "the pool row landed");

        JsonNode deleted = parse(exchangeJson(HttpMethod.DELETE,
                CAPTURES_URL + "/" + captureId, null, operatorAToken()));
        // the house void-delete envelope: code 204 / data null for a void delete
        assertEquals("204", deleted.path("code").asText(), "the pool row deletes");

        Integer stamped = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_order_operation_log WHERE order_id = ? "
                        + "AND action IN ('CAPTURE', 'DELETE_CAPTURE')", Integer.class, orderId);
        assertEquals(0, stamped.intValue(),
                "采集影像不记录操作记录 (user ruling 2026-12-29): the staging pool stays "
                        + "out of the operation timeline");
    }

    // ------------------------------- 3.1 the 免锁旁路 (staging bypasses the report lock)

    @Test
    void stagingBypassesTheReportLock() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        JsonNode enterA = parse(exchangeJson(HttpMethod.POST,
                REPORTS_URL + "/" + orderId + "/enter", null, operatorAToken()));
        assertEquals("200", enterA.path("code").asText(), "operator A holds the lock");

        // operator C - NOT the lock owner - uploads while A's lock is held: the pool
        // accepts (no lock check), the order token and the lock pair stay untouched
        Path frame = writeTemp("usrpt-bypass.png", content(128, (byte) 5));
        JsonNode uploaded = parse(postCapture(frame, orderId, operatorCToken()));
        assertEquals("200", uploaded.path("code").asText(),
                "the 免锁旁路: a capture upload succeeds while ANOTHER operator holds "
                        + "the report lock: " + uploaded);
        int captureId = uploaded.path("data").path("id").asInt(-1);
        assertTrue(captureId > 0, "the pool row landed");
        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT create_by FROM exam_capture_file WHERE id = ?", captureId);
        assertEquals(runUserIdC().intValue(), ((Number) row.get("create_by")).intValue(),
                "the pool row carries operator C as its creator (the audit fill)");

        // C also lists the pool (the pre-capture path works from the queue)
        JsonNode listed = parse(exchangeJson(HttpMethod.GET,
                CAPTURES_URL + "?orderId=" + orderId, null, operatorCToken()));
        assertEquals("200", listed.path("code").asText(), "the pool lists lock-free");
        assertEquals(1, listed.path("data").size(), "the staged frame is listed");

        // no token change, no lock touch
        Map<String, Object> order = jdbcTemplate.queryForMap(
                "SELECT status FROM exam_order WHERE id = ?", orderId);
        assertEquals("IN_DIAGNOSIS", order.get("status"),
                "the order token is unchanged by the bypass write");
        Integer lockOwner = jdbcTemplate.queryForObject(
                "SELECT lock_owner_uid FROM exam_report_document WHERE order_id = ?",
                Integer.class, orderId);
        assertEquals(runUserId().intValue(), lockOwner.intValue(),
                "the lock stays with operator A");
    }

    // ------------------------------------------------------- 3.1 list (per order)

    @Test
    void poolListReturnsOnlyThatOrdersPoolInCreationOrder() throws Exception {
        int orderId1 = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        int orderId2 = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null,
                stamp() + 1);
        int c1 = uploadAndGetId(orderId1, "usrpt-a.png");
        int c2 = uploadAndGetId(orderId1, "usrpt-b.png");
        int c3 = uploadAndGetId(orderId2, "usrpt-c.png");

        JsonNode listed = parse(exchangeJson(HttpMethod.GET,
                CAPTURES_URL + "?orderId=" + orderId1, null, operatorAToken()));
        assertEquals("200", listed.path("code").asText(), "the per-order list succeeds");
        assertEquals(2, listed.path("data").size(), "only order1's pool rows list");
        assertEquals(c1, listed.path("data").path(0).path("id").asInt(-1),
                "creation order (id ascending)");
        assertEquals(c2, listed.path("data").path(1).path("id").asInt(-1),
                "creation order (id ascending)");

        JsonNode other = parse(exchangeJson(HttpMethod.GET,
                CAPTURES_URL + "?orderId=" + orderId2, null, operatorAToken()));
        assertEquals(1, other.path("data").size(), "order2 sees only its own row");
        assertEquals(c3, other.path("data").path(0).path("id").asInt(-1),
                "the other order's row");
    }

    // ---------------------------------------------------- 3.3 delete (pool side)

    @Test
    void deleteRemovesThePoolRow() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        int captureId = uploadAndGetId(orderId, "usrpt-del.png");

        JsonNode deleted = parse(exchangeJson(HttpMethod.DELETE,
                CAPTURES_URL + "/" + captureId, null, operatorAToken()));
        // the house void-delete envelope (SearchFilterController shape): the
        // GlobalResponseAdvice answers code 204 / data null for a void delete
        assertEquals("204", deleted.path("code").asText(), "the delete succeeds");
        Integer rows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_capture_file WHERE id = ?", Integer.class,
                captureId);
        assertEquals(Integer.valueOf(0), rows, "the pool row is HARD deleted");
    }

    @Test
    void poolDeleteCascadesPastedImagesAndRenumbersWithoutGaps() throws Exception {
        // spec Scenario "Deleting a pasted staging file cascades": the pasted image is
        // removed too and the remaining images renumber without gaps - performed WHILE
        // the report lock is held (the cascade rides the 免锁 pool delete)
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/enter", null,
                operatorAToken()));
        int c1 = uploadAndGetId(orderId, "usrpt-r1.png");
        int c2 = uploadAndGetId(orderId, "usrpt-r2.png");
        int c3 = uploadAndGetId(orderId, "usrpt-r3.png");
        pasteCapture(orderId, c1);
        pasteCapture(orderId, c2);
        pasteCapture(orderId, c3);

        JsonNode deleted = parse(exchangeJson(HttpMethod.DELETE,
                CAPTURES_URL + "/" + c2, null, operatorAToken()));
        assertEquals("204", deleted.path("code").asText(),
                "the pool delete succeeds under the held lock (免锁旁路): " + deleted);

        // the capture row and its pasted image are both gone
        Integer captureRows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_capture_file WHERE id = ?", Integer.class, c2);
        assertEquals(Integer.valueOf(0), captureRows, "the pool row is gone");
        List<Map<String, Object>> images = jdbcTemplate.queryForList(
                "SELECT capture_file_id, number_no FROM exam_report_image"
                        + " WHERE report_id = (SELECT id FROM exam_report_document WHERE order_id = ?)"
                        + " ORDER BY number_no", orderId);
        assertEquals(2, images.size(), "the cascade removed the pasted image");
        assertEquals(c1, ((Number) images.get(0).get("capture_file_id")).intValue(),
                "the first surviving image");
        assertEquals(1, ((Number) images.get(0).get("number_no")).intValue(),
                "the renumber has NO gaps (1..N)");
        assertEquals(c3, ((Number) images.get(1).get("capture_file_id")).intValue(),
                "the second surviving image");
        assertEquals(2, ((Number) images.get(1).get("number_no")).intValue(),
                "the renumber has NO gaps (1..N)");

        // the read endpoint mirrors the compacted set
        JsonNode read = parse(exchangeJson(HttpMethod.GET,
                REPORTS_URL + "/" + orderId, null, operatorAToken()));
        assertEquals("200", read.path("code").asText(), "the instance read succeeds");
        JsonNode viewImages = read.path("data").path("images");
        assertEquals(2, viewImages.size(), "the paste list lost the cascaded image");
        assertEquals(1, viewImages.path(0).path("numberNo").asInt(-1),
                "numberNo ascending, no gaps");
        assertEquals(2, viewImages.path(1).path("numberNo").asInt(-1),
                "numberNo ascending, no gaps");
    }

    // --------------------- 3.1 spec Scenario: staging files survive abandon/re-enter

    @Test
    void stagingFilesSurviveAbandonAndReEnter() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        int captureId = uploadAndGetId(orderId, "usrpt-keep.png");

        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/enter", null,
                operatorAToken()));
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/abandon", null,
                operatorAToken()));

        // the pool still lists the file after abandon (and re-enter surfaces it)
        JsonNode listed = parse(exchangeJson(HttpMethod.GET,
                CAPTURES_URL + "?orderId=" + orderId, null, operatorAToken()));
        assertEquals(1, listed.path("data").size(),
                "the staging pool survives abandon");
        assertEquals(captureId, listed.path("data").path(0).path("id").asInt(-1),
                "the same pool row");

        JsonNode reEntered = parse(exchangeJson(HttpMethod.POST,
                REPORTS_URL + "/" + orderId + "/enter", null, operatorAToken()));
        assertEquals("200", reEntered.path("code").asText(), "the re-enter succeeds");
        JsonNode captures = reEntered.path("data").path("instances").path(0).path("captures");
        assertEquals(1, captures.size(), "the re-entered instance surfaces the pool");
        assertEquals(captureId, captures.path(0).path("id").asInt(-1),
                "the staged file is available for pasting");
    }

    // --------------------------------------------------- perm gates (endo:report:capture)

    @Test
    void captureActionsPermsGateThePool() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        int captureId = EndoReportFixtures.seedCaptureFile(jdbcTemplate, orderId, stamp());

        Path frame = writeTemp("usrpt-perm.png", content(64, (byte) 4));
        JsonNode tokenless = parse(postCapture(frame, orderId, null));
        assertEquals("203", tokenless.path("code").asText(),
                "a tokenless upload answers the entry point's 203: " + tokenless);
        JsonNode deniedUpload = parse(postCapture(frame, orderId, noPermToken()));
        assertEquals("A0301", deniedUpload.path("code").asText(),
                "an authenticated perm-less upload is denied A0301: " + deniedUpload);
        JsonNode deniedList = parse(exchangeJson(HttpMethod.GET,
                CAPTURES_URL + "?orderId=" + orderId, null, noPermToken()));
        assertEquals("A0301", deniedList.path("code").asText(),
                "the pool list is gated endo:report:capture: " + deniedList);
        JsonNode deniedDelete = parse(exchangeJson(HttpMethod.DELETE,
                CAPTURES_URL + "/" + captureId, null, noPermToken()));
        assertEquals("A0301", deniedDelete.path("code").asText(),
                "the pool delete is gated endo:report:capture: " + deniedDelete);

        Integer rows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_capture_file WHERE order_id = ?", Integer.class,
                orderId);
        assertEquals(Integer.valueOf(1), rows,
                "the denied writes touched nothing (only the fixture row remains)");
    }

    // ------------------------------------------------------------------ operators

    /** Token carrying the pool + lifecycle-enter family for operator A (the base run
     *  identity - the cascade/bypass tests enter the report first). */
    private String operatorAToken() {
        return mintToken("endo:report:enter", "endo:report:capture", "endo:report:paste");
    }

    /**
     * Token for operator C (the suite's second run-scoped identity): minted for C's uid
     * and account carrying endo:report:capture (C passes the perm gate so the bypass
     * proof is about the LOCK, never the perm).
     */
    private String operatorCToken() {
        return mintFor(runUserIdC(), RUN_ACCOUNT_C, "endo:report:capture");
    }

    private Long runUserIdC() {
        runUserIdC = EndoReportFixtures.ensureOperatorClone(jdbcTemplate, RUN_ACCOUNT_C);
        return runUserIdC;
    }

    private String mintFor(Long uid, String account, String... permissions) {
        if (org.springframework.web.context.request.RequestContextHolder.getRequestAttributes()
                == null) {
            org.springframework.mock.web.MockHttpServletRequest mockRequest =
                    new org.springframework.mock.web.MockHttpServletRequest();
            mockRequest.addHeader("User-Agent", "endo-report-capture-tests/1.0");
            mockRequest.setRemoteAddr("127.0.0.1");
            org.springframework.web.context.request.RequestContextHolder.setRequestAttributes(
                    new org.springframework.web.context.request.ServletRequestAttributes(
                            mockRequest));
        }
        UserEntry entry = new UserEntry();
        entry.setOid(RUN_OID);
        UserSign sign = new UserSign();
        sign.setUid(uid.intValue());
        sign.setAccount(account);
        sign.setName("it-us3c run fixture");
        sign.setEnable(1);
        sign.setEntry(entry);
        Set<String> perms = new LinkedHashSet<>();
        for (String permission : permissions) {
            perms.add(permission);
        }
        UserLogin login = new UserLogin(uid.intValue(), sign, perms);
        return tokenService.createToken(login);
    }

    // ------------------------------------------------------------------- helpers

    private Integer poolCount(int orderId) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_capture_file WHERE order_id = ?", Integer.class,
                orderId);
    }

    private int uploadAndGetId(int orderId, String fileName) throws Exception {
        Path frame = writeTemp(fileName, content(64, (byte) 6));
        JsonNode response = parse(postCapture(frame, orderId, operatorAToken()));
        assertEquals("200", response.path("code").asText(),
                "the fixture upload must succeed: " + response);
        return response.path("data").path("id").asInt(-1);
    }

    private void pasteCapture(int orderId, int captureFileId) throws Exception {
        JsonNode response = parse(exchangeJson(HttpMethod.POST,
                REPORTS_URL + "/" + orderId + "/images",
                "{\"captureFileId\":" + captureFileId + "}", operatorAToken()));
        assertEquals("200", response.path("code").asText(),
                "the fixture paste must succeed: " + response);
    }

    private ResponseEntity<String> postCapture(Path file, Integer orderId, String token) {
        return postCapture(file, orderId, token, null);
    }

    private ResponseEntity<String> postCapture(Path file, Integer orderId, String token,
            String uploadId) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);
        if (token != null) {
            headers.set("Authorization", "Bearer " + token);
        }
        org.springframework.util.LinkedMultiValueMap<String, Object> body =
                new org.springframework.util.LinkedMultiValueMap<>();
        body.add("file", new FileSystemResource(file));
        if (orderId != null) {
            body.add("orderId", orderId);
        }
        if (uploadId != null) {
            body.add("uploadId", uploadId);
        }
        return restTemplate.exchange(CAPTURES_URL, HttpMethod.POST,
                new HttpEntity<>(body, headers), String.class);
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

    private static byte[] content(int size, byte fill) {
        byte[] bytes = new byte[size];
        java.util.Arrays.fill(bytes, fill);
        return bytes;
    }

    private Path writeTemp(String fileName, byte[] bytes) throws Exception {
        Path target = Path.of(uploadHome).getParent().resolve("usrpt-upload-files")
                .resolve(fileName);
        Files.createDirectories(target.getParent());
        Files.write(target, bytes);
        return target;
    }

    private long stamp() {
        return System.currentTimeMillis();
    }
}
