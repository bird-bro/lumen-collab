package org.birdbro.lumen.us.report;

import java.sql.SQLException;
import java.util.Arrays;
import java.util.UUID;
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
 * index lands on {@code exam_report_document.content}, the paste idempotence pair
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
    void neutralRenameMigrationPreservesOneRowPerTable() throws Exception {
        String scratch = "us_rename_" + UUID.randomUUID().toString().substring(0, 8);
        List<String> oldTables = Arrays.asList("us_report", "us_capture_file",
                "us_report_critical_value", "us_report_image",
                "us_report_pdf_version", "us_report_print_log");
        List<String> neutralTables = Arrays.asList("exam_report_document",
                "exam_capture_file", "exam_report_critical_value", "exam_report_image",
                "exam_report_pdf_version", "exam_report_print_log");
        try {
            try (java.sql.Connection create = openSchemaConnection(null);
                 java.sql.Statement statement = create.createStatement()) {
                statement.execute("CREATE SCHEMA " + scratch);
            }
            for (String table : oldTables) {
                try (java.sql.Connection connection = openSchemaConnection(scratch);
                     java.sql.Statement statement = connection.createStatement()) {
                    statement.execute("CREATE TABLE " + table + " (id serial PRIMARY KEY, "
                            + "marker varchar(32))");
                    statement.execute("INSERT INTO " + table
                            + " (marker) VALUES ('v80-preserved')");
                }
            }
            for (String sql : migrationStatements("/db/migration/V80__report_tables_neutral_rename.sql")) {
                try (java.sql.Connection connection = openSchemaConnection(scratch);
                     java.sql.Statement statement = connection.createStatement()) {
                    statement.execute(sql);
                }
            }
            for (String table : neutralTables) {
                try (java.sql.Connection connection = openSchemaConnection(scratch);
                     java.sql.Statement statement = connection.createStatement();
                     var found = statement.executeQuery("SELECT COUNT(*) FROM " + table
                             + " WHERE marker = 'v80-preserved'")) {
                    found.next();
                    assertEquals(1, found.getInt(1), table + " preserved its row");
                }
            }
        } finally {
            try (java.sql.Connection drop = openSchemaConnection(null);
                 java.sql.Statement statement = drop.createStatement()) {
                statement.execute("DROP SCHEMA IF EXISTS " + scratch + " CASCADE");
            }
        }
    }

    @Test
    void reportTablesExist() {
        for (String table : Arrays.asList("exam_report_document", "exam_report_image", "exam_capture_file")) {
            Integer found = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM information_schema.tables "
                    + "WHERE table_schema = 'us' AND table_name = ?",
                    Integer.class, table);
            assertEquals(1, found.intValue(), "table us." + table + " must exist");
        }
    }

    @Test
    void everyTableCarriesBusinessColumnsAndAuditBlockExactly() {
        assertColumns("exam_report_document", US_REPORT_COLUMNS,
                // the additive anchors ride APPENDED LAST (the ALTER shape)
                "rep_temp_id", "record_by", "sketch_url", "scope_device_id",
                "scope_device_text", "item_ids", "report_id");
        assertColumns("exam_report_image", US_REPORT_IMAGE_COLUMNS,
                // the stage-D tag snapshot columns also append after audit
                "lesion_tag_name", "lesion_tag_color", "lesion_coord_x",
                "lesion_coord_y");
        assertColumns("exam_capture_file", US_CAPTURE_FILE_COLUMNS,
                // the video upload rides APPENDED LAST (the ALTER shape, 1cfb3bf)
                "upload_id");
    }

    @Test
    void reportIdAnchorIsUniqueOnTheReportInstance() {
        // V82 dropped the 1:1 order_id UNIQUE; V83 anchored each document row to one
        // status row via uk_exam_report_document_report (report_id).
        List<String> uniqueDefs = jdbcTemplate.queryForList(
                "SELECT indexdef FROM pg_indexes WHERE schemaname = 'us' "
                + "AND tablename = 'exam_report_document' AND indexdef LIKE '%UNIQUE%'",
                String.class);
        assertTrue(uniqueDefs.stream().anyMatch(def -> def.contains("report_id")),
                "exam_report_document must carry a UNIQUE index over report_id (V83 row link): "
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
        for (String table : Arrays.asList("exam_report_document", "exam_report_image", "exam_capture_file")) {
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

    private static List<String> migrationStatements(String classPathFile) throws java.io.IOException {
        String raw = new String(new org.springframework.core.io.ClassPathResource(classPathFile)
                .getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        StringBuilder stripped = new StringBuilder();
        for (String line : raw.split("\n", -1)) {
            if (!line.trim().startsWith("--")) {
                stripped.append(line).append('\n');
            }
        }
        List<String> statements = new java.util.ArrayList<>();
        for (String statement : stripped.toString().split(";")) {
            if (!statement.trim().isEmpty()) {
                statements.add(statement.trim());
            }
        }
        return statements;
    }

    private static java.sql.Connection openSchemaConnection(String schema) throws SQLException {
        org.birdbro.lumen.us.UsTestEnv env = org.birdbro.lumen.us.UsTestEnv.load();
        java.util.Map<String, String> required = env.require(
                org.birdbro.lumen.us.UsTestEnv.PG_HOST, org.birdbro.lumen.us.UsTestEnv.PG_PORT,
                org.birdbro.lumen.us.UsTestEnv.PG_USER, org.birdbro.lumen.us.UsTestEnv.PG_PASSWORD);
        String database = env.optional(org.birdbro.lumen.us.UsTestEnv.DB,
                org.birdbro.lumen.us.UsTestEnv.DEFAULT_DB);
        String url = "jdbc:postgresql://" + required.get(org.birdbro.lumen.us.UsTestEnv.PG_HOST)
                + ":" + required.get(org.birdbro.lumen.us.UsTestEnv.PG_PORT) + "/" + database
                + "?currentSchema=" + (schema == null ? "public" : schema) + ",public";
        return java.sql.DriverManager.getConnection(url, required.get(org.birdbro.lumen.us.UsTestEnv.PG_USER),
                required.get(org.birdbro.lumen.us.UsTestEnv.PG_PASSWORD));
    }
}
