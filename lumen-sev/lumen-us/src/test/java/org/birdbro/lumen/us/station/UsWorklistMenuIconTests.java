package org.birdbro.lumen.us;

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

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Menu-icon proof for ledger V60 (user ask 2026-12-01, the lumen-system
 * V58__register_menu_icon.sql 登记 sibling): the V58-seeded 诊断 C page
 * (component {@code us/worklist/index}) carries icon {@code worklist} - the
 * BasicLayout MENU_ICON_BY_NAME key resolving to the EIS {@code icon-zhenduan}
 * stethoscope port ({@code DiagnosisIcon}). The V60 UPDATE guard keys the page's
 * CONTENT identity (component) - NEVER the shared {@code us:order:list} perm (both
 * US C pages ride it) and never the title (the live shared-DB row was renamed
 * 诊断列表 to 诊断 after the seed ran, 2026-12-01). All assertions key on CONTENT,
 * never ids - the ruled V22/V32 CONTENT-guard discipline.
 *
 * <p>Re-execution proof (the UsWorklistMenuSeedTests technique): the guarded UPDATE
 * re-runs as a row-count no-op on the live shared schema - proven, not assumed, in
 * its own test.</p>
 *
 * @author birdbro
 */
class UsWorklistMenuIconTests extends UsIntegrationTestBase {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void worklistPageCarriesTheWorklistIconAndTheRegisterSiblingIsUntouched() {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT component, icon FROM system.menu_info "
                + "WHERE type = 'C' AND component IN ('us/registration/index', "
                + "'us/worklist/index') AND deleted = 0 ORDER BY component");
        assertEquals(2, rows.size(), "both US C pages must exist (the V3 + V58 seeds)");
        assertEquals("us/registration/index", rows.get(0).get("component"));
        assertEquals("register", rows.get(0).get("icon"),
                "the 登记 C page keeps its own icon (a perms-keyed guard would clobber it)");
        assertEquals("us/worklist/index", rows.get(1).get("component"));
        assertEquals("worklist", rows.get(1).get("icon"),
                "the 诊断 C page carries icon 'worklist' (the EIS zhenduan rail glyph)");
    }

    @Test
    void reExecutionIsARowCountNoOp() throws Exception {
        List<Map<String, Object>> before = jdbcTemplate.queryForList(
                "SELECT id, icon, title, update_time FROM system.menu_info "
                + "WHERE type = 'C' AND component = 'us/worklist/index' AND deleted = 0");

        reExecuteIconUpdate();

        List<Map<String, Object>> after = jdbcTemplate.queryForList(
                "SELECT id, icon, title, update_time FROM system.menu_info "
                + "WHERE type = 'C' AND component = 'us/worklist/index' AND deleted = 0");
        assertEquals(before, after,
                "re-running V60 must not change the row (the guarded UPDATE skips patched rows)");
    }

    // ===================== helpers =====================

    /** Re-executes every statement of the V60 worklist menu icon migration. */
    private void reExecuteIconUpdate() throws SQLException {
        for (String sql : migrationStatements("/db/migration/V60__us_worklist_menu_icon.sql")) {
            try (Connection connection = openMigrationConnection();
                 Statement statement = connection.createStatement()) {
                statement.execute(sql);
            }
        }
    }

    /**
     * Every statement of one migration file: the {@code --} comment lines are stripped
     * first, then the remainder splits on semicolons (the UsSchemaMigrationTests
     * discipline - the strip-then-split the kernel header prescribes).
     */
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
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .collect(java.util.stream.Collectors.toList());
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(classPathFile + " must stay on the "
                    + "classpath for the re-execution proof", e);
        }
    }

    /** Plain-JDBC connection to the team test server's database (system-schema writes). */
    private static Connection openMigrationConnection() throws SQLException {
        UsTestEnv env = UsTestEnv.load();
        Map<String, String> required = env.require(
                UsTestEnv.PG_HOST, UsTestEnv.PG_PORT,
                UsTestEnv.PG_USER, UsTestEnv.PG_PASSWORD);
        String database = env.optional(UsTestEnv.DB, UsTestEnv.DEFAULT_DB);
        String url = "jdbc:postgresql://" + required.get(UsTestEnv.PG_HOST) + ":"
                + required.get(UsTestEnv.PG_PORT) + "/" + database
                + "?currentSchema=us,public";
        return DriverManager.getConnection(url, required.get(UsTestEnv.PG_USER),
                required.get(UsTestEnv.PG_PASSWORD));
    }
}
