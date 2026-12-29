package org.birdbro.lumen.endo.report;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.birdbro.lumen.endo.EndoIntegrationTestBase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pins stage-D endo ledger shapes: kernel anchors, pathology table and button seed.
 *
 * @author birdbro
 */
class EndoSpecialContentSchemaTests extends EndoIntegrationTestBase {

    private static final List<String> DOCUMENT_TAIL = List.of(
            "sketch_url", "scope_device_id", "scope_device_text");
    private static final List<String> IMAGE_TAIL = List.of(
            "lesion_tag_name", "lesion_tag_color", "lesion_coord_x", "lesion_coord_y");
    private static final List<String> PATHOLOGY_COLUMNS = List.of(
            "id", "report_id", "pathology_no", "biopsy_site", "patho_finding",
            "patho_impression", "hp", "hbsag", "hcv_ab", "hiv_ab", "tp_ab",
            "backfill_by", "backfill_at", "deleted", "create_by", "create_time",
            "update_by", "update_time");

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void kernelAnchorsExistOnEndoSchema() {
        assertColumns("exam_report_document", DOCUMENT_TAIL);
        assertColumns("exam_report_image", IMAGE_TAIL);
    }

    @Test
    void pathologyTableCarriesTheExactShapeAndLiveUniqueIndex() {
        List<String> columns = jdbcTemplate.queryForList(
                "SELECT column_name FROM information_schema.columns "
                        + "WHERE table_schema = 'endo' AND table_name = "
                        + "'exam_report_pathology' ORDER BY ordinal_position", String.class);
        assertEquals(PATHOLOGY_COLUMNS, columns, "endo pathology canonical shape");
        assertTrue(hasIndex("exam_report_pathology", "uk_exam_report_pathology_live"),
                "the pathology live 1:1 partial unique index must exist");
    }

    @Test
    void endoTablesStayAtZeroPhysicalForeignKeys() {
        for (String table : List.of("exam_report_document", "exam_report_image",
                "exam_report_pathology")) {
            Integer fk = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM pg_constraint con "
                            + "JOIN pg_class rel ON rel.oid = con.conrelid "
                            + "JOIN pg_namespace ns ON ns.oid = rel.relnamespace "
                            + "WHERE ns.nspname = 'endo' AND rel.relname = ? "
                            + "AND con.contype = 'f'", Integer.class, table);
            assertEquals(0, fk.intValue(), table + " must have zero physical FKs");
        }
    }

    @Test
    void stageDSeedReExecutionIsARowCountNoOp() throws Exception {
        Integer before = seedRowCount();
        reExecuteSeed("/db/migration/V13__endo_pathology_menu_seed.sql");
        assertEquals(before, seedRowCount(), "the V13 re-run inserts nothing");
    }

    @Test
    void stageDButtonsSeedExactlyOnceAndRoleOneHoldsThem() {
        for (String perms : List.of("endo:report:pathology", "endo:report:backfill")) {
            Integer rows = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM system.menu_info WHERE type = 'F' "
                            + "AND perms = ? AND deleted = 0", Integer.class, perms);
            assertEquals(1, rows.intValue(), perms + " seeds exactly once");
            Integer granted = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM system.role_menu rm JOIN system.menu_info m "
                            + "ON m.id = rm.menu_id WHERE rm.role_id = 1 "
                            + "AND rm.deleted = 0 AND m.deleted = 0 "
                            + "AND m.type = 'F' AND m.perms = ?", Integer.class, perms);
            assertEquals(1, granted.intValue(), "role 1 holds " + perms);
        }
    }

    private Integer seedRowCount() {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM system.menu_info WHERE type = 'F' "
                        + "AND perms IN ('endo:report:pathology', 'endo:report:backfill') "
                        + "AND deleted = 0", Integer.class);
    }

    private void reExecuteSeed(String classPathFile) throws Exception {
        String raw = new String(new org.springframework.core.io.ClassPathResource(classPathFile)
                .getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        StringBuilder stripped = new StringBuilder();
        for (String line : raw.split("\n", -1)) {
            if (!line.trim().startsWith("--")) {
                stripped.append(line).append('\n');
            }
        }
        for (String sql : Arrays.stream(stripped.toString().split(";"))
                .map(String::trim).filter(statement -> !statement.isEmpty())
                .toArray(String[]::new)) {
            try (java.sql.Connection connection = java.sql.DriverManager.getConnection(
                    "jdbc:postgresql://" + org.birdbro.lumen.endo.EndoTestEnv.load()
                            .require(org.birdbro.lumen.endo.EndoTestEnv.PG_HOST,
                                    org.birdbro.lumen.endo.EndoTestEnv.PG_PORT,
                                    org.birdbro.lumen.endo.EndoTestEnv.PG_USER,
                                    org.birdbro.lumen.endo.EndoTestEnv.PG_PASSWORD)
                            .get(org.birdbro.lumen.endo.EndoTestEnv.PG_HOST)
                            + ":" + org.birdbro.lumen.endo.EndoTestEnv.load()
                            .optional(org.birdbro.lumen.endo.EndoTestEnv.PG_PORT, null)
                            + "/" + org.birdbro.lumen.endo.EndoTestEnv.load()
                            .optional(org.birdbro.lumen.endo.EndoTestEnv.DB,
                                    org.birdbro.lumen.endo.EndoTestEnv.DEFAULT_DB),
                    org.birdbro.lumen.endo.EndoTestEnv.load()
                            .require(org.birdbro.lumen.endo.EndoTestEnv.PG_USER,
                                    org.birdbro.lumen.endo.EndoTestEnv.PG_PASSWORD)
                            .get(org.birdbro.lumen.endo.EndoTestEnv.PG_USER),
                    org.birdbro.lumen.endo.EndoTestEnv.load()
                            .require(org.birdbro.lumen.endo.EndoTestEnv.PG_PASSWORD)
                            .get(org.birdbro.lumen.endo.EndoTestEnv.PG_PASSWORD));
                 java.sql.Statement statement = connection.createStatement()) {
                statement.execute(sql);
            }
        }
    }

    private void assertColumns(String table, List<String> tail) {
        for (String column : tail) {
            Integer found = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM information_schema.columns "
                            + "WHERE table_schema = 'endo' AND table_name = ? "
                            + "AND column_name = ?", Integer.class, table, column);
            assertEquals(1, found.intValue(), "endo." + table + " must add " + column);
        }
    }

    private boolean hasIndex(String table, String indexName) {
        Integer found = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM pg_indexes WHERE schemaname = 'endo' "
                        + "AND tablename = ? AND indexname = ?", Integer.class,
                table, indexName);
        return found != null && found == 1;
    }
}
