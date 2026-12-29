package org.birdbro.lumen.us.report;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import org.birdbro.lumen.us.UsIntegrationTestBase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Schema proof for the print-domain ledger V68 + V70 (report-print-template batch 3,
 * task 3.1; report-pdf-at-complete design D4): {@code exam_report_print_log} presents
 * the brief's exact business columns plus the EntityBase audit block, its query path
 * carries the report index, the vestigial archive face is DORMANT (no default,
 * nullable - the archive state lives on the PDF-version chain), and the ADDITIVE
 * {@code exam_report_document.rep_temp_id} column (the print-resolution chain's input) lands on
 * the instance. No physical foreign keys (the kernel shape).
 *
 * <p>Shared long-lived database: every assertion is an existence check keyed on the
 * migration's own names, never an exact row count.</p>
 *
 * @author birdbro
 */
class UsReportPrintSchemaTests extends UsIntegrationTestBase {

    /** The audit block every house table carries (exact columns, same order). */
    private static final List<String> AUDIT_COLUMNS = Arrays.asList(
            "deleted", "create_by", "create_time", "update_by", "update_time");

    /** The print log's business columns beyond id + the audit block, in physical order. */
    private static final List<String> PRINT_LOG_COLUMNS = Arrays.asList(
            "report_id", "template_id", "pdf_url", "archive_status", "print_by",
            "print_time");

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void printLogTableExists() {
        Integer found = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables "
                + "WHERE table_schema = 'us' AND table_name = 'exam_report_print_log'",
                Integer.class);
        assertEquals(1, found.intValue(), "table us.exam_report_print_log must exist");
    }

    @Test
    void printLogCarriesBusinessColumnsAndAuditBlockExactly() {
        List<String> orderedColumns = jdbcTemplate.queryForList(
                "SELECT column_name FROM information_schema.columns "
                + "WHERE table_schema = 'us' AND table_name = 'exam_report_print_log' "
                + "ORDER BY ordinal_position", String.class);
        List<String> expected = new java.util.ArrayList<>();
        expected.add("id");
        expected.addAll(PRINT_LOG_COLUMNS);
        expected.addAll(AUDIT_COLUMNS);
        assertEquals(expected, orderedColumns,
                "us.exam_report_print_log must carry exactly id + the business columns + "
                + "the EntityBase audit block in order");
    }

    @Test
    void printLogArchiveFaceIsDormant() {
        Map<String, Object> column = jdbcTemplate.queryForMap(
                "SELECT column_default, is_nullable FROM information_schema.columns "
                + "WHERE table_schema = 'us' AND table_name = 'exam_report_print_log' "
                + "AND column_name = 'archive_status'");
        assertNull(column.get("column_default"),
                "the print log's archive face is DORMANT (design D4 / V70) - the "
                        + "PENDING default is gone: " + column);
        assertEquals("YES", column.get("is_nullable"),
                "the vestigial archive face answers NULL for every post-deploy row");
    }

    @Test
    void reportQueryPathIndexLands() {
        List<String> definitions = jdbcTemplate.queryForList(
                "SELECT indexdef FROM pg_indexes WHERE schemaname = 'us' "
                + "AND indexname = 'idx_us_report_print_log_report'", String.class);
        assertEquals(1, definitions.size(),
                "the print-log report index must exist on the us schema");
        assertTrue(definitions.get(0).contains("report_id"),
                "idx_us_report_print_log_report must cover report_id: " + definitions.get(0));
    }

    @Test
    void instanceCarriesTheAdditiveAppliedTemplateColumn() {
        Integer found = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.columns "
                + "WHERE table_schema = 'us' AND table_name = 'exam_report_document' "
                + "AND column_name = 'rep_temp_id'", Integer.class);
        assertEquals(1, found.intValue(),
                "exam_report_document must carry the ADDITIVE rep_temp_id column (the print "
                + "resolution chain's input)");
    }

    @Test
    void printLogCarriesNoPhysicalForeignKeys() {
        Integer fkCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM pg_constraint con "
                + "JOIN pg_class rel ON rel.oid = con.conrelid "
                + "JOIN pg_namespace ns ON ns.oid = rel.relnamespace "
                + "WHERE ns.nspname = 'us' AND rel.relname = 'exam_report_print_log' "
                + "AND con.contype = 'f'", Integer.class);
        assertEquals(0, fkCount.intValue(),
                "us.exam_report_print_log must carry NO physical foreign keys (kernel "
                + "shape: logical references stay service-level)");
    }

    // ----------------------- V69 (report-pdf-at-complete, tasks 1.1/1.2, design D1)

    /** The PDF-version chain's business columns beyond id + the audit block, in order. */
    private static final List<String> PDF_VERSION_COLUMNS = Arrays.asList(
            "report_id", "version", "pdf_url", "archive_status", "trigger_source",
            "generated_by", "generated_time");

    @Test
    void pdfVersionTableExists() {
        Integer found = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables "
                + "WHERE table_schema = 'us' AND table_name = 'exam_report_pdf_version'",
                Integer.class);
        assertEquals(1, found.intValue(), "table us.exam_report_pdf_version must exist");
    }

    @Test
    void pdfVersionCarriesBusinessColumnsAndAuditBlockExactly() {
        List<String> orderedColumns = jdbcTemplate.queryForList(
                "SELECT column_name FROM information_schema.columns "
                + "WHERE table_schema = 'us' AND table_name = 'exam_report_pdf_version' "
                + "ORDER BY ordinal_position", String.class);
        List<String> expected = new java.util.ArrayList<>();
        expected.add("id");
        expected.addAll(PDF_VERSION_COLUMNS);
        expected.addAll(AUDIT_COLUMNS);
        assertEquals(expected, orderedColumns,
                "us.exam_report_pdf_version must carry exactly id + the business columns + "
                + "the EntityBase audit block in order");
    }

    @Test
    void pdfVersionArchiveStatusDefaultsToPending() {
        String defaultValue = jdbcTemplate.queryForObject(
                "SELECT column_default FROM information_schema.columns "
                + "WHERE table_schema = 'us' AND table_name = 'exam_report_pdf_version' "
                + "AND column_name = 'archive_status'", String.class);
        assertTrue(defaultValue != null && defaultValue.contains("PENDING"),
                "archive_status must default to the PENDING pre-archive state: "
                + defaultValue);
    }

    @Test
    void pdfVersionQueryPathIndexLands() {
        List<String> definitions = jdbcTemplate.queryForList(
                "SELECT indexdef FROM pg_indexes WHERE schemaname = 'us' "
                + "AND indexname = 'idx_us_report_pdf_version_report'", String.class);
        assertEquals(1, definitions.size(),
                "the PDF-version report index must exist on the us schema");
        assertTrue(definitions.get(0).contains("report_id"),
                "idx_us_report_pdf_version_report must cover report_id: "
                        + definitions.get(0));
    }

    @Test
    void pdfVersionCarriesNoPhysicalForeignKeys() {
        Integer fkCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM pg_constraint con "
                + "JOIN pg_class rel ON rel.oid = con.conrelid "
                + "JOIN pg_namespace ns ON ns.oid = rel.relnamespace "
                + "WHERE ns.nspname = 'us' AND rel.relname = 'exam_report_pdf_version' "
                + "AND con.contype = 'f'", Integer.class);
        assertEquals(0, fkCount.intValue(),
                "us.exam_report_pdf_version must carry NO physical foreign keys (kernel "
                + "shape: logical references stay service-level)");
    }
}
