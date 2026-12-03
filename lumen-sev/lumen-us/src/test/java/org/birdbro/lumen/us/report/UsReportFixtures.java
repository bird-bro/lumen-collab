package org.birdbro.lumen.us.report;

import java.util.ArrayList;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;

import org.birdbro.lumen.us.UsIntegrationTestBase;

/**
 * us-report-workflow-sev batch-2 fixture registry + hard-DELETE sweep (mirrors {@code
 * UsRegistrationFixtures}): every order id the lifecycle API tests create is captured
 * here so {@link #sweep(JdbcTemplate)} can hard-delete the report-domain children
 * (us_report_image / us_capture_file / us_report) and the kernel aggregate members
 * (exam_report / exam_execution) plus the order rows themselves (user ruling
 * 2026-11-07: shared-test-DB residue is always hard deleted, never soft-deleted).
 *
 * <p>Secondary sweep keys for crashed prior JVMs: the {@code USRPT-} accession prefix
 * and the {@code USRPT} snapshot-name marker. The prefix/name family is DELIBERATELY
 * distinct from the registration suite's {@code US3-}/{@code us3%} keys - the two
 * suites share the long-lived test database and must never sweep each other's live
 * fixtures (the per-suite isolation discipline).</p>
 *
 * @author birdbro
 */
final class UsReportFixtures {

    /** Order ids issued by the running lifecycle classes. */
    private static final List<Integer> ORDER_IDS =
            java.util.Collections.synchronizedList(new ArrayList<>());

    private UsReportFixtures() {
    }

    /** Registers an order id for the sweep. */
    static void registerOrder(Integer orderId) {
        if (orderId != null) {
            ORDER_IDS.add(orderId);
        }
    }

    /**
     * Hard-DELETEs every lifecycle fixture family: the captured order ids (children
     * before their order) PLUS the marker-keyed rows recovered from a crashed prior
     * JVM - the {@code USRPT-} accession orders and the {@code USRPT} snapshot-name
     * orders. Never touches other suites' rows (the {@code US3}/{@code us3} families
     * belong to the registration suites).
     */
    static void sweep(JdbcTemplate jdbcTemplate) {
        List<Integer> orderIds = new ArrayList<>(ORDER_IDS);
        jdbcTemplate.queryForList(
                "SELECT id FROM exam_order WHERE deleted = 0 AND ("
                        + "accession_no LIKE 'USRPT-%'"
                        + " OR patient_snapshot->>'name' LIKE 'USRPT%')",
                Integer.class).forEach(orderIds::add);
        for (Integer id : orderIds) {
            // report-domain children before the kernel members before the order row
            jdbcTemplate.update("DELETE FROM us_report_image WHERE report_id IN "
                    + "(SELECT id FROM us_report WHERE order_id = ?)", id);
            jdbcTemplate.update("DELETE FROM us_capture_file WHERE order_id = ?", id);
            jdbcTemplate.update("DELETE FROM us_report WHERE order_id = ?", id);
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
     * the NULL case (首次进报告页置位). The accession rides the suite's {@code USRPT-}
     * sweep family; the patient uid rides the per-JVM stub band.
     *
     * @return the persisted order id
     */
    static int seedOrder(JdbcTemplate jdbcTemplate, String status, String presetStart,
            long marker) {
        int uid = UsIntegrationTestBase.STUB_UID_BASE + 4000 + (int) (marker % 100000);
        String accession = "USRPT-" + marker;
        jdbcTemplate.update(
                "INSERT INTO exam_order (accession_no, status, patient_uid, patient_snapshot,"
                + " exam_items, registration_type)"
                + " VALUES (?, ?, ?, ?::jsonb, ?::jsonb, 'WALK_IN')",
                accession, status, uid,
                "{\"patId\":\"USRPT\",\"name\":\"USRPT患者" + marker + "\"}",
                "[{\"itemId\":1024,\"itemName\":\"USRPT项目\",\"modality\":\"US\"}]");
        Integer orderId = jdbcTemplate.queryForObject(
                "SELECT id FROM exam_order WHERE accession_no = ?", Integer.class, accession);
        jdbcTemplate.update(
                "INSERT INTO exam_execution (order_id, start_time) VALUES (?, ?::timestamp)",
                orderId, presetStart);
        jdbcTemplate.update(
                "INSERT INTO exam_report (order_id, status) VALUES (?, 'DRAFTING')", orderId);
        registerOrder(orderId);
        return orderId;
    }

    /** Seeds one staging-pool row for the order (the 免锁旁路 fixture shape). */
    static int seedCaptureFile(JdbcTemplate jdbcTemplate, int orderId, long marker) {
        Integer id = jdbcTemplate.queryForObject(
                "INSERT INTO us_capture_file (order_id, url, mime, file_name)"
                        + " VALUES (?, ?, 'image/png', ?) RETURNING id",
                Integer.class, orderId,
                "http://integration/us/captures/usrpt-" + marker + ".png",
                "usrpt-" + marker + ".png");
        return id;
    }

    /** Seeds one pasted report image for the order's report row (the formal set). */
    static void seedPastedImage(JdbcTemplate jdbcTemplate, int reportId, int captureFileId,
            int numberNo, long marker) {
        jdbcTemplate.update(
                "INSERT INTO us_report_image (report_id, capture_file_id, url, number_no)"
                        + " VALUES (?, ?, ?, ?)",
                reportId, captureFileId,
                "http://integration/us/captures/usrpt-" + marker + ".png", numberNo);
    }

    /** The order's live report instance id, or null when the order carries none. */
    static Integer reportIdOf(JdbcTemplate jdbcTemplate, int orderId) {
        return jdbcTemplate.queryForObject(
                "SELECT id FROM us_report WHERE order_id = ? AND deleted = 0",
                Integer.class, orderId);
    }
}
