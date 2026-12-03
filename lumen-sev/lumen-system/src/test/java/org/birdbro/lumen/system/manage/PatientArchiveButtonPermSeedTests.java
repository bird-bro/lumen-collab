package org.birdbro.lumen.system.manage;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Patient-archive correction button-perm seed proof (patient-archive-page-sync,
 * user review 2026-12-03): the correction-sev design gated the write endpoints on
 * {@code patient:archive:update} (design D2) while its no-F non-goal left that perm
 * UNGRANTABLE - no menu row carried it and lumen keeps the explicit role_menu model
 * with no wildcard admin (the V15 header ruling), so the 修正档案 button stayed
 * invisible to every role and the PUT answered A0301. The V61 seed closes the
 * deadlock the V15 way: ONE F button node under the 患者档案 page + the role-1
 * auto-grant, content-anchored and re-runnable as a row-count no-op (the
 * PatientArchiveMenuSeedTests discipline - proven, not assumed).
 *
 * @author birdbro
 */
class PatientArchiveButtonPermSeedTests extends AuthIntegrationTestBase {

    /** The migration under proof (the path the replay proof reads back). */
    private static final String SEED_FILE = "/db/migration/V61__patient_archive_button_perm.sql";

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void correctionButtonNodeIsSeededUnderThePage() {
        // the F node carries exactly the ruled payload
        Map<String, Object> node = jdbcTemplate.queryForMap(
                "SELECT up_id, title FROM system.menu_info "
                        + "WHERE type = 'F' AND perms = 'patient:archive:update' AND deleted = 0");
        assertEquals("修正档案", node.get("title"),
                "the button node must carry the ruled verb label");
        // and hangs under the 患者档案 page (the lookup binds id = up_id AND the page
        // contract - no row means the anchor is broken)
        Map<String, Object> page = jdbcTemplate.queryForMap(
                "SELECT id, title FROM system.menu_info WHERE id = ? AND type = 'C' "
                        + "AND perms = 'patient:archive:list' AND deleted = 0", node.get("up_id"));
        assertEquals("患者档案", page.get("title"),
                "the F node must live under the 患者档案 page");
    }

    @Test
    void adminRoleOwnsTheButtonNode() {
        Integer granted = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM system.role_menu rm "
                        + "JOIN system.menu_info m ON m.id = rm.menu_id "
                        + "WHERE rm.role_id = 1 AND m.type = 'F' "
                        + "AND m.perms = 'patient:archive:update' "
                        + "AND m.deleted = 0 AND rm.deleted = 0", Integer.class);
        assertEquals(1, granted.intValue(),
                "the admin role must be auto-granted the 修正档案 button node");
    }

    @Test
    void reExecutionIsARowCountNoOp() throws SQLException {
        List<Map<String, Object>> before = seedState();

        reExecuteSeed();

        List<Map<String, Object>> after = seedState();
        assertEquals(before, after,
                "re-running the seed must not add, remove, or change any menu/role row");
    }

    /** Row counts of the seed-owned rows (the re-execution yardstick). */
    private List<Map<String, Object>> seedState() {
        return jdbcTemplate.queryForList(
                "SELECT (SELECT COUNT(*) FROM system.menu_info WHERE type = 'F' "
                        + "AND perms = 'patient:archive:update' AND deleted = 0) AS node_rows, "
                        + "(SELECT COUNT(*) FROM system.role_menu rm "
                        + "JOIN system.menu_info m ON m.id = rm.menu_id "
                        + "WHERE rm.role_id = 1 AND m.type = 'F' "
                        + "AND m.perms = 'patient:archive:update' "
                        + "AND m.deleted = 0 AND rm.deleted = 0) AS admin_grants");
    }

    /** Re-executes every statement of the seed migration (the split-on-semicolon discipline). */
    private void reExecuteSeed() throws SQLException {
        for (String sql : migrationStatements(SEED_FILE)) {
            try (Connection connection = openMigrationConnection();
                 Statement statement = connection.createStatement()) {
                statement.execute(sql);
            }
        }
    }

    /**
     * Every statement of one migration file: comment lines stripped first, then the
     * remainder splits on semicolons (the kernel header discipline - comment lines
     * carry NO semicolons).
     */
    private static List<String> migrationStatements(String classPathFile) {
        try {
            String raw = new String(new ClassPathResource(classPathFile).getInputStream()
                    .readAllBytes(), StandardCharsets.UTF_8);
            StringBuilder stripped = new StringBuilder();
            for (String line : raw.split("\n", -1)) {
                if (!line.trim().startsWith("--")) {
                    stripped.append(line).append('\n');
                }
            }
            return java.util.Arrays.stream(stripped.toString().split(";"))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .collect(java.util.stream.Collectors.toList());
        } catch (IOException e) {
            throw new UncheckedIOException(classPathFile + " must stay on the "
                    + "classpath for the re-execution proof", e);
        }
    }

    /** Plain-JDBC connection to the team test server's database (system-schema writes). */
    private static Connection openMigrationConnection() throws SQLException {
        AuthTestEnv env = AuthTestEnv.load();
        Map<String, String> required = env.require(
                AuthTestEnv.PG_HOST, AuthTestEnv.PG_PORT,
                AuthTestEnv.PG_USER, AuthTestEnv.PG_PASSWORD);
        String database = env.optional(AuthTestEnv.DB, AuthTestEnv.DEFAULT_DB);
        String url = "jdbc:postgresql://" + required.get(AuthTestEnv.PG_HOST) + ":"
                + required.get(AuthTestEnv.PG_PORT) + "/" + database
                + "?currentSchema=system,public";
        return DriverManager.getConnection(url, required.get(AuthTestEnv.PG_USER),
                required.get(AuthTestEnv.PG_PASSWORD));
    }
}
