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
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Patient-archive menu seed proof (patient-archive-correction-sev tasks 1.1; spec delta
 * patient-archive "Patient Archive Menu Seed", user ruling A 案 2026-12-02): the
 * migration seeds the THREE-LEVEL 数据 → 档案 → 患者档案 tree (the L1 root beside the
 * 系统/设置 roots, the L2 档案 group with a NULL path — the V5 group-directory idiom),
 * the admin role owns every seeded row, and re-executing the seed statements is a
 * row-count no-op (the AuthExamSettingSeedTests discipline — proven, not assumed).
 *
 * <p>Content-anchored throughout: the L1 root keys on type M + title 数据 + up_id 0,
 * the group on its parent + title, the page on its component
 * {@code system/patients/index} — ids are never hardcoded.</p>
 *
 * @author birdbro
 */
class PatientArchiveMenuSeedTests extends AuthIntegrationTestBase {

    /** The migration under proof (the path the replay proof reads back). */
    private static final String SEED_FILE = "/db/migration/V60__patient_archive_menu.sql";

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void dataRootAndArchiveGroupAndPageAreSeeded() {
        // the L1 数据 root sits beside the 系统/设置 roots
        Integer root = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM system.menu_info WHERE up_id = 0 AND type = 'M' "
                        + "AND title = '数据' AND deleted = 0", Integer.class);
        assertEquals(1, root.intValue(),
                "the 数据 root must sit at the top level beside the 系统/设置 roots");

        // the L2 档案 group hangs under 数据 with a NULL path (the group idiom)
        Map<String, Object> group = jdbcTemplate.queryForMap(
                "SELECT id, path FROM system.menu_info WHERE type = 'M' AND title = '档案' "
                        + "AND deleted = 0 AND up_id = (SELECT id FROM system.menu_info "
                        + "WHERE up_id = 0 AND type = 'M' AND title = '数据' AND deleted = 0)");
        assertNullPath(group, "the 档案 group must be a pure directory (path NULL)");

        // the L3 page rides the group with the ruled path/component/perms and the
        // FULL ancestor chain (TreeUtils orphan rule: page → 档案 → 数据)
        Map<String, Object> page = jdbcTemplate.queryForMap(
                "SELECT path, component, up_id FROM system.menu_info "
                        + "WHERE type = 'C' AND perms = 'patient:archive:list' AND deleted = 0");
        assertEquals("patients", page.get("path"),
                "the 患者档案 page must carry the ruled path");
        assertEquals("system/patients/index", page.get("component"),
                "the 患者档案 page must carry the ruled component");
        Map<String, Object> pageGroup = jdbcTemplate.queryForMap(
                "SELECT id, title, up_id FROM system.menu_info WHERE id = ? AND type = 'M' "
                        + "AND deleted = 0", page.get("up_id"));
        assertEquals("档案", pageGroup.get("title"),
                "the page must live under the 档案 group");
        Integer underRoot = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM system.menu_info WHERE id = ? AND up_id = 0 "
                        + "AND type = 'M' AND title = '数据' AND deleted = 0", Integer.class,
                pageGroup.get("up_id"));
        assertEquals(1, underRoot.intValue(),
                "the 档案 group must live directly under the 数据 root");
    }

    private void assertNullPath(Map<String, Object> row, String message) {
        assertTrue(row.get("path") == null, message);
    }

    @Test
    void adminRoleOwnsEverySeededRow() {
        for (String[] anchor : new String[][] {
                {"M", "数据"}, {"M", "档案"}, {"C", "患者档案"}}) {
            Integer granted = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM system.role_menu rm "
                            + "JOIN system.menu_info m ON m.id = rm.menu_id "
                            + "WHERE rm.role_id = 1 AND m.type = ? AND m.title = ? "
                            + "AND m.deleted = 0 AND rm.deleted = 0", Integer.class,
                    anchor[0], anchor[1]);
            assertEquals(1, granted.intValue(),
                    "the admin role must be auto-granted the " + anchor[1] + " row");
        }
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
                "SELECT (SELECT COUNT(*) FROM system.menu_info WHERE up_id = 0 AND type = 'M' "
                        + "AND title = '数据' AND deleted = 0) AS root_rows, "
                        + "(SELECT COUNT(*) FROM system.menu_info WHERE type = 'M' "
                        + "AND title = '档案' AND deleted = 0) AS group_rows, "
                        + "(SELECT COUNT(*) FROM system.menu_info WHERE type = 'C' "
                        + "AND perms = 'patient:archive:list' AND deleted = 0) AS page_rows, "
                        + "(SELECT COUNT(*) FROM system.role_menu rm "
                        + "JOIN system.menu_info m ON m.id = rm.menu_id "
                        + "WHERE rm.role_id = 1 AND m.title IN ('数据', '档案', '患者档案') "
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
     * remainder splits on semicolons (the kernel header discipline — comment lines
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
