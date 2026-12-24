package org.birdbro.lumen.system.setting;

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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Print-template schema + seed proof (report-print-template batch 1 tasks 1.1/1.7 -
 * spec deltas exam-setting "Print Template Columns" / "Print Template Menu and Perms
 * Seed"): the V64 tables land in the {@code system} schema with the GIN index and
 * the partial unique backstops (live type binding, live default), the deterministic
 * US default template ships with the US title, the 打印模板 page anchors under the
 * 报告配置 group by its perms contract (NEVER a title id - design D7) with the full
 * F-button family, role 1 owns every seeded row, the carry-over reaches roles
 * holding {@code setting:temp:list}, and re-execution is a row-count no-op.
 *
 * @author birdbro
 */
class PrintTemplateSeedTests extends SettingIntegrationTestBase {

    /** The migration under proof (the path the replay proof reads back). */
    private static final String SEED_FILE = "/db/migration/V64__print_template.sql";

    /** Audit tail every table carries (EntityBase columns, the ruled order). */
    private static final String[] AUDIT_TAIL = {
            "deleted", "create_by", "create_time", "update_by", "update_time"};

    private static final String[] TEMPLATE_COLUMNS = {
            "id", "name", "title", "config", "enable", "modality"};

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void tablesExistWithRuledColumnsAndBackstops() {
        // V68 single-select re-anchor (user ruling 2026-12-09): the binding lives on
        // the row - dict-1024 modality VALUE tokens, NULL = the 通用 fallback
        assertTableColumns("rep_print_template", TEMPLATE_COLUMNS);
        Integer dropped = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables "
                        + "WHERE table_schema = 'system' "
                        + "AND table_name = 'rep_print_template_modality'", Integer.class);
        assertEquals(0, dropped.intValue(),
                "the join table is gone (the V68 column replaces it)");

        assertTrue(hasIndex("rep_print_template", "rep_print_template_config_gin"),
                "the config jsonb carries its GIN index");
        assertTrue(hasIndex("rep_print_template", "rep_print_template_modality_live_uidx"),
                "modality is UNIQUE among LIVE rows (one template per exam type)");
        Integer nonPartial = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM pg_indexes WHERE schemaname = 'system' "
                        + "AND indexname = 'rep_print_template_modality_live_uidx' "
                        + "AND position('deleted = 0' in indexdef) = 0", Integer.class);
        assertEquals(0, nonPartial.intValue(),
                "the modality binding uniqueness must be PARTIAL (WHERE deleted = 0)");
        Integer defaultBackstop = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM pg_indexes WHERE schemaname = 'system' "
                        + "AND indexname = 'rep_print_template_live_default_uidx'",
                Integer.class);
        assertEquals(0, defaultBackstop.intValue(),
                "the default-flag backstop is gone (print-template-unbound-fallback)");

        Integer fk = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM pg_constraint con "
                        + "JOIN pg_class rel ON rel.oid = con.conrelid "
                        + "JOIN pg_namespace ns ON ns.oid = rel.relnamespace "
                        + "WHERE ns.nspname = 'system' AND rel.relname = 'rep_print_template' "
                        + "AND con.contype = 'f'", Integer.class);
        assertEquals(0, fk.intValue(),
                "rep_print_template must carry zero physical FKs - references are service-enforced");
    }

    @Test
    void seedUsTemplateShipsUnboundDeterministic() {
        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT name, title, enable, modality, "
                        + "config->>'version' AS version, "
                        + "jsonb_array_length(config->'strip'->'fields') AS flow_len "
                        + "FROM system.rep_print_template WHERE id = 1");
        assertEquals("标准版式", row.get("name"));
        assertEquals("超声检查报告单", row.get("title"),
                "the seeded template ships the US title");
        assertEquals(1, ((Number) row.get("enable")).intValue());
        assertEquals("1", row.get("version"), "the seed config is version 1");
        assertTrue(((Number) row.get("flow_len")).intValue() >= 9,
                "the seeded strip flow covers the fixed field set");
        assertNull(row.get("modality"),
                "the seed ships UNBOUND - it IS the 通用 fallback "
                        + "(print-template-unbound-fallback)");
    }

    @Test
    void menuPageAnchorsUnderReportConfigByPerms() {
        Map<String, Object> page = jdbcTemplate.queryForMap(
                "SELECT path, component, up_id FROM system.menu_info "
                        + "WHERE type = 'C' AND perms = 'setting:printTemp:list' "
                        + "AND deleted = 0");
        assertEquals("print-template", page.get("path"));
        assertEquals("setting/print-template/index", page.get("component"));
        Map<String, Object> group = jdbcTemplate.queryForMap(
                "SELECT title, up_id FROM system.menu_info WHERE id = ? AND type = 'M' "
                        + "AND deleted = 0", page.get("up_id"));
        assertEquals("报告配置", group.get("title"),
                "the page lives under the 报告配置 group");
        Integer underRoot = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM system.menu_info WHERE id = ? AND up_id = 0 "
                        + "AND type = 'M' AND title = '设置' AND deleted = 0",
                Integer.class, group.get("up_id"));
        assertEquals(1, underRoot.intValue(),
                "the group must live directly under the 设置 root");
    }

    @Test
    void buttonFamilySeededAndAdminGranted() {
        String[] perms = {"setting:printTemp:get", "setting:printTemp:save",
                "setting:printTemp:update", "setting:printTemp:delete",
                "setting:printTemp:bind", "setting:printTemp:renderer"};
        for (String perm : perms) {
            Integer button = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM system.menu_info WHERE type = 'F' "
                            + "AND perms = ? AND deleted = 0", Integer.class, perm);
            assertEquals(1, button.intValue(), "the F node must exist: " + perm);
            Integer granted = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM system.role_menu rm "
                            + "JOIN system.menu_info m ON m.id = rm.menu_id "
                            + "WHERE rm.role_id = 1 AND m.perms = ? AND m.deleted = 0 "
                            + "AND rm.deleted = 0", Integer.class, perm);
            assertEquals(1, granted.intValue(),
                    "the admin role must hold every family perm: " + perm);
        }
        Integer pageGrant = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM system.role_menu rm "
                        + "JOIN system.menu_info m ON m.id = rm.menu_id "
                        + "WHERE rm.role_id = 1 AND m.type = 'C' "
                        + "AND m.perms = 'setting:printTemp:list' "
                        + "AND m.deleted = 0 AND rm.deleted = 0", Integer.class);
        assertEquals(1, pageGrant.intValue(), "the admin role must own the page");
    }

    @Test
    void carryOverReachesSettingTempListHolders() throws SQLException {
        long ts = System.currentTimeMillis();
        String roleName = "ut打印角色_" + ts;
        try {
            jdbcTemplate.update(
                    "INSERT INTO system.role_info (name) VALUES (?)", roleName);
            Integer roleId = jdbcTemplate.queryForObject(
                    "SELECT id FROM system.role_info WHERE name = ? AND deleted = 0",
                    Integer.class, roleName);
            jdbcTemplate.update(
                    "INSERT INTO system.role_menu (role_id, menu_id) "
                            + "SELECT ?, id FROM system.menu_info "
                            + "WHERE type = 'C' AND perms = 'setting:temp:list' "
                            + "AND deleted = 0", roleId);
            Integer before = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM system.role_menu rm "
                            + "JOIN system.menu_info m ON m.id = rm.menu_id "
                            + "WHERE rm.role_id = ? AND m.perms = 'setting:printTemp:list' "
                            + "AND m.deleted = 0 AND rm.deleted = 0", Integer.class, roleId);

            reExecuteSeed();

            Integer after = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM system.role_menu rm "
                            + "JOIN system.menu_info m ON m.id = rm.menu_id "
                            + "WHERE rm.role_id = ? AND m.perms = 'setting:printTemp:list' "
                            + "AND m.deleted = 0 AND rm.deleted = 0", Integer.class, roleId);
            assertEquals(0, before.intValue(),
                    "the fixture role starts without the page");
            assertEquals(1, after.intValue(),
                    "a setting:temp:list holder gains the 打印模板 page (carry-over)");
        } finally {
            jdbcTemplate.update("DELETE FROM system.role_menu WHERE role_id IN ("
                    + "SELECT id FROM system.role_info WHERE name = ?)", roleName);
            jdbcTemplate.update("DELETE FROM system.role_info WHERE name = ?", roleName);
        }
    }

    @Test
    void reExecutionIsARowCountNoOp() throws SQLException {
        List<Map<String, Object>> before = seedState();
        reExecuteSeed();
        List<Map<String, Object>> after = seedState();
        assertEquals(before, after,
                "re-running the seed must not add, remove, or change any seeded row");
    }

    /** Row counts of the seed-owned rows (the re-execution yardstick). */
    private List<Map<String, Object>> seedState() {
        return jdbcTemplate.queryForList(
                "SELECT (SELECT COUNT(*) FROM system.menu_info WHERE type = 'C' "
                        + "AND perms = 'setting:printTemp:list' AND deleted = 0) AS page_rows, "
                        + "(SELECT COUNT(*) FROM system.menu_info WHERE type = 'F' "
                        + "AND perms LIKE 'setting:printTemp:%' AND perms <> "
                        + "'setting:printTemp:list' AND deleted = 0) AS button_rows, "
                        + "(SELECT COUNT(*) FROM system.role_menu rm "
                        + "JOIN system.menu_info m ON m.id = rm.menu_id "
                        + "WHERE rm.role_id = 1 AND m.perms LIKE 'setting:printTemp:%' "
                        + "AND m.deleted = 0 AND rm.deleted = 0) AS admin_grants, "
                        + "(SELECT COUNT(*) FROM system.rep_print_template "
                        + "WHERE id = 1) AS default_rows");
    }

    private void assertTableColumns(String table, String[] expected) {
        for (String column : expected) {
            Integer found = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM information_schema.columns "
                            + "WHERE table_schema = 'system' AND table_name = ? "
                            + "AND column_name = ?", Integer.class, table, column);
            assertEquals(1, found.intValue(),
                    "system." + table + " must carry column " + column);
        }
        Integer extras = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.columns "
                        + "WHERE table_schema = 'system' AND table_name = ? "
                        + "AND (column_name = ANY (?) OR column_name = ANY (?))",
                Integer.class, table, expected, AUDIT_TAIL);
        Integer total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.columns "
                        + "WHERE table_schema = 'system' AND table_name = ?",
                Integer.class, table);
        assertEquals(extras.intValue(), total.intValue(),
                "system." + table + " must carry EXACTLY the ruled columns + audit tail");
    }

    private boolean hasIndex(String table, String indexName) {
        Integer found = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM pg_indexes WHERE schemaname = 'system' "
                        + "AND tablename = ? AND indexname = ?", Integer.class, table,
                indexName);
        return found != null && found == 1;
    }

    private void reExecuteSeed() throws SQLException {
        for (String sql : migrationStatements(SEED_FILE)) {
            try (Connection connection = openMigrationConnection();
                 Statement statement = connection.createStatement()) {
                statement.execute(sql);
            }
        }
    }

    /**
     * Every statement of one migration file: comment lines stripped, split on ';'.
     * V64 additionally carries the print-template-unbound-fallback replay
     * adaptation: the is_default column and its backstop index it writes were
     * dropped by V67, and its rep_print_template_type table by V66 (the modality
     * re-anchor) - the frozen file replays with those constructs surgically
     * removed (exact-string edits - V64 is immutable history, never edited);
     * replaying them verbatim would resurrect dropped schema objects.
     */
    private static List<String> migrationStatements(String classPathFile) {
        try {
            String raw = new String(new ClassPathResource(classPathFile).getInputStream()
                    .readAllBytes(), StandardCharsets.UTF_8);
            if (SEED_FILE.equals(classPathFile)) {
                raw = raw
                        .replace("    is_default  integer      NOT NULL DEFAULT 0,\n", "")
                        .replace("CREATE UNIQUE INDEX IF NOT EXISTS "
                                        + "rep_print_template_live_default_uidx\n"
                                        + "    ON rep_print_template (is_default) "
                                        + "WHERE deleted = 0 AND is_default = 1;\n", "")
                        .replace("(id, name, title, config, is_default, enable)",
                                "(id, name, title, config, enable)")
                        .replace("       1, 1\n WHERE NOT EXISTS",
                                "       1\n WHERE NOT EXISTS")
                        .replace("CREATE TABLE IF NOT EXISTS rep_print_template_type (\n"
                                        + "    id          serial PRIMARY KEY,\n"
                                        + "    template_id integer      NOT NULL,\n"
                                        + "    type_id     integer      NOT NULL,\n"
                                        + "    deleted     integer      NOT NULL DEFAULT 0,\n"
                                        + "    create_by   integer,\n"
                                        + "    create_time timestamp,\n"
                                        + "    update_by   integer,\n"
                                        + "    update_time timestamp\n"
                                        + ");\n", "")
                        .replace("CREATE UNIQUE INDEX IF NOT EXISTS "
                                        + "rep_print_template_type_live_type_uidx\n"
                                        + "    ON rep_print_template_type (type_id) "
                                        + "WHERE deleted = 0;\n"
                                        + "CREATE INDEX IF NOT EXISTS "
                                        + "rep_print_template_type_template_idx\n"
                                        + "    ON rep_print_template_type (template_id);\n", "");
            }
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
        SettingTestEnv env = SettingTestEnv.load();
        Map<String, String> required = env.require(
                SettingTestEnv.PG_HOST, SettingTestEnv.PG_PORT,
                SettingTestEnv.PG_USER, SettingTestEnv.PG_PASSWORD);
        String database = env.optional(SettingTestEnv.DB, SettingTestEnv.DEFAULT_DB);
        String url = "jdbc:postgresql://" + required.get(SettingTestEnv.PG_HOST) + ":"
                + required.get(SettingTestEnv.PG_PORT) + "/" + database
                + "?currentSchema=system,public";
        return DriverManager.getConnection(url, required.get(SettingTestEnv.PG_USER),
                required.get(SettingTestEnv.PG_PASSWORD));
    }
}
