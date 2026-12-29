package org.birdbro.lumen.endo.report;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.birdbro.lumen.endo.EndoIntegrationTestBase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * V9 report menu/perms seed proof.
 *
 * @author birdbro
 */
class EndoReportSeedTests extends EndoIntegrationTestBase {

    private static final String WORKSTATION_SQL =
            "SELECT id FROM system.menu_info WHERE up_id = 0 AND type = 'W' "
            + "AND title = '内镜工作站' AND deleted = 0";
    private static final String REPORT_PAGE_SQL =
            "SELECT id FROM system.menu_info WHERE type = 'C' "
            + "AND component = 'endo/report/index' AND deleted = 0";
    private static final String WORKLIST_SQL =
            "SELECT id FROM system.menu_info WHERE type = 'C' "
            + "AND component = 'endo/worklist/index' AND deleted = 0";

    private static final String[] FAMILY = {
            "endo:report:enter", "endo:report:draft", "endo:report:submit",
            "endo:report:abandon", "endo:report:capture", "endo:report:paste",
            "endo:report:order", "endo:report:history"
    };

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void reportPageAndActionFamilySeedUnderTheEndoMenuChain() {
        Integer reportPageRows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM system.menu_info WHERE type = 'C' AND "
                + "component = 'endo/report/index' AND deleted = 0", Integer.class);
        assertEquals(1, reportPageRows.intValue(), "the report C page seeds exactly once");
        for (String perms : FAMILY) {
            Integer rows = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM system.menu_info WHERE type = 'F' AND perms = ? "
                    + "AND deleted = 0 AND up_id = (" + WORKLIST_SQL + ")", Integer.class,
                    perms);
            assertEquals(1, rows.intValue(), perms + " seeds exactly once under worklist");
        }
    }

    @Test
    void roleOneHoldsTheWholeReportMenuChain() {
        for (String anchor : Arrays.asList(
                "up_id = 0 AND type = 'W' AND title = '内镜工作站'",
                "type = 'C' AND component = 'endo/worklist/index'",
                "type = 'C' AND component = 'endo/report/index'")) {
            Integer granted = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM system.role_menu rm JOIN system.menu_info m "
                    + "ON m.id = rm.menu_id WHERE rm.role_id = 1 AND rm.deleted = 0 "
                    + "AND m.deleted = 0 AND m." + anchor, Integer.class);
            assertEquals(1, granted.intValue(), "role 1 holds the " + anchor + " node");
        }
        for (String perms : FAMILY) {
            Integer granted = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM system.role_menu rm JOIN system.menu_info m "
                    + "ON m.id = rm.menu_id WHERE rm.role_id = 1 AND rm.deleted = 0 "
                    + "AND m.deleted = 0 AND m.type = 'F' AND m.perms = ?", Integer.class,
                    perms);
            assertEquals(1, granted.intValue(), "role 1 holds " + perms);
        }
    }

    @Test
    void reExecutionIsARowCountNoOpAndPreservesOperatorEdits() throws Exception {
        List<Map<String, Object>> before = seedState();
        try {
            jdbcTemplate.update("UPDATE system.menu_info SET title = '进入报告X' "
                    + "WHERE type = 'F' AND perms = 'endo:report:enter' AND deleted = 0");
            reExecuteSeed();
            assertEquals(before, seedState(), "the V9 re-run must be a row-count no-op");
            String title = jdbcTemplate.queryForObject(
                    "SELECT title FROM system.menu_info WHERE type = 'F' AND perms = ? "
                    + "AND deleted = 0", String.class, "endo:report:enter");
            assertEquals("进入报告X", title, "the operator edit survives re-execution");
        } finally {
            jdbcTemplate.update("UPDATE system.menu_info SET title = '进入报告' "
                    + "WHERE type = 'F' AND perms = 'endo:report:enter' AND deleted = 0");
        }
    }

    @Test
    void missingWorkstationAnchorBreaksLoudly() throws Exception {
        try (Connection connection = openMigrationConnection()) {
            connection.setAutoCommit(false);
            try (Statement statement = connection.createStatement()) {
                statement.execute("UPDATE system.menu_info SET deleted = 1 "
                        + "WHERE up_id = 0 AND type = 'W' AND title = '内镜工作站'");
                SQLException failure = assertThrows(SQLException.class, () ->
                        statement.execute(migrationStatements(
                                "/db/migration/V9__endo_report_menu_seed.sql").get(0)));
                assertTrue(failure.getMessage().contains("division by zero"),
                        "the workstation anchor guard fails loudly");
            } finally {
                connection.rollback();
            }
        }
    }

    private List<Map<String, Object>> seedState() {
        return jdbcTemplate.queryForList(
                "SELECT (SELECT COUNT(*) FROM system.menu_info WHERE type = 'C' AND "
                + "component = 'endo/report/index' AND deleted = 0) AS page_rows, "
                + "(SELECT COUNT(*) FROM system.menu_info WHERE type = 'F' AND perms LIKE "
                + "'endo:report:%' AND deleted = 0 AND up_id = (" + WORKLIST_SQL
                + ")) AS button_rows, "
                + "(SELECT COUNT(*) FROM system.role_menu rm JOIN system.menu_info m ON "
                + "m.id = rm.menu_id WHERE rm.role_id = 1 AND rm.deleted = 0 AND m.deleted = 0 "
                + "AND ((m.type = 'W' AND m.title = '内镜工作站') OR m.component = "
                + "'endo/report/index' OR m.perms LIKE 'endo:report:%')) AS role_one_rows");
    }

    private void reExecuteSeed() throws SQLException {
        for (String sql : migrationStatements("/db/migration/V9__endo_report_menu_seed.sql")) {
            try (Connection connection = openMigrationConnection();
                 Statement statement = connection.createStatement()) {
                statement.execute(sql);
            }
        }
    }

    private static List<String> migrationStatements(String classPathFile) {
        try {
            String raw = new String(new ClassPathResource(classPathFile).getInputStream()
                    .readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            StringBuilder stripped = new StringBuilder();
            for (String line : raw.split("\n", -1)) {
                if (!line.trim().startsWith("--")) {
                    stripped.append(line).append('\n');
                }
            }
            return Arrays.stream(stripped.toString().split(";"))
                    .map(String::trim).filter(s -> !s.isEmpty())
                    .collect(java.util.stream.Collectors.toList());
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(classPathFile + " must stay on the classpath", e);
        }
    }

    private static Connection openMigrationConnection() throws SQLException {
        org.birdbro.lumen.endo.EndoTestEnv env = org.birdbro.lumen.endo.EndoTestEnv.load();
        Map<String, String> required = env.require(
                org.birdbro.lumen.endo.EndoTestEnv.PG_HOST,
                org.birdbro.lumen.endo.EndoTestEnv.PG_PORT,
                org.birdbro.lumen.endo.EndoTestEnv.PG_USER,
                org.birdbro.lumen.endo.EndoTestEnv.PG_PASSWORD);
        String database = env.optional(org.birdbro.lumen.endo.EndoTestEnv.DB,
                org.birdbro.lumen.endo.EndoTestEnv.DEFAULT_DB);
        return DriverManager.getConnection("jdbc:postgresql://"
                + required.get(org.birdbro.lumen.endo.EndoTestEnv.PG_HOST) + ":"
                + required.get(org.birdbro.lumen.endo.EndoTestEnv.PG_PORT) + "/" + database
                + "?currentSchema=endo,public", required.get(org.birdbro.lumen.endo.EndoTestEnv.PG_USER),
                required.get(org.birdbro.lumen.endo.EndoTestEnv.PG_PASSWORD));
    }
}
