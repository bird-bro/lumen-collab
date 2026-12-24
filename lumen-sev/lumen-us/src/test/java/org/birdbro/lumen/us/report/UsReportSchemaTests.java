package org.birdbro.lumen.us.report;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import org.birdbro.lumen.us.UsIntegrationTestBase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Schema proof for the report-domain ledger V62 (us-report-workflow-sev batch 1, task
 * 1.1; design.md 表结构段; specs/exam-report "Report Content Model" / "Capture Staging
 * Pool" / "Report Image Paste and Ordering"): the three report-domain tables present
 * the brief's exact business columns plus the EntityBase audit block, the content GIN
 * index lands on {@code us_report.content}, the paste idempotence pair
 * {@code (capture_file_id, report_id)} is a LIVE-row partial unique index (the V1
 * {@code uk_exam_order_accession_live} shape - the pool's hard-delete/unpin flow must
 * never be blocked by dead-row history), the order anchor is unique, the two query
 * paths carry their indexes, and no physical foreign keys exist (the kernel shape -
 * logical references stay service-level).
 *
 * <p>Shared long-lived database: every assertion is an existence check keyed on the
 * migration's own names, never an exact row count.</p>
 *
 * @author birdbro
 */
class UsReportSchemaTests extends UsIntegrationTestBase {

    /** The audit block every house table carries (exact columns, same order). */
    private static final List<String> AUDIT_COLUMNS = Arrays.asList(
            "deleted", "create_by", "create_time", "update_by", "update_time");

    /** The per-table business columns beyond id + the audit block, in physical order.
     *  rep_temp_id and record_by ride APPENDED LAST - the V65 device-pair precedent
     *  (the ALTER ADD COLUMN appends, never a table rebuild). */
    private static final List<String> US_REPORT_COLUMNS = Arrays.asList(
            "order_id", "content", "status", "lock_owner_uid", "lock_at",
            "signed_by", "signed_at");

    private static final List<String> US_REPORT_IMAGE_COLUMNS = Arrays.asList(
            "report_id", "capture_file_id", "url", "number_no");

    private static final List<String> US_CAPTURE_FILE_COLUMNS = Arrays.asList(
            "order_id", "url", "mime", "file_name");

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void reportTablesExist() {
        for (String table : Arrays.asList("us_report", "us_report_image", "us_capture_file")) {
            Integer found = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM information_schema.tables "
                    + "WHERE table_schema = 'us' AND table_name = ?",
                    Integer.class, table);
            assertEquals(1, found.intValue(), "table us." + table + " must exist");
        }
    }

    @Test
    void everyTableCarriesBusinessColumnsAndAuditBlockExactly() {
        assertColumns("us_report", US_REPORT_COLUMNS,
                // the additive anchors ride APPENDED LAST (the ALTER shape)
                "rep_temp_id", "record_by");
        assertColumns("us_report_image", US_REPORT_IMAGE_COLUMNS);
        assertColumns("us_capture_file", US_CAPTURE_FILE_COLUMNS,
                // the video upload rides APPENDED LAST (the ALTER shape, 1cfb3bf)
                "upload_id");
    }

    @Test
    void orderIdAnchorIsUniqueOnTheReportInstance() {
        List<String> uniqueDefs = jdbcTemplate.queryForList(
                "SELECT indexdef FROM pg_indexes WHERE schemaname = 'us' "
                + "AND tablename = 'us_report' AND indexdef LIKE '%UNIQUE%'",
                String.class);
        assertTrue(uniqueDefs.stream().anyMatch(def -> def.contains("order_id")),
                "us_report must carry a UNIQUE index over order_id (the 1:1 order anchor): "
                + uniqueDefs);
    }

    @Test
    void contentCarriesTheGinIndex() {
        List<String> definitions = jdbcTemplate.queryForList(
                "SELECT indexdef FROM pg_indexes WHERE schemaname = 'us' "
                + "AND indexname = 'idx_us_report_content_gin'", String.class);
        assertEquals(1, definitions.size(),
                "the content GIN index must exist on the us schema");
        assertTrue(definitions.get(0).contains("gin") && definitions.get(0).contains("content"),
                "idx_us_report_content_gin indexdef must be a gin index over content: "
                + definitions.get(0));
    }

    @Test
    void pasteIdempotencePairIsLiveRowPartialUnique() {
        List<String> definitions = jdbcTemplate.queryForList(
                "SELECT indexdef FROM pg_indexes WHERE schemaname = 'us' "
                + "AND indexname = 'uk_us_report_image_pair'", String.class);
        assertEquals(1, definitions.size(),
                "the paste idempotence pair index must exist on the us schema");
        for (String fragment : Arrays.asList("UNIQUE", "capture_file_id", "report_id",
                "deleted = 0")) {
            assertTrue(definitions.get(0).contains(fragment),
                    "uk_us_report_image_pair indexdef must contain '" + fragment + "': "
                    + definitions.get(0));
        }
    }

    @Test
    void queryPathIndexesLand() {
        assertIndex("idx_us_report_image_number", "report_id", "number_no");
        assertIndex("idx_us_capture_file_order", "order_id");
    }

    @Test
    void reportTablesCarryNoPhysicalForeignKeys() {
        for (String table : Arrays.asList("us_report", "us_report_image", "us_capture_file")) {
            Integer fkCount = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM pg_constraint con "
                    + "JOIN pg_class rel ON rel.oid = con.conrelid "
                    + "JOIN pg_namespace ns ON ns.oid = rel.relnamespace "
                    + "WHERE ns.nspname = 'us' AND rel.relname = ? AND con.contype = 'f'",
                    Integer.class, table);
            assertEquals(0, fkCount.intValue(),
                    "us." + table + " must carry NO physical foreign keys (kernel shape: "
                    + "logical references stay service-level)");
        }
    }

    // ===================== helpers =====================

    /** The exact physical column order: id, then the business columns, then the audit
     *  block, then any ALTER-appended tails (the V65 device-pair shape). */
    private void assertColumns(String table, List<String> businessColumns,
            String... appendedTail) {
        List<String> orderedColumns = jdbcTemplate.queryForList(
                "SELECT column_name FROM information_schema.columns "
                + "WHERE table_schema = 'us' AND table_name = ? "
                + "ORDER BY ordinal_position", String.class, table);
        List<String> expected = new java.util.ArrayList<>();
        expected.add("id");
        expected.addAll(businessColumns);
        expected.addAll(AUDIT_COLUMNS);
        for (String column : appendedTail) {
            expected.add(column);
        }
        assertEquals(expected, orderedColumns,
                "us." + table + " must carry exactly id + the business columns + the "
                + "EntityBase audit block in order");
    }

    /** One named index must exist and cover exactly the given columns. */
    private void assertIndex(String name, String... columns) {
        List<String> definitions = jdbcTemplate.queryForList(
                "SELECT indexdef FROM pg_indexes WHERE schemaname = 'us' "
                + "AND indexname = ?", String.class, name);
        assertEquals(1, definitions.size(), "index " + name + " must exist on the us schema");
        for (String column : columns) {
            assertTrue(definitions.get(0).contains(column),
                    "index " + name + " must cover " + column + ": " + definitions.get(0));
        }
    }
}
