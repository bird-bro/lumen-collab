package org.birdbro.lumen.endo.report;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.text.SimpleDateFormat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The report-lifecycle proof (endo-report-workflow-sev batch 2, tasks 2.1-2.5; specs/
 * exam-report "Report Instance Lifecycle" - the five WHEN/THEN scenarios ARE the
 * acceptance gate), REAL HTTP through the test-server bootstrap under the REAL security
 * chain: enter acquires the single-owner lock and moves the order REGISTERED/IN_EXAM
 * &rarr; IN_DIAGNOSIS with the exam-start moment stamped (首次进报告页置位 - preset
 * starts stay), a SECOND enter from ANOTHER OPERATOR refuses with the lock-conflict
 * shape carrying the owner identity and the acquisition moment while the order token
 * stays unchanged (the brief's double-operator sequence: A enter &rarr; B enter refused
 * &rarr; A submit succeeds), the owner's re-enter is idempotent, draft autosaves the
 * full content document (version-pinned, per-measure over-range flags riding the
 * response envelope, never persisted), submit signs 提交即签 (报告医师 = the submitting
 * operator, 诊断时间 = the submit moment) in one transaction with the COMPLETED token,
 * and abandon releases the lock back to REGISTERED while the report instance, the
 * staging pool and the pasted images all SURVIVE for the next enter.
 *
 * <p><b>Two operator contexts</b> (the brief's hard rule): operator A is the run
 * identity from {@code EndoApiTestBase}; operator B is a SECOND run-scoped clone
 * ({@code itus3b_} family, distinct from the A family) minted and swept by this suite -
 * the lock conflict needs two real uids, and the refusals must name A's identity.</p>
 *
 * <p>The DB, the security chain, the kernel state machine and the report mappers are
 * all REAL; fixtures hard-DELETE on the {@code ENDRPT-} family (never the registration
 * suites' {@code ENDO3-} keys - the two suites share the long-lived database).</p>
 *
 * @author birdbro
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class EndoReportLifecycleApiTests extends EndoApiTestBase {

    private static final String REPORTS_URL = "/api/v1/endo/reports";
    /** The bundle face (report-partition 2026-12-30): enter/reopen/abandon answer
     *  {orderId, instances[]} - the single-row assertions read instances[0]. */
    private JsonNode firstInstance(JsonNode response) {
        JsonNode data = response.path("data");
        return data.has("instances") ? data.path("instances").get(0) : data;
    }


    /**
     * The drafted document (the draft round-trip yardstick): a two-sided range normal
     * met in-range, a text normal, and a single-sided range exceeded - the flag verdicts
     * assert BOTH the no-flag and the flag shapes positionally.
     */
    private static final String DRAFT_JSON = "{"
            + "\"version\":1,"
            + "\"sections\":["
            + "{\"name\":\"心脏\",\"measures\":["
            + "{\"code\":\"AO\",\"label\":\"主动脉根部内径\",\"unit\":\"mm\","
            + "\"normal\":{\"kind\":\"range\",\"min\":19,\"max\":40},\"value\":\"34.5\"},"
            + "{\"code\":\"LAD\",\"label\":\"左房内径\",\"unit\":\"mm\","
            + "\"normal\":{\"kind\":\"text\",\"text\":\"阴性\"},\"value\":\"\"}"
            + "]},"
            + "{\"name\":\"肝脏\",\"measures\":["
            + "{\"label\":\"肝脏大小\",\"unit\":null,"
            + "\"normal\":{\"kind\":\"range\",\"min\":null,\"max\":5},\"value\":\"6\"}"
            + "]}"
            + "],"
            + "\"findingsText\":\"ENDRPT 第一次所见文本\","
            + "\"impression\":\"ENDRPT 意见\"}";

    /** The same document carrying an UNSUPPORTED version (the version-pin refusal). */
    private static final String DRAFT_JSON_V2 = "{"
            + "\"version\":2,"
            + "\"sections\":[],"
            + "\"findingsText\":\"ENDRPT 版本拒收文本\"}";

    /**
     * Operator B's run-scoped identity: the {@code itus3b_} family (distinct from the
     * A family {@code itus3_}), cloned from the seeded admin the same way.
     */
    private static final String RUN_ACCOUNT_B = "itus3b_" + System.currentTimeMillis();

    /** Id of operator B's user row; null until {@link #operatorBToken()} ensures it. */
    private static volatile Long runUserIdB;

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeAll
    static void ensureOperatorBIdentity() {
        try {
            doEnsureOperatorBIdentity();
        } catch (IllegalStateException deferred) {
            System.out.println("[endo-report-test-hook] operator B ensure deferred ("
                    + deferred.getMessage() + ") - retried at first use");
        }
    }

    @BeforeEach
    void sweepBeforeTest() {
        EndoReportFixtures.sweep(jdbcTemplate);
    }

    @AfterAll
    void sweepAfterClass() {
        EndoReportFixtures.sweep(jdbcTemplate);
    }

    /**
     * Per-class exit: hard-DELETEs operator B's identity and its log rows (the same
     * discipline as the base's A sweep - B is this suite's own fixture family).
     */
    @AfterAll
    static void sweepOperatorBResidue() {
        try (Connection connection = openTestServerConnection()) {
            try (java.sql.Statement statement = connection.createStatement()) {
                statement.executeUpdate("DELETE FROM public.log_info WHERE account = '"
                        + RUN_ACCOUNT_B + "'");
                statement.executeUpdate("DELETE FROM system.user_role WHERE user_id IN "
                        + "(SELECT id FROM system.user_info WHERE username = '"
                        + RUN_ACCOUNT_B + "')");
                int users = statement.executeUpdate("DELETE FROM system.user_info "
                        + "WHERE username = '" + RUN_ACCOUNT_B + "'");
                System.out.println("[endo-report-test-hook] hard-swept operator B residue - "
                        + "user_info=" + users);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("operator B residue sweep failed: "
                    + e.getMessage(), e);
        }
    }

    // ----------------------------- 2.1 enter (acquire lock, start exam, skeleton)

    @Test
    void everyOperationLeavesALogRowAndTheTimelineReadsBack() throws Exception {
        // the full-lifecycle log (user ruling 2026-12-08): ENTER/SAVE_DRAFT/SUBMIT/
        // REOPEN all leave rows on the order timeline - the GET reads them newest
        // first with the operator display name (the degraded directory read in this
        // suite answers null names, never a guess)
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/enter", null,
                operatorAToken()));
        parse(exchangeJson(HttpMethod.PUT, REPORTS_URL + "/" + orderId + "/draft",
                DRAFT_JSON, operatorAToken()));
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/submit", null,
                operatorAToken()));
        // the sign landing RELEASES the lock pair (user ruling 2026-12-08, the
        // RCP-aligned status-keyed lock: a signed report is nobody's write surface)
        Map<String, Object> lockRow = jdbcTemplate.queryForMap(
                "SELECT lock_owner_uid FROM exam_report_document WHERE order_id = ?", orderId);
        assertNull(lockRow.get("lock_owner_uid"),
                "the completed report carries no enter lock");
        // re-entering the signed report is a VIEW (2026-12-08): the status never
        // moves, the pair never re-grabs, the row logs a plain ENTER
        JsonNode secondEnter = parse(exchangeJson(HttpMethod.POST,
                REPORTS_URL + "/" + orderId + "/enter", null, operatorAToken()));
        assertEquals("200", secondEnter.path("code").asText(), "the view enter must succeed: "
                + secondEnter);
        assertEquals("COMPLETED", firstInstance(secondEnter).path("status").asText(),
                "the view enter keeps the signed status");
        // the EXPLICIT 修改报告 verb owns the recall (2026-12-08)
        JsonNode reopened = parse(exchangeJson(HttpMethod.POST,
                REPORTS_URL + "/" + orderId + "/reopen", null, operatorAToken()));
        assertEquals("200", reopened.path("code").asText(), "the reopen must succeed: "
                + reopened);
        assertEquals("IN_DIAGNOSIS", firstInstance(reopened).path("status").asText(),
                "the reopen flips the report back to IN_DIAGNOSIS");

        Map<String, Object> status = jdbcTemplate.queryForMap(
                "SELECT status FROM exam_order WHERE id = ?", orderId);
        assertEquals("IN_DIAGNOSIS", status.get("status"),
                "the explicit reopen re-opens the report for re-editing");
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT action, detail, report_id FROM exam_order_operation_log "
                + "WHERE order_id = ? ORDER BY id", orderId);
        assertEquals(5, rows.size(), "the five operations each leave exactly one row");
        assertEquals("ENTER", rows.get(0).get("action"), "the first enter logs ENTER");
        assertEquals("SAVE_DRAFT", rows.get(1).get("action"), "the draft logs SAVE_DRAFT");
        assertEquals("SUBMIT", rows.get(2).get("action"), "the sign logs SUBMIT");
        assertEquals("ENTER", rows.get(3).get("action"),
                "the view enter logs a plain ENTER (the signed status never moves)");
        assertEquals("REOPEN", rows.get(4).get("action"), "the explicit recall logs REOPEN");
        assertEquals("已诊断", rows.get(4).get("detail"),
                "the REOPEN detail carries the previous status in Chinese (never a raw enum token)");
        assertNotNull(rows.get(1).get("report_id"), "the report rows carry the instance id");

        JsonNode timeline = parse(exchangeJson(HttpMethod.GET,
                REPORTS_URL + "/" + orderId + "/operations", null, operatorAToken()));
        assertEquals("200", timeline.path("code").asText(), "the timeline read must succeed: "
                + timeline);
        JsonNode items = timeline.path("data");
        assertEquals(5, items.size(), "the timeline answers the five rows");
        assertEquals("REOPEN", items.get(0).path("action").asText(),
                "the timeline rides operate_time DESC (newest first)");
        assertTrue(items.get(0).path("operatorName").isNull()
                        || items.get(0).path("operatorName").isMissingNode(),
                "the degraded directory read answers a null name, never a guess");
    }

    @Test
    void reopenEditAndResignRecordStructuredContentDiffs() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/enter", null,
                operatorAToken()));
        parse(exchangeJson(HttpMethod.PUT, REPORTS_URL + "/" + orderId + "/draft",
                DRAFT_JSON, operatorAToken()));
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/submit", null,
                operatorAToken()));
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/reopen", null,
                operatorAToken()));

        String editedDraft = DRAFT_JSON
                .replace("ENDRPT 第一次所见文本", "复查所见：肝右叶见 1.2cm 囊肿")
                .replace("ENDRPT 意见", "肝囊肿可能，建议定期复查")
                .replace("\"value\":\"34.5\"", "\"value\":\"36.0\"");
        parse(exchangeJson(HttpMethod.PUT, REPORTS_URL + "/" + orderId + "/draft",
                editedDraft, operatorAToken()));
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/submit", null,
                operatorAToken()));

        JsonNode timeline = parse(exchangeJson(HttpMethod.GET,
                REPORTS_URL + "/" + orderId + "/operations", null, operatorAToken()));
        JsonNode items = timeline.path("data");
        // newest item = re-sign SUBMIT carrying net diff against pre-reopen content
        JsonNode resign = items.get(0);
        assertEquals("SUBMIT", resign.path("action").asText());
        assertTrue(resign.path("detail").asText().contains("影像学所见"),
                "re-sign SUBMIT detail summarizes modified sections: " + resign);
        JsonNode resignChanges = resign.path("changes");
        assertEquals(3, resignChanges.size(),
                "re-sign SUBMIT captures findings, impression, and measure diffs: " + resignChanges);
        assertEquals("影像学所见", resignChanges.get(0).path("field").asText());
        assertEquals("ENDRPT 第一次所见文本", resignChanges.get(0).path("before").asText());
        assertEquals("复查所见：肝右叶见 1.2cm 囊肿", resignChanges.get(0).path("after").asText());
        assertEquals("心脏 · 主动脉根部内径", resignChanges.get(2).path("field").asText());
        assertEquals("34.5 mm", resignChanges.get(2).path("before").asText());
        assertEquals("36.0 mm", resignChanges.get(2).path("after").asText());

        // the SAVE_DRAFT item right below SUBMIT also carries its changes
        JsonNode draftRow = items.get(1);
        assertEquals("SAVE_DRAFT", draftRow.path("action").asText());
        assertEquals(3, draftRow.path("changes").size());
    }

    @Test
    void enterAcquiresLockStartsExamAndInitializesTheSkeleton() throws Exception {        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());

        JsonNode response = parse(exchangeJson(HttpMethod.POST,
                REPORTS_URL + "/" + orderId + "/enter", null, operatorAToken()));
        assertEquals("200", response.path("code").asText(),
                "the enter must succeed through the real chain: " + response);
        JsonNode report = firstInstance(response);
        assertEquals("IN_DIAGNOSIS", report.path("status").asText(),
                "the instance mirrors the order's IN_DIAGNOSIS token");
        assertEquals(runUserIdA().intValue(), report.path("lockOwnerUid").asInt(-1),
                "the enter lock is held by the entering operator");
        assertFalse(report.path("lockAt").isNull() || report.path("lockAt").isMissingNode(),
                "the lock acquisition moment rides the response");
        assertEquals(1, report.path("content").path("version").asInt(-1),
                "the skeleton document carries the v1 version pin");
        assertEquals(0, report.path("content").path("sections").size(),
                "the skeleton sections start EMPTY (content sections 空值 - sections ride "
                        + "the client-driven template apply)");
        assertTrue(report.path("content").path("findingsText").isNull()
                        || report.path("content").path("findingsText").isMissingNode(),
                "the skeleton findingsText starts empty");
        assertTrue(report.path("content").path("impression").isNull()
                        || report.path("content").path("impression").isMissingNode(),
                "the skeleton impression starts empty");
        assertEquals(0, report.path("images").size(),
                "the enter response carries the (empty) paste list");
        assertEquals(0, report.path("captures").size(),
                "the enter response carries the (empty) staging pool list");

        // the order token + the exam-start moment moved IN THE SAME TRANSACTION
        Map<String, Object> order = jdbcTemplate.queryForMap(
                "SELECT status FROM exam_order WHERE id = ?", orderId);
        assertEquals("IN_DIAGNOSIS", order.get("status"),
                "the order token becomes IN_DIAGNOSIS on enter");
        Map<String, Object> execution = jdbcTemplate.queryForMap(
                "SELECT start_time, (ABS(EXTRACT(EPOCH FROM (start_time - now()))) < 60)"
                        + " AS fresh FROM exam_execution WHERE order_id = ?", orderId);
        assertNotNull(execution.get("start_time"),
                "the exam-start moment is written on the first enter (首次进报告页置位)");
        assertEquals(Boolean.TRUE, execution.get("fresh"),
                "the exam-start moment is the enter moment (± the transaction gap)");

        // the instance row: the lock pair stamped
        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT status, lock_owner_uid, lock_at FROM exam_report_document WHERE order_id = ?",
                orderId);
        assertEquals("IN_DIAGNOSIS", row.get("status"),
                "the instance row carries the mirrored token");
        assertEquals(runUserIdA().intValue(), ((Number) row.get("lock_owner_uid")).intValue(),
                "the lock_owner_uid column carries the operator uid");
        assertNotNull(row.get("lock_at"), "the lock_at column carries the acquisition moment");
    }

    @Test
    void enterFromInExamMovesTheOrderAndStampsTheMissingStart() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "IN_EXAM", null, stamp());

        JsonNode response = parse(exchangeJson(HttpMethod.POST,
                REPORTS_URL + "/" + orderId + "/enter", null, operatorAToken()));
        assertEquals("200", response.path("code").asText(),
                "the IN_EXAM enter must succeed: " + response);
        assertEquals("IN_DIAGNOSIS", firstInstance(response).path("status").asText(),
                "the IN_EXAM order also lands IN_DIAGNOSIS (both live pre-tokens)");
        String startTime = jdbcTemplate.queryForObject(
                "SELECT start_time::text FROM exam_execution WHERE order_id = ?",
                String.class, orderId);
        assertNotNull(startTime,
                "the NULL exam-start moment is stamped on enter (首次进报告页置位)");
    }

    @Test
    void enterKeepsAPreExistingExamStartMoment() throws Exception {
        // 首次置位: an order whose exam physically started (MPPS IN PROGRESS) already
        // carries its start moment - the enter must NOT re-stamp it
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "IN_EXAM",
                "2026-12-01 08:30:00", stamp());

        JsonNode response = parse(exchangeJson(HttpMethod.POST,
                REPORTS_URL + "/" + orderId + "/enter", null, operatorAToken()));
        assertEquals("200", response.path("code").asText(),
                "the enter must succeed: " + response);
        String startTime = jdbcTemplate.queryForObject(
                "SELECT start_time::text FROM exam_execution WHERE order_id = ?",
                String.class, orderId);
        assertEquals("2026-12-01 08:30:00", startTime,
                "a pre-existing exam-start moment stays untouched (首次置位 only)");
    }

    @Test
    void reEnterByTheOwnerIsIdempotent() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());

        JsonNode first = parse(exchangeJson(HttpMethod.POST,
                REPORTS_URL + "/" + orderId + "/enter", null, operatorAToken()));
        assertEquals("200", first.path("code").asText(), "the first enter succeeds");
        int reportId = firstInstance(first).path("id").asInt(-1);
        assertTrue(reportId > 0, "the instance id rides the enter response");

        JsonNode second = parse(exchangeJson(HttpMethod.POST,
                REPORTS_URL + "/" + orderId + "/enter", null, operatorAToken()));
        assertEquals("200", second.path("code").asText(),
                "the owner's re-enter succeeds (the lock predicate holds for the owner): "
                        + second);
        assertEquals(reportId, firstInstance(second).path("id").asInt(-1),
                "the re-enter returns the SAME instance row (插行与抢锁幂等合并)");
        assertEquals("IN_DIAGNOSIS", firstInstance(second).path("status").asText(),
                "the re-enter keeps the IN_DIAGNOSIS mirror");
        assertEquals(runUserIdA().intValue(), firstInstance(second).path("lockOwnerUid").asInt(-1),
                "the lock stays with the owner");
    }

    // -------------------------------- 2.1b the post-grab order re-check (review Minor-3)

    @Test
    void enterOnACompletedOrderIsAViewAndNeverMovesTheStatus() throws Exception {
        // user ruling 2026-12-08 (the view enter): entering a COMPLETED order - by
        // ANY account - leaves the signed status and the lock pair untouched; the
        // row logs a plain ENTER (the explicit 修改报告 verb owns the recall)
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "COMPLETED", null, stamp());
        // a signed order always carries its instance (the real submit shape)
        jdbcTemplate.update("INSERT INTO exam_report_document (order_id, report_id,"
                + " item_ids, content, status, signed_by, signed_at)"
                + " VALUES (?, (SELECT r.id FROM exam_report r WHERE r.order_id = ?"
                + " AND r.deleted = 0 LIMIT 1),"
                + " (SELECT COALESCE(jsonb_path_query_array(o.exam_items, '$[*].itemId'),"
                + " '[]'::jsonb) FROM exam_order o WHERE o.id = ?), '{}', 'COMPLETED', 999, NOW())",
                orderId, orderId, orderId);

        JsonNode response = parse(exchangeJson(HttpMethod.POST,
                REPORTS_URL + "/" + orderId + "/enter", null, operatorAToken()));
        assertEquals("200", response.path("code").asText(),
                "the enter on a COMPLETED order is a view: " + response);
        assertEquals("COMPLETED", firstInstance(response).path("status").asText(),
                "the view keeps the signed status");
        String orderStatus = jdbcTemplate.queryForObject(
                "SELECT status FROM exam_order WHERE id = ?", String.class, orderId);
        assertEquals("COMPLETED", orderStatus,
                "the order token NEVER moves on a view enter");
        Map<String, Object> instanceRow = jdbcTemplate.queryForMap(
                "SELECT status, lock_owner_uid FROM exam_report_document WHERE order_id = ?", orderId);
        assertEquals("COMPLETED", instanceRow.get("status"),
                "the instance token stays signed (the grab never fires)");
        assertNull(instanceRow.get("lock_owner_uid"),
                "the view never grabs the pair");
        Map<String, Object> logRow = jdbcTemplate.queryForMap(
                "SELECT action FROM exam_order_operation_log WHERE order_id = ? "
                        + "ORDER BY id DESC LIMIT 1", orderId);
        assertEquals("ENTER", logRow.get("action"), "the view logs a plain ENTER");
    }

    @Test
    void enterRefusesAMissingOrderAndPersistsNothing() throws Exception {
        // the existence check rides the post-grab read too - the phantom instance insert
        // (the upsert precedes the read) must roll back with the refusal
        int missingOrderId = 2100000000; // far beyond any sequence value
        JsonNode response = parse(exchangeJson(HttpMethod.POST,
                REPORTS_URL + "/" + missingOrderId + "/enter", null, operatorAToken()));
        assertEquals("A0400", response.path("code").asText(),
                "a missing order refuses: " + response);
        assertTrue(response.path("msg").asText().contains("检查单不存在"),
                "the refusal names the missing order: " + response);
        Integer rows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_report_document WHERE order_id = ?", Integer.class,
                missingOrderId);
        assertEquals(Integer.valueOf(0), rows,
                "the phantom instance insert rolled back with the refusal");
    }

    @Test
    void enterRechecksTheOrderAfterTheLockGrabHardens() throws Exception {
        // review Minor-3's precise hole: a SAME-OWNER concurrent submit completes the
        // order WHILE a re-enter waits on the lock row - the pre-grab state (stale
        // IN_DIAGNOSIS) would skip the transition and leave the instance pinned
        // IN_DIAGNOSIS on a COMPLETED order; the post-grab re-read refuses instead
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        JsonNode first = parse(exchangeJson(HttpMethod.POST,
                REPORTS_URL + "/" + orderId + "/enter", null, operatorAToken()));
        assertEquals("200", first.path("code").asText(), "the first enter holds the lock");

        // hold the exam_report_document row lock UNCOMMITTED on a private connection, so the
        // re-enter blocks inside the upsert (the grab) until the flip commits
        java.sql.Connection holder = openTestServerConnection();
        java.util.concurrent.ExecutorService pool =
                java.util.concurrent.Executors.newSingleThreadExecutor();
        try {
            holder.setAutoCommit(false);
            holder.createStatement().executeUpdate(
                    "UPDATE exam_report_document SET lock_owner_uid = lock_owner_uid WHERE order_id = "
                            + orderId);
            java.util.concurrent.Future<ResponseEntity<String>> pending = pool.submit(
                    () -> exchangeJson(HttpMethod.POST,
                            REPORTS_URL + "/" + orderId + "/enter", null, operatorAToken()));
            awaitBlockedEnter();

            // the concurrent submit commits while the re-enter waits - the holder
            // mirrors a REAL submit shape (the order token + the instance's sign
            // landing + the lock-pair release)
            holder.createStatement().executeUpdate(
                    "UPDATE exam_order SET status = 'COMPLETED' WHERE id = " + orderId);
            holder.createStatement().executeUpdate(
                    "UPDATE exam_report_document SET status = 'COMPLETED', lock_owner_uid = NULL,"
                    + " lock_at = NULL, signed_by = " + runUserIdA().intValue()
                    + ", signed_at = NOW() WHERE order_id = " + orderId);
            holder.commit();

            // the grab's stage predicate (2026-12-08: a SIGNED row is never grabbed)
            // sees the row no longer IN_DIAGNOSIS -> 0 rows -> the lock-conflict
            // refusal names the signature (the view/reopen verbs take it from here)
            ResponseEntity<String> entity = pending.get(30, java.util.concurrent.TimeUnit.SECONDS);
            JsonNode refused = parse(entity);
            assertEquals("A0440", refused.path("code").asText(),
                    "the re-enter after a concurrent completion refuses (the grab's "
                            + "stage predicate never flips a signed row): " + refused);
            assertTrue(refused.path("msg").asText().contains("签发"),
                    "the refusal is status-aware (the signed shape): " + refused);
            String orderStatus = jdbcTemplate.queryForObject(
                    "SELECT status FROM exam_order WHERE id = ?", String.class, orderId);
            assertEquals("COMPLETED", orderStatus, "the order token stays COMPLETED");
            Integer enterRows = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM exam_order_operation_log WHERE order_id = ? "
                            + "AND action = 'ENTER'", Integer.class, orderId);
            assertEquals(Integer.valueOf(1), enterRows,
                    "the refused re-enter leaves no log row (rolled back)");
        } finally {
            pool.shutdownNow();
            holder.close();
        }
    }

    /** Polls pg_stat_activity until the async re-enter's upsert sits WAITING on the
     *  holder's row lock (deterministic readiness - no sleep guessing). */
    private void awaitBlockedEnter() {
        long deadline = System.currentTimeMillis() + 15000;
        while (System.currentTimeMillis() < deadline) {
            Integer waiting = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM pg_stat_activity WHERE wait_event_type = 'Lock'"
                            + " AND query LIKE '%ON CONFLICT%'", Integer.class);
            if (waiting != null && waiting >= 1) {
                return;
            }
            try {
                Thread.sleep(50);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("interrupted while awaiting the blocked"
                        + " enter", e);
            }
        }
        throw new IllegalStateException("the re-enter never blocked on the lock grab");
    }

    // ------------------------- 2.2 the second enter (double-operator lock conflict)

    @Test
    void secondEnterRefusesWithOwnerIdentityAndTheOwnerStillSubmits() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());

        // A enters and holds the lock
        JsonNode enterA = parse(exchangeJson(HttpMethod.POST,
                REPORTS_URL + "/" + orderId + "/enter", null, operatorAToken()));
        assertEquals("200", enterA.path("code").asText(), "operator A enters first");
        java.sql.Timestamp lockAt = jdbcTemplate.queryForObject(
                "SELECT lock_at FROM exam_report_document WHERE order_id = ?",
                java.sql.Timestamp.class, orderId);
        assertNotNull(lockAt, "the lock acquisition moment is stored");
        // the refusal message formats the moment WITHOUT fractional seconds - the same
        // pattern on the same stored instant must match
        String lockAtText = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(lockAt);

        // B's enter hits the single-owner lock: the conflict shape carries A's identity
        // and the acquisition moment, and the order token is UNCHANGED
        JsonNode enterB = parse(exchangeJson(HttpMethod.POST,
                REPORTS_URL + "/" + orderId + "/enter", null, operatorBToken()));
        assertEquals("A0440", enterB.path("code").asText(),
                "the non-owner enter refuses with the lock-conflict code (the errors-spec "
                        + "A-class family, no invented code): " + enterB);
        assertTrue(enterB.path("msg").asText().contains(String.valueOf(runUserIdA().intValue())),
                "the refusal carries the OWNER's identity: " + enterB);
        assertTrue(enterB.path("msg").asText().contains(lockAtText),
                "the refusal carries the lock acquisition moment: " + enterB);
        assertTrue(enterB.path("data").isNull() || enterB.path("data").isMissingNode(),
                "the error envelope carries data null (the errors-spec error format)");
        Map<String, Object> order = jdbcTemplate.queryForMap(
                "SELECT status FROM exam_order WHERE id = ?", orderId);
        assertEquals("IN_DIAGNOSIS", order.get("status"),
                "the order token is unchanged by the refused enter");
        Integer lockOwner = jdbcTemplate.queryForObject(
                "SELECT lock_owner_uid FROM exam_report_document WHERE order_id = ?",
                Integer.class, orderId);
        assertEquals(runUserIdA().intValue(), lockOwner.intValue(),
                "the lock stays with operator A");

        // the brief's sequence tail: A still owns the flow - A submits successfully
        JsonNode submitA = parse(exchangeJson(HttpMethod.POST,
                REPORTS_URL + "/" + orderId + "/submit", null, operatorAToken()));
        assertEquals("200", submitA.path("code").asText(),
                "the lock owner submits after the refused rival enter: " + submitA);
        assertEquals("COMPLETED", submitA.path("data").path("status").asText(),
                "the submit completes the order");
    }

    // --------------------------------------------- 2.3 draft (autosave + flags)

    @Test
    void draftPersistsContentAndReturnsPerMeasureOverRangeFlags() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/enter", null,
                operatorAToken()));

        JsonNode response = parse(exchangeJson(HttpMethod.PUT,
                REPORTS_URL + "/" + orderId + "/draft", DRAFT_JSON, operatorAToken()));
        assertEquals("200", response.path("code").asText(),
                "the owner's draft must succeed: " + response);
        JsonNode report = response.path("data").path("report");
        assertEquals("34.5", report.path("content").path("sections").path(0)
                        .path("measures").path(0).path("value").asText(),
                "the measure value round-trips verbatim");
        assertEquals("ENDRPT 第一次所见文本",
                report.path("content").path("findingsText").asText(),
                "findingsText round-trips intact");
        assertEquals("ENDRPT 意见", report.path("content").path("impression").asText(),
                "impression round-trips intact");

        // the per-measure over-range flags: positional, one entry per measure in
        // document order, computed server-side from the document's range normals
        JsonNode flags = response.path("data").path("overRangeFlags");
        assertEquals(3, flags.size(), "one positional entry per measure (3 measures)");
        assertFalse(flags.path(0).path("overRange").asBoolean(),
                "34.5 inside the inclusive 19-40 interval does not flag");
        assertFalse(flags.path(1).path("overRange").asBoolean(),
                "a text normal never flags");
        assertTrue(flags.path(2).path("overRange").asBoolean(),
                "6 exceeds the single-sided max 5 - flagged");
        assertEquals(1, flags.path(2).path("sectionIndex").asInt(-1),
                "the flagged entry addresses its section positionally");
        assertEquals(0, flags.path(2).path("measureIndex").asInt(-1),
                "the flagged entry addresses its measure positionally");

        // the persisted document is the FULL submitted content; the raw-SQL autosave
        // stamps the audit editor (review Minor-2)
        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT content->>'version' AS v, content->>'findingsText' AS ft,"
                        + " jsonb_array_length(content->'sections') AS sections, update_by"
                        + " FROM exam_report_document WHERE order_id = ?", orderId);
        assertEquals("1", row.get("v"), "the stored document keeps the v1 pin");
        assertEquals("ENDRPT 第一次所见文本", row.get("ft"), "the prose home persists");
        assertEquals(2, ((Number) row.get("sections")).intValue(),
                "both sections persist as submitted");
        assertEquals(runUserIdA().intValue(), ((Number) row.get("update_by")).intValue(),
                "the draft's conditional write stamps update_by with the operator uid");
    }

    @Test
    void draftRefusesAnUnknownVersionAndPersistsNothing() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/enter", null,
                operatorAToken()));
        // a good draft first, so the refusal's "nothing persisted" is provable
        parse(exchangeJson(HttpMethod.PUT, REPORTS_URL + "/" + orderId + "/draft",
                DRAFT_JSON, operatorAToken()));

        JsonNode refused = parse(exchangeJson(HttpMethod.PUT,
                REPORTS_URL + "/" + orderId + "/draft", DRAFT_JSON_V2, operatorAToken()));
        assertEquals("A0400", refused.path("code").asText(),
                "an unknown content version refuses with the house A0400: " + refused);
        assertTrue(refused.path("msg").asText().contains("content.version"),
                "the version refusal names the field: " + refused);
        String findingsText = jdbcTemplate.queryForObject(
                "SELECT content->>'findingsText' FROM exam_report_document WHERE order_id = ?",
                String.class, orderId);
        assertEquals("ENDRPT 第一次所见文本", findingsText,
                "the refused version-2 save persisted NOTHING (the v1 draft survives)");
    }

    @Test
    void draftRefusesANonOwnerWithTheLockConflictShape() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/enter", null,
                operatorAToken()));

        JsonNode refused = parse(exchangeJson(HttpMethod.PUT,
                REPORTS_URL + "/" + orderId + "/draft", DRAFT_JSON, operatorBToken()));
        assertEquals("A0440", refused.path("code").asText(),
                "the non-owner draft refuses with the lock-conflict shape (同 2.2): "
                        + refused);
        assertTrue(refused.path("msg").asText().contains(String.valueOf(runUserIdA().intValue())),
                "the refusal names the lock owner: " + refused);
        String findingsText = jdbcTemplate.queryForObject(
                "SELECT content->>'findingsText' FROM exam_report_document WHERE order_id = ?",
                String.class, orderId);
        assertTrue(findingsText == null,
                "the refused draft persisted NOTHING (the skeleton has no prose yet)");
    }

    // ------------------- task 4.1 flags 归源 (the template-normal anchor, design D3)

    @Test
    void draftFlagsComputeFromTheStoredTemplateNormalsNotTheSubmission() throws Exception {
        // batch-4 task 4.1 (batch2-review Minor#3): the over-range verdicts source the
        // TEMPLATE normals - the server-held copy (the stored document's normals,
        // established from the server-served template skeleton at the first post-apply
        // save) - never the freshly-submitted normals, so a tampered echo cannot
        // manufacture its own verdicts. The honest flow is byte-identical (the client
        // echoes the skeleton verbatim), the anchor overrides only on drift.
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/enter", null,
                operatorAToken()));

        // first save: the anchor pins (the submitted normals ARE the skeleton's - the
        // empty enter skeleton carries no sections, so this save re-anchors from the
        // submitted document). DRAFT_JSON verdicts: AO 34.5 in 19-40 (false), LAD text
        // normal (false), 肝脏 6 > 5 (true).
        JsonNode first = parse(exchangeJson(HttpMethod.PUT,
                REPORTS_URL + "/" + orderId + "/draft", DRAFT_JSON, operatorAToken()));
        assertEquals("200", first.path("code").asText(), "the anchor draft saves: " + first);
        JsonNode firstFlags = first.path("data").path("overRangeFlags");
        assertEquals(3, firstFlags.size(), "one positional verdict per measure");
        assertFalse(firstFlags.path(0).path("overRange").asBoolean(false),
                "the in-range measure does not flag");
        assertTrue(firstFlags.path(2).path("overRange").asBoolean(false),
                "the exceeded single-sided measure flags");

        // second save: the SAME values, but the FIRST measure's normal tampered tighter
        // (min raised to 35 - 34.5 falls BELOW it, so the tampered submission would
        // flag) - the verdict must STILL ride the stored anchor (34.5 in 19-40 = false),
        // never the tampered submission
        String tamperedJson = DRAFT_JSON.replace(
                "\"normal\":{\"kind\":\"range\",\"min\":19,\"max\":40}",
                "\"normal\":{\"kind\":\"range\",\"min\":35,\"max\":40}");
        JsonNode second = parse(exchangeJson(HttpMethod.PUT,
                REPORTS_URL + "/" + orderId + "/draft", tamperedJson, operatorAToken()));
        assertEquals("200", second.path("code").asText(),
                "the tampered draft still saves (flags never block): " + second);
        JsonNode secondFlags = second.path("data").path("overRangeFlags");
        assertFalse(secondFlags.path(0).path("overRange").asBoolean(false),
                "the verdict rides the STORED template normal (19-40 keeps 34.5 in "
                        + "range), not the tampered submission's");
        assertTrue(secondFlags.path(2).path("overRange").asBoolean(false),
                "the untouched third measure's verdict is unchanged");
    }

    @Test
    void draftReanchorsWhenTheStructureChanges() throws Exception {
        // a re-applied template rebuilds the section area (ruling #9) - the structure
        // drift means the stored anchor no longer matches, so the verdicts re-anchor
        // from the newly-merged skeleton's normals (the client-driven apply's own face)
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/enter", null,
                operatorAToken()));
        parse(exchangeJson(HttpMethod.PUT, REPORTS_URL + "/" + orderId + "/draft",
                DRAFT_JSON, operatorAToken()));

        String reappliedJson = "{"
                + "\"version\":1,"
                + "\"sections\":[{\"name\":\"新节\",\"measures\":["
                + "{\"code\":\"X\",\"label\":\"新测值\",\"unit\":\"mm\","
                + "\"normal\":{\"kind\":\"range\",\"min\":35,\"max\":40},\"value\":\"34.5\"}"
                + "]}],"
                + "\"findingsText\":\"ENDRPT 重套模板所见\"}";
        JsonNode response = parse(exchangeJson(HttpMethod.PUT,
                REPORTS_URL + "/" + orderId + "/draft", reappliedJson, operatorAToken()));
        assertEquals("200", response.path("code").asText(),
                "the re-applied draft saves: " + response);
        JsonNode flags = response.path("data").path("overRangeFlags");
        assertEquals(1, flags.size(), "one verdict per measure of the NEW structure");
        assertTrue(flags.path(0).path("overRange").asBoolean(false),
                "the re-anchored verdict rides the NEW skeleton's normal (min 35 puts "
                        + "34.5 below it - flagged)");
        String stored = jdbcTemplate.queryForObject(
                "SELECT content->'sections'->0->>'name' FROM exam_report_document WHERE order_id = ?",
                String.class, orderId);
        assertEquals("新节", stored, "the re-applied structure persists verbatim "
                + "(no server-side section mutation, ruling #9)");
    }

    // ------------------------------------------- 2.4 submit (提交即签, one transaction)

    @Test
    void submitSignsTheReportAndCompletesTheOrder() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/enter", null,
                operatorAToken()));

        JsonNode response = parse(exchangeJson(HttpMethod.POST,
                REPORTS_URL + "/" + orderId + "/submit", null, operatorAToken()));
        assertEquals("200", response.path("code").asText(),
                "the owner's submit must succeed: " + response);
        assertEquals("COMPLETED", response.path("data").path("status").asText(),
                "the report becomes COMPLETED (已诊断 terminal signed state)");
        assertEquals(runUserIdA().intValue(), response.path("data").path("signedBy").asInt(-1),
                "报告医师 = the submitting operator");
        assertFalse(response.path("data").path("signedAt").isNull()
                        || response.path("data").path("signedAt").isMissingNode(),
                "诊断时间 = the submit moment");

        Map<String, Object> order = jdbcTemplate.queryForMap(
                "SELECT status FROM exam_order WHERE id = ?", orderId);
        assertEquals("COMPLETED", order.get("status"),
                "the order token becomes COMPLETED in the same transaction");
        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT status, signed_by, signed_at, update_by FROM exam_report_document"
                        + " WHERE order_id = ?", orderId);
        assertEquals("COMPLETED", row.get("status"), "the instance mirrors COMPLETED");
        assertEquals(runUserIdA().intValue(), ((Number) row.get("signed_by")).intValue(),
                "signed_by carries the operator uid");
        assertNotNull(row.get("signed_at"), "signed_at carries the submit moment");
        assertEquals(runUserIdA().intValue(), ((Number) row.get("update_by")).intValue(),
                "the sign's conditional write stamps update_by with the operator uid");
    }

    @Test
    void submitRefusesANonOwnerWithTheLockConflictShape() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/enter", null,
                operatorAToken()));

        JsonNode refused = parse(exchangeJson(HttpMethod.POST,
                REPORTS_URL + "/" + orderId + "/submit", null, operatorBToken()));
        assertEquals("A0440", refused.path("code").asText(),
                "the non-owner submit refuses with the lock-conflict shape (同 2.2): "
                        + refused);
        assertTrue(refused.path("msg").asText().contains(String.valueOf(runUserIdA().intValue())),
                "the refusal names the lock owner: " + refused);
        Map<String, Object> order = jdbcTemplate.queryForMap(
                "SELECT status FROM exam_order WHERE id = ?", orderId);
        assertEquals("IN_DIAGNOSIS", order.get("status"),
                "the refused submit leaves the order token unchanged");
        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT status, signed_by FROM exam_report_document WHERE order_id = ?", orderId);
        assertEquals("IN_DIAGNOSIS", row.get("status"), "the instance stays IN_DIAGNOSIS");
        assertTrue(row.get("signed_by") == null, "no sign stamp lands on the refusal");
    }

    @Test
    void nonOwnerRefusalOnACompletedReportNamesTheSignature() throws Exception {
        // review Minor-1: the foreign-owner branch is STATUS-AWARE - a refusal on a
        // signed report says 已签发不可重复操作 (the report is done, nobody is writing),
        // never the in-progress 编写 shape
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/enter", null,
                operatorAToken()));
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/submit", null,
                operatorAToken()));

        JsonNode refused = parse(exchangeJson(HttpMethod.POST,
                REPORTS_URL + "/" + orderId + "/submit", null, operatorBToken()));
        assertEquals("A0440", refused.path("code").asText(),
                "the non-owner submit on a COMPLETED report refuses: " + refused);
        assertTrue(refused.path("msg").asText().contains("签发"),
                "the refusal says the report is already SIGNED: " + refused);
        assertTrue(refused.path("msg").asText()
                        .contains(String.valueOf(runUserIdA().intValue())),
                "the refusal names the signing operator: " + refused);
        assertFalse(refused.path("msg").asText().contains("编写"),
                "the in-progress 编写 shape is wrong for a completed report: " + refused);
        String status = jdbcTemplate.queryForObject(
                "SELECT status FROM exam_order WHERE id = ?", String.class, orderId);
        assertEquals("COMPLETED", status, "the refused repeat-submit wrote nothing");
    }

    // ------------------------- 2.5 abandon (release lock; instance/pool/images survive)

    @Test
    void abandonReleasesTheLockAndTheInstancePoolAndImagesSurvive() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        int captureId = EndoReportFixtures.seedCaptureFile(jdbcTemplate, orderId, stamp());
        int captureId2 = EndoReportFixtures.seedCaptureFile(jdbcTemplate, orderId, stamp() + 2);
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/enter", null,
                operatorAToken()));
        Integer reportId = EndoReportFixtures.reportIdOf(jdbcTemplate, orderId);
        assertNotNull(reportId, "the enter created the instance row");
        // the paste set seeded OUT of number order - the re-enter list proves the
        // numberNo-ascending order (user ruling #5); each paste rides its OWN staged
        // file (the (capture_file_id, report_id) live-row pair is the idempotence key)
        EndoReportFixtures.seedPastedImage(jdbcTemplate, reportId, captureId, 2, stamp());
        EndoReportFixtures.seedPastedImage(jdbcTemplate, reportId, captureId2, 1, stamp() + 1);
        parse(exchangeJson(HttpMethod.PUT, REPORTS_URL + "/" + orderId + "/draft",
                DRAFT_JSON, operatorAToken()));

        JsonNode abandoned = parse(exchangeJson(HttpMethod.POST,
                REPORTS_URL + "/" + orderId + "/abandon", null, operatorAToken()));
        assertEquals("200", abandoned.path("code").asText(),
                "the owner's abandon must succeed: " + abandoned);

        // the lock is released and the order returns to its 待诊断 token
        Map<String, Object> order = jdbcTemplate.queryForMap(
                "SELECT status FROM exam_order WHERE id = ?", orderId);
        assertEquals("REGISTERED", order.get("status"),
                "abandon returns the order to REGISTERED (放弃回待诊断)");
        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT status, lock_owner_uid, lock_at, update_by,"
                        + " content->>'findingsText' AS ft"
                        + " FROM exam_report_document WHERE order_id = ?", orderId);
        assertEquals("REGISTERED", row.get("status"), "the instance mirrors REGISTERED");
        assertTrue(row.get("lock_owner_uid") == null, "the lock owner is cleared");
        assertTrue(row.get("lock_at") == null, "the lock moment is cleared");
        assertEquals("ENDRPT 第一次所见文本", row.get("ft"),
                "the REPORT INSTANCE SURVIVES abandon with its drafted content");
        assertEquals(runUserIdA().intValue(), ((Number) row.get("update_by")).intValue(),
                "the release's conditional write stamps update_by with the operator uid");

        // the staging pool and the pasted images survive untouched
        Integer captureRows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_capture_file WHERE order_id = ?", Integer.class,
                orderId);
        assertEquals(Integer.valueOf(2), captureRows, "the staging pool survives");
        Integer imageRows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_report_image WHERE report_id = ?", Integer.class,
                reportId);
        assertEquals(Integer.valueOf(2), imageRows, "the pasted images survive");

        // the next enter re-opens the SAME instance: content + pool + paste list intact
        JsonNode reEntered = parse(exchangeJson(HttpMethod.POST,
                REPORTS_URL + "/" + orderId + "/enter", null, operatorAToken()));
        assertEquals("200", reEntered.path("code").asText(),
                "the re-enter after abandon must succeed: " + reEntered);
        assertEquals(reportId.intValue(), firstInstance(reEntered).path("id").asInt(-1),
                "the re-enter reopens the SAME instance row");
        assertEquals("ENDRPT 第一次所见文本",
                firstInstance(reEntered).path("content").path("findingsText").asText(),
                "the drafted content is still there for the next enter");
        assertEquals(2, firstInstance(reEntered).path("captures").size(),
                "the pool surfaces on enter");
        JsonNode images = firstInstance(reEntered).path("images");
        assertEquals(2, images.size(), "the paste list surfaces on enter");
        assertEquals(1, images.path(0).path("numberNo").asInt(-1),
                "the paste list sorts numberNo ASCENDING (1 first despite the insert order)");
        assertEquals(2, images.path(1).path("numberNo").asInt(-1),
                "the paste list sorts numberNo ASCENDING (2 second)");
    }

    @Test
    void abandonRefusesANonOwner() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());
        parse(exchangeJson(HttpMethod.POST, REPORTS_URL + "/" + orderId + "/enter", null,
                operatorAToken()));

        JsonNode refused = parse(exchangeJson(HttpMethod.POST,
                REPORTS_URL + "/" + orderId + "/abandon", null, operatorBToken()));
        assertEquals("A0440", refused.path("code").asText(),
                "the non-owner abandon refuses with the lock-conflict shape: " + refused);
        assertTrue(refused.path("msg").asText().contains(String.valueOf(runUserIdA().intValue())),
                "the refusal names the lock owner: " + refused);
        Map<String, Object> order = jdbcTemplate.queryForMap(
                "SELECT status FROM exam_order WHERE id = ?", orderId);
        assertEquals("IN_DIAGNOSIS", order.get("status"),
                "the refused abandon leaves the order IN_DIAGNOSIS");
        Integer lockOwner = jdbcTemplate.queryForObject(
                "SELECT lock_owner_uid FROM exam_report_document WHERE order_id = ?",
                Integer.class, orderId);
        assertEquals(runUserIdA().intValue(), lockOwner.intValue(),
                "the lock stays with operator A");
    }

    // --------------------------------------------------- perm gates (endo:report:*)

    @Test
    void reportActionPermsGateTheLifecycle() throws Exception {
        int orderId = EndoReportFixtures.seedOrder(jdbcTemplate, "REGISTERED", null, stamp());

        JsonNode tokenless = parse(exchangeJson(HttpMethod.POST,
                REPORTS_URL + "/" + orderId + "/enter", null, null));
        assertEquals("203", tokenless.path("code").asText(),
                "a tokenless enter answers the entry point's 203: " + tokenless);
        JsonNode deniedEnter = parse(exchangeJson(HttpMethod.POST,
                REPORTS_URL + "/" + orderId + "/enter", null, noPermToken()));
        assertEquals("A0301", deniedEnter.path("code").asText(),
                "an authenticated perm-less enter is denied A0301: " + deniedEnter);
        for (String action : new String[]{"draft", "submit", "abandon"}) {
            HttpMethod method = "draft".equals(action) ? HttpMethod.PUT : HttpMethod.POST;
            JsonNode denied = parse(exchangeJson(method,
                    REPORTS_URL + "/" + orderId + "/" + action,
                    "draft".equals(action) ? DRAFT_JSON : null, noPermToken()));
            assertEquals("A0301", denied.path("code").asText(),
                    "the " + action + " action is gated endo:report:" + action + ": " + denied);
        }
        String status = jdbcTemplate.queryForObject(
                "SELECT status FROM exam_order WHERE id = ?", String.class, orderId);
        assertEquals("REGISTERED", status, "the denied lifecycle wrote nothing");
    }

    // ------------------------------------------------------------------ operators

    /** Token carrying the full endo:report action family for operator A (the base run
     *  identity). */
    private String operatorAToken() {
        return mintToken("endo:report:enter", "endo:report:draft",
                "endo:report:submit", "endo:report:abandon");
    }

    /**
     * Token for operator B (the suite's second run-scoped identity): the same minting
     * mechanics as the base's {@code mintToken}, bound to B's uid and account, carrying
     * the full endo:report family (B must pass every perm gate so the refusals under test
     * are the LOCK conflicts, never the perm denials).
     */
    private String operatorBToken() {
        doEnsureOperatorBIdentity();
        if (org.springframework.web.context.request.RequestContextHolder.getRequestAttributes()
                == null) {
            org.springframework.mock.web.MockHttpServletRequest mockRequest =
                    new org.springframework.mock.web.MockHttpServletRequest();
            mockRequest.addHeader("User-Agent", "endo-report-lifecycle-tests/1.0");
            mockRequest.setRemoteAddr("127.0.0.1");
            org.springframework.web.context.request.RequestContextHolder.setRequestAttributes(
                    new org.springframework.web.context.request.ServletRequestAttributes(
                            mockRequest));
        }
        UserEntry entry = new UserEntry();
        entry.setOid(RUN_OID);
        UserSign sign = new UserSign();
        sign.setUid(runUserIdB.intValue());
        sign.setAccount(RUN_ACCOUNT_B);
        sign.setName("it-us3b run fixture");
        sign.setEnable(1);
        sign.setEntry(entry);
        Set<String> perms = new LinkedHashSet<>();
        perms.add("endo:report:enter");
        perms.add("endo:report:draft");
        perms.add("endo:report:submit");
        perms.add("endo:report:abandon");
        UserLogin login = new UserLogin(runUserIdB.intValue(), sign, perms);
        return tokenService.createToken(login);
    }

    /**
     * Reuses a live {@link #RUN_ACCOUNT_B} row when one exists; clones the seeded admin
     * otherwise (the base's A-clone mechanics, for the B family).
     */
    private static void doEnsureOperatorBIdentity() {
        try (Connection connection = openTestServerConnection()) {
            Long existing = querySingleId(connection,
                    "SELECT id FROM system.user_info WHERE username = ? AND deleted = 0",
                    RUN_ACCOUNT_B);
            if (existing != null) {
                runUserIdB = existing;
                return;
            }
            Long adminId = querySingleId(connection,
                    "SELECT id FROM system.user_info WHERE username = 'admin' AND deleted = 0");
            if (adminId == null) {
                throw new IllegalStateException("no live seeded 'admin' row - operator B "
                        + "cannot be cloned (was the system V2 seed applied?)");
            }
            try (PreparedStatement clone = connection.prepareStatement(
                    "INSERT INTO system.user_info (username, password, name) "
                            + "SELECT ?, password, 'it-us3b run fixture' FROM system.user_info "
                            + "WHERE username = 'admin' AND deleted = 0")) {
                clone.setString(1, RUN_ACCOUNT_B);
                if (clone.executeUpdate() != 1) {
                    throw new IllegalStateException("operator B clone did not insert one row");
                }
            }
            try (PreparedStatement bind = connection.prepareStatement(
                    "INSERT INTO system.user_role (user_id, role_id) "
                            + "VALUES ((SELECT id FROM system.user_info WHERE username = ?"
                            + " AND deleted = 0), 1)")) {
                bind.setString(1, RUN_ACCOUNT_B);
                if (bind.executeUpdate() != 1) {
                    throw new IllegalStateException("operator B binding did not insert one row");
                }
            }
            runUserIdB = querySingleId(connection,
                    "SELECT id FROM system.user_info WHERE username = ? AND deleted = 0",
                    RUN_ACCOUNT_B);
            if (runUserIdB == null) {
                throw new IllegalStateException("operator B row vanished right after the clone");
            }
        } catch (SQLException e) {
            throw new IllegalStateException("operator B identity could not be ensured: "
                    + e.getMessage(), e);
        }
    }

    /** Operator A's uid (ensured through the base machinery). */
    private static Long runUserIdA() {
        return runUserId();
    }

    /** Plain-JDBC connection to the test server (the base's resolution - the base's
     *  own helper is private, so the suite carries the same eight-line copy). */
    private static Connection openTestServerConnection() throws SQLException {
        EndoTestEnv env = EndoTestEnv.load();
        Map<String, String> required = env.require(
                EndoTestEnv.PG_HOST, EndoTestEnv.PG_PORT, EndoTestEnv.PG_USER, EndoTestEnv.PG_PASSWORD);
        String database = env.optional(EndoTestEnv.DB, EndoTestEnv.DEFAULT_DB);
        String url = "jdbc:postgresql://" + required.get(EndoTestEnv.PG_HOST) + ":"
                + required.get(EndoTestEnv.PG_PORT) + "/" + database
                + "?currentSchema=endo,public";
        return DriverManager.getConnection(url, required.get(EndoTestEnv.PG_USER),
                required.get(EndoTestEnv.PG_PASSWORD));
    }

    /** First id of a query, or {@code null} when no row matched. */
    private static Long querySingleId(Connection connection, String sql, Object... params)
            throws SQLException {
        try (PreparedStatement query = connection.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                query.setObject(i + 1, params[i]);
            }
            try (ResultSet rows = query.executeQuery()) {
                return rows.next() ? rows.getLong(1) : null;
            }
        }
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
