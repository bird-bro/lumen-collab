package org.birdbro.lumen.endo.report;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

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

import org.birdbro.common.core.pojo.user.UserEntry;
import org.birdbro.common.core.pojo.user.UserLogin;
import org.birdbro.common.core.pojo.user.UserSign;

import org.birdbro.lumen.endo.EndoApiTestBase;
import org.birdbro.lumen.endo.EndoTestEnv;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The report image surface + the instance read proof (endo-report-workflow-sev batch 3,
 * tasks 3.1b/3.2/3.3/3.4; specs/exam-report "Report Image Paste and Ordering" - the
 * three WHEN/THEN scenarios ARE the acceptance gate), REAL HTTP through the real
 * security chain: pasting from the staging pool is IDEMPOTENT per (staging-file,
 * report) pair (the duplicate paste is a no-op returning the existing image - the pair
 * index is the backstop), unpinning removes ONLY the image row while the pool file
 * survives, the pool delete cascades (pinned in the capture suite), and the drag
 * reorder persists the submitted sequence as ONE batch (1..N, hole-free). The
 * 3.1b instance read ({@code GET /api/v1/endo/reports/{orderId}}) surfaces content +
 * paste list (numberNo ascending) + pool with NO lock side effects, readable at ANY
 * status.
 *
 * <p><b>Write-stage judgment (recorded in the batch report):</b> paste/unpin/reorder
 * mutate the report's formal set, so they ride the SAME owner+stage predicate as the
 * lifecycle writes (batch 2's predicate family) - a foreign operator or a report
 * outside IN_DIAGNOSIS (e.g. signed) refuses with the lock-conflict shape; the pool
 * delete cascade stays lock-free (the 免锁旁路).</p>
 *
 * <p><b>Two operator contexts</b> (the brief's hard rule): operator A is the run
 * identity from {@code EndoApiTestBase}; operator D is a SECOND run-scoped clone
 * ({@code itus3d_} family) minted and swept by this suite - the refusals under test
 * must be LOCK conflicts, never perm denials.</p>
 *
 * <p>Fixtures hard-DELETE on the {@code ENDRPT-} family (never the registration suites'
 * {@code ENDO3-} keys - the two suites share the long-lived database).</p>
 *
 * @author birdbro
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class EndoReportImageApiTests extends EndoApiTestBase {

    private static final String REPORTS_URL = "/api/v1/endo/reports";

    /** The drafted document (the 3.1b read's content round-trip yardstick). */
    private static final String DRAFT_JSON = "{"
            + "\"version\":1,"
            + "\"sections\":[{\"name\":\"心脏\",\"measures\":["
            + "{\"code\":\"AO\",\"label\":\"主动脉根部内径\",\"unit\":\"mm\","
            + "\"normal\":{\"kind\":\"range\",\"min\":19,\"max\":40},\"value\":\"34.5\"}]}],"
            + "\"findingsText\":\"ENDRPT batch3 所见文本\","
            + "\"impression\":\"ENDRPT batch3 意见\"}";

    /**
     * Operator D's run-scoped identity: the {@code itus3d_} family (distinct from the
     * base's {@code itus3_} and the siblings' {@code itus3b_}/{@code itus3c_} families).
     */
    private static final String RUN_ACCOUNT_D = "itus3d_" + System.currentTimeMillis();

    /** Id of operator D's user row; ensured lazily at first token use. */
    private volatile Long runUserIdD;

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
        EndoReportFixtures.sweepOperator(jdbcTemplate, RUN_ACCOUNT_D);
    }

    // ------------------------------------------------ 3.2 paste (idempotent per file)

    @Test
    void pasteIsIdempotentPerStagingFile() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        int captureId = EndoReportFixtures.seedCaptureFile(jdbcTemplate, orderId, stamp());
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/enter", null,
                operatorAToken()));

        JsonNode first = parse(postJson(REPORTS_URL + "/" + orderId + "/images",
                "{\"captureFileId\":" + captureId + "}", operatorAToken()));
        assertEquals("200", first.path("code").asText(), "the first paste succeeds");
        JsonNode firstImage = first.path("data").path("images").path(0);
        int imageId = firstImage.path("id").asInt(-1);
        assertTrue(imageId > 0, "the pasted image id rides the response");
        assertEquals(1, firstImage.path("numberNo").asInt(-1),
                "the first paste takes numberNo 1");
        assertEquals(captureId, firstImage.path("captureFileId").asInt(-1),
                "the paste pairs the staged file");

        // the duplicate paste is a NO-OP returning the existing image - never a 4xx
        JsonNode second = parse(postJson(REPORTS_URL + "/" + orderId + "/images",
                "{\"captureFileId\":" + captureId + "}", operatorAToken()));
        assertEquals("200", second.path("code").asText(),
                "the duplicate paste answers 200 (no-op, non-4xx): " + second);
        assertEquals(1, second.path("data").path("images").size(),
                "no duplicate row - still one image");
        assertEquals(imageId, second.path("data").path("images").path(0).path("id").asInt(-1),
                "the EXISTING image row is returned");
        assertEquals(1, second.path("data").path("images").path(0).path("numberNo").asInt(-1),
                "the sequence is untouched by the no-op");

        Integer rows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_report_image WHERE report_id = (SELECT id FROM"
                        + " exam_report_document WHERE order_id = ?) AND capture_file_id = ?",
                Integer.class, orderId, captureId);
        assertEquals(Integer.valueOf(1), rows, "exactly one live row (the pair holds)");
    }

    @Test
    void pasteRefusesAVideoCapture() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        int videoCaptureId = EndoReportFixtures.seedVideoCaptureFile(jdbcTemplate, orderId, stamp());
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/enter", null,
                operatorAToken()));

        JsonNode refused = parse(postJson(REPORTS_URL + "/" + orderId + "/images",
                "{\"captureFileId\":" + videoCaptureId + "}", operatorAToken()));
        assertEquals("A0400", refused.path("code").asText(),
                "a video staging file cannot enter the formal image set: " + refused);
        assertTrue(refused.path("msg").asText().contains("视频不参与报告贴图"),
                "the refusal names the video boundary: " + refused);

        Integer rows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_report_image WHERE capture_file_id = ?",
                Integer.class, videoCaptureId);
        assertEquals(Integer.valueOf(0), rows, "the refused paste persisted NOTHING");
    }

    @Test
    void pasteRechecksTheGuardAfterTheSerializationRowLockHardens() throws Exception {
        // the check-then-act pin (image review Important#1): the owner+stage guard must
        // read AFTER the FOR UPDATE serialization point - a paste in flight across a
        // concurrent same-owner submit passes on the stale IN_DIAGNOSIS state and would
        // mutate a signed report's paste set; the post-lock re-read refuses instead
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        int captureId = EndoReportFixtures.seedCaptureFile(jdbcTemplate, orderId, stamp());
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/enter", null,
                operatorAToken()));

        // hold the exam_report_document row lock UNCOMMITTED on a private connection, so the paste
        // blocks inside the serialization FOR UPDATE until the flip commits
        java.sql.Connection holder = openTestServerConnection();
        java.util.concurrent.ExecutorService pool =
                java.util.concurrent.Executors.newSingleThreadExecutor();
        try {
            holder.setAutoCommit(false);
            holder.createStatement().executeUpdate(
                    "UPDATE exam_report_document SET lock_owner_uid = lock_owner_uid WHERE order_id = "
                            + orderId);
            java.util.concurrent.Future<ResponseEntity<String>> pending = pool.submit(
                    () -> postJson(REPORTS_URL + "/" + orderId + "/images",
                            "{\"captureFileId\":" + captureId + "}", operatorAToken()));
            awaitBlockedPaste();

            // the concurrent same-owner submit completes the report while the paste
            // waits inside the FOR UPDATE
            holder.createStatement().executeUpdate(
                    "UPDATE exam_report_document SET status = 'COMPLETED' WHERE order_id = "
                            + orderId);
            holder.createStatement().executeUpdate(
                    "UPDATE exam_order SET status = 'COMPLETED' WHERE id = " + orderId);
            holder.commit();

            // the lock proceeds, the guard RE-READS after it and refuses the signed
            // report - the whole paste (nothing persisted) rolls back with the refusal
            ResponseEntity<String> entity = pending.get(30,
                    java.util.concurrent.TimeUnit.SECONDS);
            JsonNode refused = parse(entity);
            assertEquals("A0440", refused.path("code").asText(),
                    "the in-flight paste refuses on the post-lock re-read (never a 200 "
                            + "mutation of a signed report): " + refused);
            assertTrue(refused.path("msg").asText().contains("不在诊断中"),
                    "the refusal names the wrong stage: " + refused);
            Integer rows = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM exam_report_image WHERE report_id ="
                        + " (SELECT id FROM exam_report_document WHERE order_id = ?)", Integer.class,
                orderId);
            assertEquals(Integer.valueOf(0), rows, "nothing was pasted");
            String status = jdbcTemplate.queryForObject(
                    "SELECT status FROM exam_report_document WHERE order_id = ?", String.class,
                    orderId);
            assertEquals("COMPLETED", status, "the concurrent completion is untouched");
        } finally {
            pool.shutdownNow();
            holder.close();
        }
    }

    @Test
    void twinPastesStayNoOpThroughTheSerializationRowLock() throws Exception {
        // the race-safety pin (image review Important#2): the FOR UPDATE row lock
        // serializes twin pastes - BOTH answer 200 (never a 4xx/5xx from a unique
        // violation) and the pair index sees exactly ONE row
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/enter", null,
                operatorAToken()));

        for (int round = 0; round < 5; round++) {
            // a fresh staged file per round so each round races a real first paste
            int captureN = EndoReportFixtures.seedCaptureFile(jdbcTemplate, orderId,
                    stamp() + round + 10);
            java.util.concurrent.ExecutorService pool =
                    java.util.concurrent.Executors.newFixedThreadPool(2);
            try {
                java.util.concurrent.Callable<ResponseEntity<String>> twinPaste =
                        () -> postJson(REPORTS_URL + "/" + orderId + "/images",
                                "{\"captureFileId\":" + captureN + "}", operatorAToken());
                java.util.concurrent.Future<ResponseEntity<String>> first =
                        pool.submit(twinPaste);
                java.util.concurrent.Future<ResponseEntity<String>> second =
                        pool.submit(twinPaste);
                JsonNode left = parse(first.get(30, java.util.concurrent.TimeUnit.SECONDS));
                JsonNode right = parse(second.get(30,
                        java.util.concurrent.TimeUnit.SECONDS));
                assertEquals("200", left.path("code").asText(),
                        "twin paste ONE stays a no-op 200 (round " + round + "): " + left);
                assertEquals("200", right.path("code").asText(),
                        "twin paste TWO stays a no-op 200 (round " + round + "): "
                                + right);
                Integer rows = jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM exam_report_image WHERE report_id = (SELECT id"
                                + " FROM exam_report_document WHERE order_id = ?) AND capture_file_id = ?",
                        Integer.class, orderId, captureN);
                assertEquals(Integer.valueOf(1), rows,
                        "exactly one row survives the twin race (round " + round + ")");
            } finally {
                pool.shutdownNow();
            }
        }
    }

    @Test
    void pasteAppendsSequentialNumbersAndReadsNumberNoAscending() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        int c1 = EndoReportFixtures.seedCaptureFile(jdbcTemplate, orderId, stamp());
        int c2 = EndoReportFixtures.seedCaptureFile(jdbcTemplate, orderId, stamp() + 1);
        int c3 = EndoReportFixtures.seedCaptureFile(jdbcTemplate, orderId, stamp() + 2);
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/enter", null,
                operatorAToken()));

        JsonNode first = parse(postJson(REPORTS_URL + "/" + orderId + "/images",
                "{\"captureFileId\":" + c2 + "}", operatorAToken()));
        assertEquals(1, first.path("data").path("images").path(0).path("numberNo").asInt(),
                "the first paste appends 1");
        JsonNode second = parse(postJson(REPORTS_URL + "/" + orderId + "/images",
                "{\"captureFileId\":" + c1 + "}", operatorAToken()));
        assertEquals(2, second.path("data").path("images").size(), "the second landed");
        JsonNode third = parse(postJson(REPORTS_URL + "/" + orderId + "/images",
                "{\"captureFileId\":" + c3 + "}", operatorAToken()));
        assertEquals(3, third.path("data").path("images").size(), "the third landed");

        // the read endpoint sorts numberNo ASCENDING (ruling #5 - the one data source)
        JsonNode read = parse(exchangeJson(HttpMethod.GET,
                REPORTS_URL + "/" + orderId, null, operatorAToken()));
        JsonNode images = read.path("data").path("images");
        assertEquals(3, images.size(), "all three pasted images");
        assertEquals(c2, images.path(0).path("captureFileId").asInt(-1),
                "numberNo 1 = the first pasted file (ascending despite paste order)");
        assertEquals(1, images.path(0).path("numberNo").asInt(-1), "numberNo 1");
        assertEquals(c1, images.path(1).path("captureFileId").asInt(-1), "numberNo 2 pair");
        assertEquals(2, images.path(1).path("numberNo").asInt(-1), "numberNo 2");
        assertEquals(c3, images.path(2).path("captureFileId").asInt(-1), "numberNo 3 pair");
        assertEquals(3, images.path(2).path("numberNo").asInt(-1), "numberNo 3");
    }

    @Test
    void pasteRefusesWithoutAReportInstance() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        int captureId = EndoReportFixtures.seedCaptureFile(jdbcTemplate, orderId, stamp());

        JsonNode refused = parse(postJson(REPORTS_URL + "/" + orderId + "/images",
                "{\"captureFileId\":" + captureId + "}", operatorAToken()));
        assertEquals("A0440", refused.path("code").asText(),
                "pasting into a never-entered order refuses: " + refused);
        assertTrue(refused.path("msg").asText().contains("请先进入报告页"),
                "the refusal points at the enter-first flow: " + refused);
        Integer rows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_report_image WHERE report_id ="
                        + " (SELECT id FROM exam_report_document WHERE order_id = ?)", Integer.class,
                orderId);
        assertEquals(Integer.valueOf(0), rows, "nothing was pasted");
    }

    @Test
    void pasteRefusesAForeignOwnerWithTheLockConflictShape() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        int captureId = EndoReportFixtures.seedCaptureFile(jdbcTemplate, orderId, stamp());
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/enter", null,
                operatorAToken()));

        JsonNode refused = parse(postJson(REPORTS_URL + "/" + orderId + "/images",
                "{\"captureFileId\":" + captureId + "}", operatorDToken()));
        assertEquals("A0440", refused.path("code").asText(),
                "the non-owner paste refuses with the lock-conflict shape (同 2.2): "
                        + refused);
        assertTrue(refused.path("msg").asText().contains(String.valueOf(runUserId().intValue())),
                "the refusal names the lock owner: " + refused);
        Integer rows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_report_image WHERE report_id ="
                        + " (SELECT id FROM exam_report_document WHERE order_id = ?)", Integer.class,
                orderId);
        assertEquals(Integer.valueOf(0), rows, "the refused paste persisted NOTHING");
    }

    @Test
    void pasteRefusesOutsideTheDiagnosisStage() throws Exception {
        // the stage pin: a REGISTERED (abandoned, free-locked) report takes no paste -
        // the writing surface is enter-first
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        int captureId = EndoReportFixtures.seedCaptureFile(jdbcTemplate, orderId, stamp());
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/enter", null,
                operatorAToken()));
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/abandon", null,
                operatorAToken()));

        JsonNode refused = parse(postJson(REPORTS_URL + "/" + orderId + "/images",
                "{\"captureFileId\":" + captureId + "}", operatorAToken()));
        assertEquals("A0440", refused.path("code").asText(),
                "the stage-pinned paste refuses after abandon: " + refused);
        assertTrue(refused.path("msg").asText().contains("不在诊断中"),
                "the refusal names the wrong stage: " + refused);
        Integer rows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_report_image WHERE report_id ="
                        + " (SELECT id FROM exam_report_document WHERE order_id = ?)", Integer.class,
                orderId);
        assertEquals(Integer.valueOf(0), rows, "nothing was pasted");
    }

    @Test
    void pasteRefusesUnknownOrForeignCaptures() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        int otherOrderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null,
                stamp() + 1);
        int foreignCaptureId = EndoReportFixtures.seedCaptureFile(jdbcTemplate, otherOrderId,
                stamp() + 2);
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/enter", null,
                operatorAToken()));

        JsonNode unknown = parse(postJson(REPORTS_URL + "/" + orderId + "/images",
                "{\"captureFileId\":2100000000}", operatorAToken()));
        assertEquals("A0400", unknown.path("code").asText(),
                "an unknown staged file refuses: " + unknown);
        assertTrue(unknown.path("msg").asText().contains("采图不存在"),
                "the refusal names the missing capture: " + unknown);

        JsonNode foreign = parse(postJson(REPORTS_URL + "/" + orderId + "/images",
                "{\"captureFileId\":" + foreignCaptureId + "}", operatorAToken()));
        assertEquals("A0400", foreign.path("code").asText(),
                "another order's staged file refuses (cross-order guard): " + foreign);
        assertTrue(foreign.path("msg").asText().contains("不属于该检查单"),
                "the refusal names the cross-order mismatch: " + foreign);
        Integer rows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_report_image WHERE report_id ="
                        + " (SELECT id FROM exam_report_document WHERE order_id = ?)", Integer.class,
                orderId);
        assertEquals(Integer.valueOf(0), rows, "neither refusal persisted a row");
    }

    // ------------------------------------- 3.3 unpin (image row only; pool file kept)

    @Test
    void unpinRemovesOnlyTheImageRowAndKeepsThePoolFile() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        int captureId = EndoReportFixtures.seedCaptureFile(jdbcTemplate, orderId, stamp());
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/enter", null,
                operatorAToken()));
        JsonNode pasted = parse(postJson(REPORTS_URL + "/" + orderId + "/images",
                "{\"captureFileId\":" + captureId + "}", operatorAToken()));
        int imageId = pasted.path("data").path("images").path(0).path("id").asInt(-1);

        JsonNode unpinned = parse(exchangeJson(HttpMethod.DELETE,
                REPORTS_URL + "/" + orderId + "/images/" + imageId, null,
                operatorAToken()));
        assertEquals("200", unpinned.path("code").asText(), "the unpin succeeds");

        // the image row is HARD gone; the pool file survives
        Integer imageRows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_report_image WHERE id = ?", Integer.class, imageId);
        assertEquals(Integer.valueOf(0), imageRows, "the image row is hard deleted");
        Integer captureRows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_capture_file WHERE id = ?", Integer.class,
                captureId);
        assertEquals(Integer.valueOf(1), captureRows,
                "the pool file is NOT deleted by the unpin");
        JsonNode pool = parse(exchangeJson(HttpMethod.GET,
                "/api/v1/endo/captures?orderId=" + orderId, null, operatorAToken()));
        assertEquals(1, pool.path("data").size(),
                "the pool list still carries the staged file");
    }

    @Test
    void unpinRenumbersRemainingImagesWithoutGaps() throws Exception {
        // the 补洞 pin: the remaining images renumber 1..N without gaps
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        int c1 = EndoReportFixtures.seedCaptureFile(jdbcTemplate, orderId, stamp());
        int c2 = EndoReportFixtures.seedCaptureFile(jdbcTemplate, orderId, stamp() + 1);
        int c3 = EndoReportFixtures.seedCaptureFile(jdbcTemplate, orderId, stamp() + 2);
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/enter", null,
                operatorAToken()));
        int i1 = pasteAndGetImageId(orderId, c1);
        int i2 = pasteAndGetImageId(orderId, c2);
        int i3 = pasteAndGetImageId(orderId, c3);

        JsonNode unpinned = parse(exchangeJson(HttpMethod.DELETE,
                REPORTS_URL + "/" + orderId + "/images/" + i2, null, operatorAToken()));
        assertEquals("200", unpinned.path("code").asText(), "the middle unpin succeeds");

        Map<Integer, Integer> numbersById = jdbcTemplate.query(
                "SELECT id, number_no FROM exam_report_image WHERE report_id ="
                        + " (SELECT id FROM exam_report_document WHERE order_id = ?)",
                rs -> {
                    Map<Integer, Integer> map = new java.util.HashMap<>();
                    while (rs.next()) {
                        map.put(rs.getInt("id"), rs.getInt("number_no"));
                    }
                    return map;
                }, orderId);
        assertEquals(java.util.Map.of(i1, 1, i3, 2), numbersById,
                "the survivors renumber 1..N with NO gaps in creation order");
    }

    @Test
    void unpinRefusesUnknownForeignOrWrongReportImages() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        int otherOrderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null,
                stamp() + 1);
        int otherCaptureId = EndoReportFixtures.seedCaptureFile(jdbcTemplate, otherOrderId,
                stamp() + 2);
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/enter", null,
                operatorAToken()));
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + otherOrderId + "/enter",
                null, operatorAToken()));
        int i1 = pasteAndGetImageId(orderId,
                EndoReportFixtures.seedCaptureFile(jdbcTemplate, orderId, stamp() + 3));
        int foreignImageId = pasteAndGetImageId(otherOrderId, otherCaptureId);

        JsonNode unknown = parse(exchangeJson(HttpMethod.DELETE,
                REPORTS_URL + "/" + orderId + "/images/2100000000", null,
                operatorAToken()));
        assertEquals("A0400", unknown.path("code").asText(),
                "an unknown image id refuses: " + unknown);
        assertTrue(unknown.path("msg").asText().contains("贴图不存在"),
                "the refusal names the missing image: " + unknown);

        JsonNode foreign = parse(exchangeJson(HttpMethod.DELETE,
                REPORTS_URL + "/" + orderId + "/images/" + foreignImageId, null,
                operatorAToken()));
        assertEquals("A0400", foreign.path("code").asText(),
                "another report's image id refuses through THIS report's url: " + foreign);

        Integer rows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_report_image WHERE report_id ="
                        + " (SELECT id FROM exam_report_document WHERE order_id = ?)", Integer.class,
                orderId);
        assertEquals(Integer.valueOf(1), rows,
                "neither refusal removed a row (both images survive)");
        Integer i1No = jdbcTemplate.queryForObject(
                "SELECT number_no FROM exam_report_image WHERE id = ?", Integer.class, i1);
        assertEquals(Integer.valueOf(1), i1No, "order1's numbering is untouched");
    }

    @Test
    void unpinRefusesAForeignOwner() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        int captureId = EndoReportFixtures.seedCaptureFile(jdbcTemplate, orderId, stamp());
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/enter", null,
                operatorAToken()));
        int imageId = pasteAndGetImageId(orderId, captureId);

        JsonNode refused = parse(exchangeJson(HttpMethod.DELETE,
                REPORTS_URL + "/" + orderId + "/images/" + imageId, null,
                operatorDToken()));
        assertEquals("A0440", refused.path("code").asText(),
                "the non-owner unpin refuses with the lock-conflict shape: " + refused);
        assertTrue(refused.path("msg").asText().contains(String.valueOf(runUserId().intValue())),
                "the refusal names the lock owner: " + refused);
        Integer rows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_report_image WHERE id = ?", Integer.class, imageId);
        assertEquals(Integer.valueOf(1), rows, "the refused unpin removed nothing");
    }

    // -------------------------------------------- 3.4 drag reorder (one batch 1..N)

    @Test
    void dragReorderPersistsTheSubmittedSequenceAsOneBatch() throws Exception {
        // spec Scenario "Drag reorder persists the batch sequence": the submitted order
        // renumbers 1..N in ONE transaction, the next read returns the new order
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        int c1 = EndoReportFixtures.seedCaptureFile(jdbcTemplate, orderId, stamp());
        int c2 = EndoReportFixtures.seedCaptureFile(jdbcTemplate, orderId, stamp() + 1);
        int c3 = EndoReportFixtures.seedCaptureFile(jdbcTemplate, orderId, stamp() + 2);
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/enter", null,
                operatorAToken()));
        int i1 = pasteAndGetImageId(orderId, c1);
        int i2 = pasteAndGetImageId(orderId, c2);
        int i3 = pasteAndGetImageId(orderId, c3);

        // drag: the third image to the front, then the first, then the second
        JsonNode reordered = parse(putJson(REPORTS_URL + "/" + orderId + "/images/order",
                "[" + i3 + "," + i1 + "," + i2 + "]", operatorAToken()));
        assertEquals("200", reordered.path("code").asText(),
                "the out-of-order submission must succeed: " + reordered);

        Map<Integer, Integer> numbersById = jdbcTemplate.query(
                "SELECT id, number_no FROM exam_report_image WHERE report_id ="
                        + " (SELECT id FROM exam_report_document WHERE order_id = ?)",
                rs -> {
                    Map<Integer, Integer> map = new java.util.HashMap<>();
                    while (rs.next()) {
                        map.put(rs.getInt("id"), rs.getInt("number_no"));
                    }
                    return map;
                }, orderId);
        assertEquals(java.util.Map.of(i3, 1, i1, 2, i2, 3), numbersById,
                "the submitted sequence persists as numberNo 1..N (no holes, one batch)");

        JsonNode read = parse(exchangeJson(HttpMethod.GET,
                REPORTS_URL + "/" + orderId, null, operatorAToken()));
        JsonNode images = read.path("data").path("images");
        assertEquals(i3, images.path(0).path("id").asInt(-1), "the new first image");
        assertEquals(1, images.path(0).path("numberNo").asInt(-1), "renumbered 1");
        assertEquals(i1, images.path(1).path("id").asInt(-1), "the new second image");
        assertEquals(2, images.path(1).path("numberNo").asInt(-1), "renumbered 2");
        assertEquals(i2, images.path(2).path("id").asInt(-1), "the new third image");
        assertEquals(3, images.path(2).path("numberNo").asInt(-1), "renumbered 3");
    }

    @Test
    void reorderRefusesPartialUnknownOrDuplicateIds() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        int c1 = EndoReportFixtures.seedCaptureFile(jdbcTemplate, orderId, stamp());
        int c2 = EndoReportFixtures.seedCaptureFile(jdbcTemplate, orderId, stamp() + 1);
        int c3 = EndoReportFixtures.seedCaptureFile(jdbcTemplate, orderId, stamp() + 2);
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/enter", null,
                operatorAToken()));
        int i1 = pasteAndGetImageId(orderId, c1);
        int i2 = pasteAndGetImageId(orderId, c2);
        int i3 = pasteAndGetImageId(orderId, c3);

        JsonNode partial = parse(putJson(REPORTS_URL + "/" + orderId + "/images/order",
                "[" + i1 + "," + i2 + "]", operatorAToken()));
        assertEquals("A0400", partial.path("code").asText(),
                "a partial list (a subset of the paste set) refuses: " + partial);
        JsonNode withUnknown = parse(putJson(REPORTS_URL + "/" + orderId + "/images/order",
                "[" + i1 + "," + i2 + "," + i3 + ",2100000000]", operatorAToken()));
        assertEquals("A0400", withUnknown.path("code").asText(),
                "an unknown image id in the batch refuses: " + withUnknown);
        JsonNode duplicated = parse(putJson(REPORTS_URL + "/" + orderId + "/images/order",
                "[" + i1 + "," + i1 + "," + i3 + "]", operatorAToken()));
        assertEquals("A0400", duplicated.path("code").asText(),
                "a duplicate id in the batch refuses: " + duplicated);

        Map<Integer, Integer> numbersById = jdbcTemplate.query(
                "SELECT id, number_no FROM exam_report_image WHERE report_id ="
                        + " (SELECT id FROM exam_report_document WHERE order_id = ?)",
                rs -> {
                    Map<Integer, Integer> map = new java.util.HashMap<>();
                    while (rs.next()) {
                        map.put(rs.getInt("id"), rs.getInt("number_no"));
                    }
                    return map;
                }, orderId);
        assertEquals(java.util.Map.of(i1, 1, i2, 2, i3, 3), numbersById,
                "the refused batches changed NOTHING");
    }

    @Test
    void reorderRefusesAForeignOwner() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        int captureId = EndoReportFixtures.seedCaptureFile(jdbcTemplate, orderId, stamp());
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/enter", null,
                operatorAToken()));
        int imageId = pasteAndGetImageId(orderId, captureId);

        JsonNode refused = parse(putJson(REPORTS_URL + "/" + orderId + "/images/order",
                "[" + imageId + "]", operatorDToken()));
        assertEquals("A0440", refused.path("code").asText(),
                "the non-owner reorder refuses with the lock-conflict shape: " + refused);
        assertTrue(refused.path("msg").asText().contains(String.valueOf(runUserId().intValue())),
                "the refusal names the lock owner: " + refused);
        Integer numberNo = jdbcTemplate.queryForObject(
                "SELECT number_no FROM exam_report_image WHERE id = ?", Integer.class, imageId);
        assertEquals(Integer.valueOf(1), numberNo, "the refused reorder wrote nothing");
    }

    // ----------------------------------- 3.1b the instance read (web dependency face)

    @Test
    void instanceReadRefusesANeverEnteredOrderWithTheMissingInstanceShape() throws Exception {
        // the shape pin (image review Minor#3): the never-entered read refuses with the
        // A0440 missing-instance shape the interface javadoc + EndoReportRefusals promise
        // (请先进入报告页) - never the bare A0400 parameter shape
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());

        JsonNode refused = parse(exchangeJson(HttpMethod.GET,
                REPORTS_URL + "/" + orderId, null, operatorAToken()));
        assertEquals("A0440", refused.path("code").asText(),
                "the never-entered read refuses with the missing-instance code: "
                        + refused);
        assertTrue(refused.path("msg").asText().contains("请先进入报告页"),
                "the refusal points at the enter-first flow: " + refused);
    }

    @Test
    void instanceReadSurfacesContentImagesAndCapturesAtAnyStatus() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        int c1 = EndoReportFixtures.seedCaptureFile(jdbcTemplate, orderId, stamp());
        int c2 = EndoReportFixtures.seedCaptureFile(jdbcTemplate, orderId, stamp() + 1);
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/enter", null,
                operatorAToken()));
        parse(exchangeJson(HttpMethod.PUT, REPORTS_URL + "/" + orderId + "/draft",
                DRAFT_JSON, operatorAToken()));
        pasteAndGetImageId(orderId, c1);
        pasteAndGetImageId(orderId, c2);

        // IN_DIAGNOSIS: content + paste list (numberNo ascending) + pool
        JsonNode read = parse(exchangeJson(HttpMethod.GET,
                REPORTS_URL + "/" + orderId, null, operatorAToken()));
        assertEquals("200", read.path("code").asText(), "the instance read succeeds");
        assertEquals("ENDRPT batch3 所见文本",
                read.path("data").path("content").path("findingsText").asText(),
                "the content round-trips through the read");
        assertEquals(2, read.path("data").path("images").size(), "the paste list");
        assertEquals(1, read.path("data").path("images").path(0).path("numberNo").asInt(-1),
                "numberNo ascending");
        assertEquals(2, read.path("data").path("images").path(1).path("numberNo").asInt(-1),
                "numberNo ascending");
        assertEquals(2, read.path("data").path("captures").size(), "the pool list");

        // after abandon (REGISTERED): STILL readable, no lock side effects
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/abandon", null,
                operatorAToken()));
        JsonNode afterAbandon = parse(exchangeJson(HttpMethod.GET,
                REPORTS_URL + "/" + orderId, null, operatorAToken()));
        assertEquals("200", afterAbandon.path("code").asText(),
                "the read works at ANY status: " + afterAbandon);
        assertEquals("REGISTERED", afterAbandon.path("data").path("status").asText(),
                "the mirrored token surfaces");
        assertTrue(afterAbandon.path("data").path("lockOwnerUid").isNull()
                        || afterAbandon.path("data").path("lockOwnerUid").isMissingNode(),
                "the read created NO lock (无锁副作用)");
        assertEquals("ENDRPT batch3 所见文本",
                afterAbandon.path("data").path("content").path("findingsText").asText(),
                "the content survives");
        assertEquals(2, afterAbandon.path("data").path("images").size(),
                "the paste list survives");
    }

    @Test
    void instanceReadNeverTouchesTheLock() throws Exception {
        // any-status readable + lock-free: a non-owner reads while A holds the lock,
        // the lock pair and the order token are untouched
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/enter", null,
                operatorAToken()));
        java.sql.Timestamp lockAt = jdbcTemplate.queryForObject(
                "SELECT lock_at FROM exam_report_document WHERE order_id = ?",
                java.sql.Timestamp.class, orderId);

        JsonNode read = parse(exchangeJson(HttpMethod.GET,
                REPORTS_URL + "/" + orderId, null, operatorDToken()));
        assertEquals("200", read.path("code").asText(),
                "a non-owner reads the instance (the read is lock-free): " + read);
        assertEquals(runUserId().intValue(),
                read.path("data").path("lockOwnerUid").asInt(-1),
                "the read surfaces A's lock");
        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT lock_owner_uid, lock_at FROM exam_report_document WHERE order_id = ?", orderId);
        assertEquals(runUserId().intValue(),
                ((Number) row.get("lock_owner_uid")).intValue(), "the lock owner unchanged");
        assertEquals(lockAt, row.get("lock_at"), "the lock moment untouched (no refresh)");
        Map<String, Object> order = jdbcTemplate.queryForMap(
                "SELECT status FROM exam_order WHERE id = ?", orderId);
        assertEquals("IN_DIAGNOSIS", order.get("status"), "the order token untouched");
    }

    // --------------------------------------------------- perm gates (read + image family)

    @Test
    void readAndImageActionPermsGateTheSurface() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        int captureId = EndoReportFixtures.seedCaptureFile(jdbcTemplate, orderId, stamp());

        JsonNode tokenless = parse(exchangeJson(HttpMethod.GET,
                REPORTS_URL + "/" + orderId, null, null));
        assertEquals("203", tokenless.path("code").asText(),
                "a tokenless read answers the entry point's 203: " + tokenless);
        JsonNode deniedRead = parse(exchangeJson(HttpMethod.GET,
                REPORTS_URL + "/" + orderId, null, noPermToken()));
        assertEquals("A0301", deniedRead.path("code").asText(),
                "the instance read is gated endo:report:enter: " + deniedRead);
        JsonNode deniedPaste = parse(postJson(REPORTS_URL + "/" + orderId + "/images",
                "{\"captureFileId\":" + captureId + "}", noPermToken()));
        assertEquals("A0301", deniedPaste.path("code").asText(),
                "the paste is gated endo:report:paste: " + deniedPaste);
        JsonNode deniedUnpin = parse(exchangeJson(HttpMethod.DELETE,
                REPORTS_URL + "/" + orderId + "/images/1", null, noPermToken()));
        assertEquals("A0301", deniedUnpin.path("code").asText(),
                "the unpin is gated endo:report:paste: " + deniedUnpin);
        JsonNode deniedReorder = parse(putJson(REPORTS_URL + "/" + orderId + "/images/order",
                "[1]", noPermToken()));
        assertEquals("A0301", deniedReorder.path("code").asText(),
                "the reorder is gated endo:report:order: " + deniedReorder);

        Integer rows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_report_image WHERE report_id ="
                        + " (SELECT id FROM exam_report_document WHERE order_id = ?)", Integer.class,
                orderId);
        assertEquals(Integer.valueOf(0), rows, "the denied actions wrote nothing");
        Integer captureRows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_capture_file WHERE id = ?", Integer.class,
                captureId);
        assertEquals(Integer.valueOf(1), captureRows, "the pool row survives the denials");
    }

    // ------------------------------------------------------------------ operators

    /** Token carrying the report-surface family for operator A (the base run identity). */
    private String operatorAToken() {
        return mintToken("endo:report:enter", "endo:report:draft", "endo:report:submit",
                "endo:report:abandon", "endo:report:paste", "endo:report:order",
                "endo:report:capture");
    }

    /**
     * Token for operator D (the suite's second run-scoped identity): D must PASS every
     * perm gate the tests exercise (read/paste/order) so the refusals under test are
     * the LOCK conflicts, never perm denials.
     */
    private String operatorDToken() {
        return mintFor(runUserIdD, RUN_ACCOUNT_D, "it-us3d run fixture",
                "endo:report:enter", "endo:report:paste", "endo:report:order");
    }

    private String mintFor(Long uid, String account, String displayName,
            String... permissions) {
        if (uid == null) {
            uid = EndoReportFixtures.ensureOperatorClone(jdbcTemplate, account);
            runUserIdD = uid;
        }
        if (org.springframework.web.context.request.RequestContextHolder.getRequestAttributes()
                == null) {
            org.springframework.mock.web.MockHttpServletRequest mockRequest =
                    new org.springframework.mock.web.MockHttpServletRequest();
            mockRequest.addHeader("User-Agent", "endo-report-image-tests/1.0");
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
        sign.setName(displayName);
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

    private int pasteAndGetImageId(int orderId, int captureFileId) throws Exception {
        JsonNode response = parse(postJson(REPORTS_URL + "/" + orderId + "/images",
                "{\"captureFileId\":" + captureFileId + "}", operatorAToken()));
        assertEquals("200", response.path("code").asText(),
                "the fixture paste must succeed: " + response);
        for (JsonNode node : response.path("data").path("images")) {
            if (node.path("captureFileId").asInt(-1) == captureFileId) {
                return node.path("id").asInt();
            }
        }
        throw new IllegalStateException("the pasted image is missing from the response: "
                + response);
    }

    private ResponseEntity<String> postJson(String url, String json, String token) {
        return exchangeJson(HttpMethod.POST, url, json, token);
    }

    /** Polls pg_stat_activity until the async paste's FOR UPDATE sits WAITING on the
     *  holder's row lock (deterministic readiness - no sleep guessing). */
    private void awaitBlockedPaste() {
        long deadline = System.currentTimeMillis() + 15000;
        while (System.currentTimeMillis() < deadline) {
            Integer waiting = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM pg_stat_activity WHERE wait_event_type = 'Lock'"
                            + " AND query LIKE '%FOR UPDATE%'", Integer.class);
            if (waiting != null && waiting >= 1) {
                return;
            }
            try {
                Thread.sleep(50);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("interrupted while awaiting the blocked"
                        + " paste", e);
            }
        }
        throw new IllegalStateException("the paste never blocked on the serialization"
                + " row lock");
    }

    /** Plain-JDBC connection to the test server (the base's resolution - the base's
     *  own helper is private, so the suite carries the same eight-line copy). */
    private static java.sql.Connection openTestServerConnection() throws java.sql.SQLException {
        EndoTestEnv env = EndoTestEnv.load();
        Map<String, String> required = env.require(
                EndoTestEnv.PG_HOST, EndoTestEnv.PG_PORT, EndoTestEnv.PG_USER, EndoTestEnv.PG_PASSWORD);
        String database = env.optional(EndoTestEnv.DB, EndoTestEnv.DEFAULT_DB);
        String url = "jdbc:postgresql://" + required.get(EndoTestEnv.PG_HOST) + ":"
                + required.get(EndoTestEnv.PG_PORT) + "/" + database
                + "?currentSchema=endo,public";
        return java.sql.DriverManager.getConnection(url, required.get(EndoTestEnv.PG_USER),
                required.get(EndoTestEnv.PG_PASSWORD));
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
