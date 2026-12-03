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
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Menu-seed proof for ledger V58 (us-worklist-web batch 1, task 1.2; specs/us-station
 * "Menu and Perms Seed" - the worklist scenario): the worklist C page (V58-seeded
 * 诊断列表, renamed 诊断 by the V61 ledger rename - user ruling 2026-12-02) joins the SAME
 * existing US workstation W node as the V3 登记 page (anchored by CONTENT - up_id 0 +
 * type W + title 超声工作站, the V22 contract keys; ids are never hardcoded) with
 * component {@code us/worklist/index}, path {@code worklist}, perm {@code us:order:list}
 * (the SHARED list-permission family - V58 adds no new perm and NO F button nodes),
 * sort 2, and the admin role holds the page plus the W ancestor. All assertions key on
 * CONTENT (component/title/path), never ids - the ruled V22/V32 CONTENT-guard
 * discipline. The page is anchored by its COMPONENT, not its perm: V58 reuses
 * {@code us:order:list}, so the perm alone now matches both C pages.
 *
 * <p>Re-execution proof (the patient-V2 discipline, the UsMenuSeedTests technique):
 * every V58 statement is guarded and re-runs as a row-count no-op on the live shared
 * schema - proven, not assumed, in its own test.</p>
 *
 * @author birdbro
 */
class UsWorklistMenuSeedTests extends UsIntegrationTestBase {

    /** The W-node content anchor (the V22 contract keys - never an assumed id). */
    private static final String W_ANCHOR_SQL =
            "SELECT id FROM system.menu_info "
            + "WHERE up_id = 0 AND type = 'W' AND title = '超声工作站' AND deleted = 0";

    /** The worklist page's unique content identity (the V58 contract key). */

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void worklistPageJoinsTheUsWorkstationTree() {
        Integer wCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM (" + W_ANCHOR_SQL + ") w", Integer.class);
        assertEquals(1, wCount.intValue(),
                "the US workstation W node must exist exactly once (the V22 anchor)");

        List<Map<String, Object>> page = jdbcTemplate.queryForList(
                "SELECT title, path, component, perms, sort FROM system.menu_info "
                + "WHERE type = 'C' AND component = 'us/worklist/index' AND deleted = 0 "
                + "AND up_id = (" + W_ANCHOR_SQL + ")");
        assertEquals(1, page.size(),
                "exactly one 诊断 C page must hang under the US workstation W node");
        assertEquals("诊断", page.get(0).get("title"),
                "the C page title is 诊断 (the V61 ledger rename, user ruling 2026-12-02 "
                + "- the V58-seeded 诊断列表 renamed for the menu-name uniformity)");
        assertEquals("worklist", page.get(0).get("path"), "the C page path is worklist");
        assertEquals("us/worklist/index", page.get(0).get("component"),
                "the C page component key is us/worklist/index");
        assertEquals("us:order:list", page.get(0).get("perms"),
                "the C page rides the SHARED us:order:list permission family (no new perm)");
        assertEquals(2, ((Number) page.get(0).get("sort")).intValue(),
                "the C page sort must be 2 (the registration page stays sort 1)");

        // The V58 seed itself adds NO F buttons (the scenario's no-F rule - no
        // us:order family ever hangs on the worklist page). The report workflow's
        // V63 perms seed (us-report-workflow-sev, specs/exam-report "Report Perms
        // Seed") later binds the us:report family under this page, so the live F
        // children must now carry ONLY that family - any other perms here is a
        // violation of the no-F rule as superseded.
        List<Map<String, Object>> fChildren = jdbcTemplate.queryForList(
                "SELECT perms FROM system.menu_info "
                + "WHERE type = 'F' AND deleted = 0 "
                + "AND up_id = (SELECT id FROM system.menu_info "
                + "WHERE type = 'C' AND component = 'us/worklist/index' AND deleted = 0)");
        for (Map<String, Object> child : fChildren) {
            String perms = String.valueOf(child.get("perms"));
            assertTrue(perms.startsWith("us:report:"),
                    "the 诊断 page carries ONLY the report workflow's F family (the V58 "
                    + "no-F rule stays for every other family), found: " + perms);
        }
    }

    @Test
    void adminRoleHoldsTheWorklistPageAndTheAncestor() {
        Integer pageGranted = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM system.role_menu rm "
                + "JOIN system.menu_info m ON m.id = rm.menu_id "
                + "WHERE rm.role_id = 1 AND m.type = 'C' "
                + "AND m.component = 'us/worklist/index' "
                + "AND m.deleted = 0 AND rm.deleted = 0", Integer.class);
        assertEquals(1, pageGranted.intValue(),
                "the admin role must hold the 诊断 C page");
        Integer wGranted = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM system.role_menu rm "
                + "JOIN system.menu_info m ON m.id = rm.menu_id "
                + "WHERE rm.role_id = 1 AND m.type = 'W' AND m.title = '超声工作站' "
                + "AND m.deleted = 0 AND rm.deleted = 0", Integer.class);
        assertEquals(1, wGranted.intValue(),
                "the admin role must hold the US workstation W ancestor (the V22 grant)");
    }

    @Test
    void reExecutionIsARowCountNoOp() throws Exception {
        List<Map<String, Object>> before = seedState();

        reExecuteSeed();

        List<Map<String, Object>> after = seedState();
        assertEquals(before, after,
                "re-running V58 must not add, remove, or change any menu/role row");
    }

    // ===================== helpers =====================

    /** Row counts of the V58-owned rows + the whole us family (the re-execution yardstick). */
    private List<Map<String, Object>> seedState() {
        return jdbcTemplate.queryForList(
                "SELECT (SELECT COUNT(*) FROM system.menu_info WHERE type = 'C' "
                + "AND component = 'us/worklist/index' AND deleted = 0) AS page_rows, "
                + "(SELECT COUNT(*) FROM system.menu_info WHERE perms LIKE 'us:order:%' "
                + "AND deleted = 0) AS family_menu_rows, "
                + "(SELECT COUNT(*) FROM system.role_menu rm JOIN system.menu_info m "
                + "ON m.id = rm.menu_id WHERE rm.role_id = 1 AND m.type = 'C' "
                + "AND m.component = 'us/worklist/index' "
                + "AND m.deleted = 0 AND rm.deleted = 0) AS admin_page_grants, "
                + "(SELECT COUNT(*) FROM system.role_menu rm JOIN system.menu_info m "
                + "ON m.id = rm.menu_id WHERE rm.role_id = 1 AND m.perms LIKE 'us:order:%' "
                + "AND m.deleted = 0 AND rm.deleted = 0) AS family_admin_grants");
    }

    /** Re-executes every statement of the V58 worklist menu seed migration. */
    private void reExecuteSeed() throws SQLException {
        for (String sql : migrationStatements("/db/migration/V58__us_worklist_menu_seed.sql")) {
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
