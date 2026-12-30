package org.birdbro.lumen.endo.report;

import java.util.ArrayList;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;

import org.birdbro.lumen.endo.EndoIntegrationTestBase;

/**
 * endo-report-workflow-sev batch-2 fixture registry + hard-DELETE sweep (mirrors {@code
 * EndoRegistrationFixtures}): every order id the lifecycle API tests create is captured
 * here so {@link #sweep(JdbcTemplate)} can hard-delete the report-domain children
 * (exam_report_image / exam_capture_file / exam_report_document) and the kernel aggregate members
 * (exam_report / exam_execution) plus the order rows themselves (user ruling
 * 2026-11-07: shared-test-DB residue is always hard deleted, never soft-deleted).
 *
 * <p>Secondary sweep keys for crashed prior JVMs: the {@code ENDRPT-} accession prefix
 * and the {@code ENDRPT} snapshot-name marker. The prefix/name family is DELIBERATELY
 * distinct from the registration suite's {@code ENDO3-}/{@code endo3%} keys - the two
 * suites share the long-lived test database and must never sweep each other's live
 * fixtures (the per-suite isolation discipline).</p>
 *
 * @author birdbro
 */
final class EndoReportFixtures {

    /** Order ids issued by the running lifecycle classes. */
    private static final List<Integer> ORDER_IDS =
            java.util.Collections.synchronizedList(new ArrayList<>());

    /** Per-call accession disambiguator (same-ms seeds of one test must not collide). */
    private static final java.util.concurrent.atomic.AtomicInteger SEED_SEQ =
            new java.util.concurrent.atomic.AtomicInteger();

    private EndoReportFixtures() {
    }

    /** Registers an order id for the sweep. */
    static void registerOrder(Integer orderId) {
        if (orderId != null) {
            ORDER_IDS.add(orderId);
        }
    }

    /** The order's stored accession (the per-call suffix makes it ≠ "ENDRPT-"+marker). */
    static String accessionOf(JdbcTemplate jdbcTemplate, int orderId) {
        return jdbcTemplate.queryForObject(
                "SELECT accession_no FROM exam_order WHERE id = ?", String.class, orderId);
    }

    /**
     * Hard-DELETEs every lifecycle fixture family: the captured order ids (children
     * before their order) PLUS the marker-keyed rows recovered from a crashed prior
     * JVM - the {@code ENDRPT-} accession orders and the {@code ENDRPT} snapshot-name
     * orders. Never touches other suites' rows (the {@code ENDO3}/{@code endo3} families
     * belong to the registration suites).
     */
    static void sweep(JdbcTemplate jdbcTemplate) {
        List<Integer> orderIds = new ArrayList<>(ORDER_IDS);
        jdbcTemplate.queryForList(
                "SELECT id FROM exam_order WHERE deleted = 0 AND ("
                        + "accession_no LIKE 'ENDRPT-%'"
                        + " OR patient_snapshot->>'name' LIKE 'ENDRPT%')",
                Integer.class).forEach(orderIds::add);
        for (Integer id : orderIds) {
            // report-domain children before the kernel members before the order row
            jdbcTemplate.update("DELETE FROM exam_report_pathology WHERE report_id IN "
                    + "(SELECT id FROM exam_report_document WHERE order_id = ?)", id);
            jdbcTemplate.update("DELETE FROM exam_order_operation_log WHERE order_id = ?", id);
            jdbcTemplate.update("DELETE FROM exam_report_critical_value WHERE order_id = ?", id);
            jdbcTemplate.update("DELETE FROM exam_report_pdf_version WHERE report_id IN "
                    + "(SELECT id FROM exam_report_document WHERE order_id = ?)", id);
            jdbcTemplate.update("DELETE FROM exam_report_print_log WHERE report_id IN "
                    + "(SELECT id FROM exam_report_document WHERE order_id = ?)", id);
            jdbcTemplate.update("DELETE FROM exam_report_image WHERE report_id IN "
                    + "(SELECT id FROM exam_report_document WHERE order_id = ?)", id);
            jdbcTemplate.update("DELETE FROM exam_capture_file WHERE order_id = ?", id);
            jdbcTemplate.update("DELETE FROM exam_report_document WHERE order_id = ?", id);
            jdbcTemplate.update("DELETE FROM exam_report WHERE order_id = ?", id);
            jdbcTemplate.update("DELETE FROM exam_execution WHERE order_id = ?", id);
            jdbcTemplate.update("DELETE FROM exam_order WHERE id = ?", id);
        }
        ORDER_IDS.clear();
    }

    /**
     * Seeds one live kernel order aggregate (order + the 1:1 execution + the report
     * placeholder) in the given token state. The execution's {@code start_time} stays
     * NULL unless {@code presetStart} supplies it - the enter stamp assertion keys on
     * the NULL case (首次进报告页置位). The accession rides the suite's {@code ENDRPT-}
     * sweep family; the patient uid rides the per-JVM stub band.
     *
     * @return the persisted order id
     */
    static int seedOrder(JdbcTemplate jdbcTemplate, String status, String presetStart,
            long marker) {
        int uid = EndoIntegrationTestBase.STUB_UID_BASE + 4000 + (int) (marker % 100000);
        // the per-call suffix keeps the accession unique beyond the wallclock: two
        // seedOrder calls inside one test capture the same millisecond and collide
        // on uk_exam_order_accession_live (marker vs a fresh stamp() two lines apart)
        String accession = "ENDRPT-" + marker + "-" + SEED_SEQ.incrementAndGet();
        jdbcTemplate.update(
                "INSERT INTO exam_order (accession_no, status, patient_uid, patient_snapshot,"
                + " exam_items, registration_type)"
                + " VALUES (?, ?, ?, ?::jsonb, ?::jsonb, 'WALK_IN')",
                accession, status, uid,
                "{\"patId\":\"ENDRPT\",\"name\":\"ENDRPT患者" + marker
                        + "\",\"gender\":1,\"age\":\"34岁\"}",
                "[{\"itemId\":1024,\"itemName\":\"ENDRPT项目\",\"modality\":\"ENDO\"}]");
        Integer orderId = jdbcTemplate.queryForObject(
                "SELECT id FROM exam_order WHERE accession_no = ?", Integer.class, accession);
        jdbcTemplate.update(
                "INSERT INTO exam_execution (order_id, start_time) VALUES (?, ?::timestamp)",
                orderId, presetStart);
        jdbcTemplate.update(
                "INSERT INTO exam_report (order_id, status, item_ids) VALUES (?, 'DRAFTING', "
                + "(SELECT COALESCE(jsonb_path_query_array(o.exam_items, '$[*].itemId'), '[]'::jsonb) FROM exam_order o WHERE o.id = ?))", orderId, orderId);
        registerOrder(orderId);
        return orderId;
    }

    /** Seeds one staging-pool row for the order (the 免锁旁路 fixture shape). */
    static int seedCaptureFile(JdbcTemplate jdbcTemplate, int orderId, long marker) {
        Integer id = jdbcTemplate.queryForObject(
                "INSERT INTO exam_capture_file (order_id, url, mime, file_name)"
                        + " VALUES (?, ?, 'image/png', ?) RETURNING id",
                Integer.class, orderId,
                "http://integration/us/captures/usrpt-" + marker + ".png",
                "usrpt-" + marker + ".png");
        return id;
    }

    /** Seeds a WebM capture row for the non-pasteable video guard proof. */
    static int seedVideoCaptureFile(JdbcTemplate jdbcTemplate, int orderId, long marker) {
        Integer id = jdbcTemplate.queryForObject(
                "INSERT INTO exam_capture_file (order_id, url, mime, file_name)"
                        + " VALUES (?, ?, 'video/webm', ?) RETURNING id",
                Integer.class, orderId,
                "http://integration/us/captures/usrpt-" + marker + ".webm",
                "usrpt-" + marker + ".webm");
        return id;
    }

    /** Seeds one pasted report image for the order's report row (the formal set). */
    static void seedPastedImage(JdbcTemplate jdbcTemplate, int reportId, int captureFileId,
            int numberNo, long marker) {
        jdbcTemplate.update(
                "INSERT INTO exam_report_image (report_id, capture_file_id, url, number_no)"
                        + " VALUES (?, ?, ?, ?)",
                reportId, captureFileId,
                "http://integration/us/captures/usrpt-" + marker + ".png", numberNo);
    }

    /**
     * Ensures a run-scoped SECOND-operator identity for a batch-3 suite (the base's
     * A-clone mechanics, generalized): reuses a live row when one exists, clones the
     * seeded admin (same bcrypt hash, role 1 binding) otherwise. The caller owns the
     * account name ({@code itus3c_}/{@code itus3d_} families - distinct from the base's
     * {@code itus3_} and the lifecycle suite's {@code itus3b_}) and sweeps it through
     * {@link #sweepOperator}.
     *
     * @return the cloned user's id
     */
    static Long ensureOperatorClone(JdbcTemplate jdbcTemplate, String account) {
        List<Long> existing = jdbcTemplate.query(
                "SELECT id FROM system.user_info WHERE username = ? AND deleted = 0",
                (rs, rowNum) -> rs.getLong(1), account);
        if (!existing.isEmpty()) {
            return existing.get(0);
        }
        jdbcTemplate.update(
                "INSERT INTO system.user_info (username, password, name) "
                        + "SELECT ?, password, 'it-us run fixture operator'"
                        + " FROM system.user_info WHERE username = 'admin' AND deleted = 0",
                account);
        jdbcTemplate.update(
                "INSERT INTO system.user_role (user_id, role_id) "
                        + "VALUES ((SELECT id FROM system.user_info WHERE username = ?"
                        + " AND deleted = 0), 1)", account);
        return jdbcTemplate.queryForObject(
                "SELECT id FROM system.user_info WHERE username = ? AND deleted = 0",
                Long.class, account);
    }

    /**
     * Hard-DELETEs a suite operator's identity rows (log_info &rarr; user_role &rarr;
     * user_info - the base's sweep shape, parameterized). Idempotent: a missing row set
     * sweeps nothing.
     */
    static void sweepOperator(JdbcTemplate jdbcTemplate, String account) {
        jdbcTemplate.update("DELETE FROM public.log_info WHERE account = ?", account);
        jdbcTemplate.update("DELETE FROM system.user_role WHERE user_id IN "
                + "(SELECT id FROM system.user_info WHERE username = ?)", account);
        jdbcTemplate.update("DELETE FROM system.user_info WHERE username = ?", account);
    }

    /** The order's live report instance id, or null when the order carries none. */
    static Integer reportIdOf(JdbcTemplate jdbcTemplate, int orderId) {
        return jdbcTemplate.queryForObject(
                "SELECT id FROM exam_report_document WHERE order_id = ? AND deleted = 0",
                Integer.class, orderId);
    }
}
