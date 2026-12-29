package org.birdbro.lumen.us.report;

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

import org.birdbro.lumen.us.UsIntegrationTestBase;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Perms-seed proof for the report family (us-report-workflow-sev batch 1, task 1.5;
 * specs/exam-report "Report Perms Seed"): the {@code us:report:*} action family (8 F
 * nodes - enter/draft/submit/abandon, capture, paste, order, history) hangs under the
 * EXISTING 诊断 C page (component {@code us/worklist/index}, the V58/V60/V61 contract
 * key - never the shared perms, the V60 discipline), the seed carries DETERMINISTIC ids
 * (the migration's own contract - asserted here so the band stays stable), the admin
 * role holds the whole family on seed, and a re-execution is a row-count no-op that
 * NEVER overwrites operator edits (the {@code ON CONFLICT (id) DO NOTHING} ruling -
 * proven by mutating a title between runs and asserting the mutation survives).
 *
 * <p>The deterministic band 900-907 sits ABOVE every existing system.menu_info row
 * (live or soft-deleted - the shared server's ceiling was 118 at seed-authoring time,
 * verified 2026-12-03), and the migration's setval tails push the application-side
 * sequences past the band - the V15 explicit-id lesson (dead probe rows inside a seed
 * band) cannot recur above the ceiling.</p>
 *
 * @author birdbro
 */
class UsReportPermsSeedTests extends UsIntegrationTestBase {

    /** The 诊断 C page content anchor (the V58 seed contract key). */
    private static final String DIAGNOSIS_PAGE_SQL =
            "SELECT id FROM system.menu_info "
            + "WHERE type = 'C' AND component = 'us/worklist/index' AND deleted = 0";

    /** The seeded family: perms - deterministic id - title - sort, in seed order. */
    private static final String[][] FAMILY = {
            {"us:report:enter",    "900", "进入报告", "1"},
            {"us:report:draft",    "901", "保存草稿", "2"},
            {"us:report:submit",   "902", "提交报告", "3"},
            {"us:report:abandon",  "903", "放弃报告", "4"},
            {"us:report:capture",  "904", "采图",     "5"},
            {"us:report:paste",    "905", "贴图",     "6"},
            {"us:report:order",    "906", "图片排序", "7"},
            {"us:report:history",  "907", "历史对比", "8"}
    };

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void reportFamilyRidesTheDiagnosisPage() {
        Integer pageId = jdbcTemplate.queryForObject(DIAGNOSIS_PAGE_SQL, Integer.class);
        for (String[] node : FAMILY) {
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                    "SELECT id, title, sort FROM system.menu_info "
                    + "WHERE type = 'F' AND perms = ? AND deleted = 0 "
                    + "AND up_id = (" + DIAGNOSIS_PAGE_SQL + ")",
                    node[0]);
            assertEquals(1, rows.size(),
                    "exactly one live F node with perm " + node[0]
                    + " must hang under the 诊断 page");
            assertEquals(Integer.valueOf(node[1]), ((Number) rows.get(0).get("id")).intValue(),
                    "the " + node[0] + " node must keep its deterministic seed id " + node[1]);
            assertEquals(node[2], rows.get(0).get("title"),
                    "the " + node[0] + " node title must be " + node[2]);
            assertEquals(Integer.valueOf(node[3]), ((Number) rows.get(0).get("sort")).intValue(),
                    "the " + node[0] + " node sort must be " + node[3]);
        }
    }

    @Test
    void adminRoleHoldsTheReportFamily() {
        for (String[] node : FAMILY) {
            Integer granted = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM system.role_menu rm "
                    + "JOIN system.menu_info m ON m.id = rm.menu_id "
                    + "WHERE rm.role_id = 1 AND m.perms = ? AND m.deleted = 0 "
                    + "AND rm.deleted = 0",
                    Integer.class, node[0]);
            assertEquals(1, granted.intValue(),
                    "the admin role must hold the seeded node " + node[0]);
        }
    }

    @Test
    void reExecutionIsARowCountNoOpAndPreservesOperatorEdits() throws Exception {
        List<Map<String, Object>> before = seedState();
        try {
            // the operator edit: the enter node's title rewritten by hand (the exact
            // case ON CONFLICT (id) DO NOTHING must protect)
            jdbcTemplate.update("UPDATE system.menu_info SET title = '进入报告X' "
                    + "WHERE type = 'F' AND perms = 'us:report:enter' AND deleted = 0");

            reExecuteSeed();

            List<Map<String, Object>> after = seedState();
            assertEquals(before, after,
                    "re-running V63 must not add, remove, or change any menu/role row - "
                    + "and must not overwrite the operator's title edit");
            String editedTitle = jdbcTemplate.queryForObject(
                    "SELECT title FROM system.menu_info "
                    + "WHERE type = 'F' AND perms = 'us:report:enter' AND deleted = 0",
                    String.class);
            assertEquals("进入报告X", editedTitle,
                    "the operator's title edit must survive the seed re-execution");
        } finally {
            jdbcTemplate.update("UPDATE system.menu_info SET title = '进入报告' "
                    + "WHERE type = 'F' AND perms = 'us:report:enter' AND deleted = 0");
        }
    }

    // ===================== helpers =====================

    /** Row counts of the seed-owned menu rows + admin grants (the re-execution yardstick). */
    private List<Map<String, Object>> seedState() {
        return jdbcTemplate.queryForList(
                "SELECT (SELECT COUNT(*) FROM system.menu_info WHERE perms LIKE 'us:report:%' "
                + "AND deleted = 0) AS menu_rows, "
                + "(SELECT COUNT(*) FROM system.menu_info WHERE type = 'F' "
                + "AND perms LIKE 'us:report:%' AND deleted = 0 "
                + "AND up_id = (" + DIAGNOSIS_PAGE_SQL + ")) AS page_children, "
                + "(SELECT COUNT(*) FROM system.role_menu rm JOIN system.menu_info m "
                + "ON m.id = rm.menu_id WHERE rm.role_id = 1 AND m.perms LIKE 'us:report:%' "
                + "AND m.deleted = 0 AND rm.deleted = 0) AS admin_grants");
    }

    /** Re-executes every statement of the us report perms seed migration. */
    private void reExecuteSeed() throws SQLException {
        for (String sql : migrationStatements("/db/migration/V63__exam_report_document_perms_seed.sql")) {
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
        org.birdbro.lumen.us.UsTestEnv env = org.birdbro.lumen.us.UsTestEnv.load();
        Map<String, String> required = env.require(
                org.birdbro.lumen.us.UsTestEnv.PG_HOST,
                org.birdbro.lumen.us.UsTestEnv.PG_PORT,
                org.birdbro.lumen.us.UsTestEnv.PG_USER,
                org.birdbro.lumen.us.UsTestEnv.PG_PASSWORD);
        String database = env.optional(
                org.birdbro.lumen.us.UsTestEnv.DB, org.birdbro.lumen.us.UsTestEnv.DEFAULT_DB);
        String url = "jdbc:postgresql://" + required.get(org.birdbro.lumen.us.UsTestEnv.PG_HOST)
                + ":" + required.get(org.birdbro.lumen.us.UsTestEnv.PG_PORT) + "/" + database
                + "?currentSchema=us,public";
        return DriverManager.getConnection(url, required.get(org.birdbro.lumen.us.UsTestEnv.PG_USER),
                required.get(org.birdbro.lumen.us.UsTestEnv.PG_PASSWORD));
    }
}
