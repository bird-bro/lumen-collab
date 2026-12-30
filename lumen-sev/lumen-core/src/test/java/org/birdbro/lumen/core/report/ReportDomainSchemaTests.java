package org.birdbro.lumen.core.report;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.birdbro.lumen.core.KernelIntegrationTestBase;
import org.birdbro.lumen.core.KernelTestServerBootstrap;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Pins the canonical department-neutral report-domain V7 shapes.
 *
 * @author birdbro
 */
class ReportDomainSchemaTests extends KernelIntegrationTestBase {

    private static final List<String> DOCUMENT_COLUMNS = List.of(
            "order_id", "content", "status", "lock_owner_uid", "lock_at",
            "signed_by", "signed_at", "rep_temp_id", "record_by",
            "sketch_url", "scope_device_id", "scope_device_text",
            // V9 (report-partition-sev) appends the coverage partition, V10 the
            // status-row link - the ALTER-appends-last reality, identical across
            // kernel + department ledgers
            "item_ids", "report_id");
    private static final List<String> CAPTURE_COLUMNS = List.of(
            "order_id", "url", "mime", "file_name", "upload_id");
    private static final List<String> CRITICAL_COLUMNS = List.of(
            "order_id", "report_id", "critical_text", "status", "reported_by",
            "reported_at", "confirmed_by", "confirmed_at", "cancelled_by", "cancelled_at");
    private static final List<String> IMAGE_COLUMNS = List.of(
            "report_id", "capture_file_id", "url", "number_no",
            "lesion_tag_name", "lesion_tag_color", "lesion_coord_x", "lesion_coord_y");
    private static final List<String> PDF_COLUMNS = List.of(
            "report_id", "version", "pdf_url", "archive_status", "trigger_source",
            "generated_by", "generated_time");
    private static final List<String> PRINT_COLUMNS = List.of(
            "report_id", "template_id", "pdf_url", "archive_status", "print_by", "print_time");

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void canonicalV7CreatesSixNeutralTables() {
        List<String> tables = List.of(
                "exam_report_document", "exam_capture_file",
                "exam_report_critical_value", "exam_report_image",
                "exam_report_pdf_version", "exam_report_print_log");
        for (String table : tables) {
            Integer found = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = ? "
                            + "AND table_name = ?", Integer.class,
                    KernelTestServerBootstrap.CORE_SCHEMA, table);
            assertEquals(1, found.intValue(), "kernel V7 must create " + table);
        }
    }

    @Test
    void canonicalShapesCarryBusinessColumnsPlusAuditBlock() {
        List<String> audit = List.of("deleted", "create_by", "create_time",
                "update_by", "update_time");
        assertShape("exam_report_document", DOCUMENT_COLUMNS.subList(0, 7),
                audit, DOCUMENT_COLUMNS.subList(7, DOCUMENT_COLUMNS.size()));
        assertShape("exam_capture_file", CAPTURE_COLUMNS.subList(0, 4),
                audit, CAPTURE_COLUMNS.subList(4, CAPTURE_COLUMNS.size()));
        assertShape("exam_report_critical_value", CRITICAL_COLUMNS.subList(0, 8),
                audit, CRITICAL_COLUMNS.subList(8, CRITICAL_COLUMNS.size()));
        assertShape("exam_report_image", IMAGE_COLUMNS.subList(0, 4), audit,
                IMAGE_COLUMNS.subList(4, IMAGE_COLUMNS.size()));
        assertShape("exam_report_pdf_version", PDF_COLUMNS, audit, List.of());
        assertShape("exam_report_print_log", PRINT_COLUMNS, audit, List.of());
    }

    private void assertShape(String table, List<String> before, List<String> audit,
            List<String> after) {
        List<String> expected = new java.util.ArrayList<>();
        expected.add("id");
        expected.addAll(before);
        expected.addAll(audit);
        expected.addAll(after);
        List<String> columns = jdbcTemplate.queryForList(
                "SELECT column_name FROM information_schema.columns WHERE table_schema = ? "
                        + "AND table_name = ? ORDER BY ordinal_position", String.class,
                KernelTestServerBootstrap.CORE_SCHEMA, table);
        assertEquals(expected, columns, table + " canonical V7 shape");
    }

    @Test
    void flywayRecordsKernelV7() {
        Integer rows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM " + KernelTestServerBootstrap.CORE_SCHEMA
                        + ".flyway_schema_history WHERE version IN ('7', '8')", Integer.class);
        assertEquals(2, rows, "the kernel ledger records canonical V7 + V8");
    }

    @Test
    void coreSchemaHasNoUsPrefixedTable() {
        Integer rows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = ? "
                        + "AND table_name LIKE 'us_%'", Integer.class,
                KernelTestServerBootstrap.CORE_SCHEMA);
        assertEquals(0, rows, "the neutral kernel schema must carry no us_ tables");
    }
}
