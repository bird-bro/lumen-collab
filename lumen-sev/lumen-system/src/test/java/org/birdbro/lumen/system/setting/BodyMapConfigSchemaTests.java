package org.birdbro.lumen.system.setting;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pins stage-D body-map config shapes and the setting menu seed.
 *
 * @author birdbro
 */
class BodyMapConfigSchemaTests extends SettingIntegrationTestBase {

    private static final List<String> MAP_COLUMNS = List.of(
            "id", "body_id", "image_url", "deleted", "create_by", "create_time",
            "update_by", "update_time");
    private static final List<String> TAG_COLUMNS = List.of(
            "id", "body_id", "tag_name", "tag_color", "coord_x", "coord_y",
            "sort_no", "deleted", "create_by", "create_time", "update_by",
            "update_time");

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void configTablesCarryTheExactShapes() {
        assertColumns("exam_body_map", MAP_COLUMNS);
        assertColumns("exam_body_lesion_tag", TAG_COLUMNS);
    }

    @Test
    void liveUniquenessIsPartialIndexBacked() {
        assertTrue(hasIndex("exam_body_map", "uk_exam_body_map_live"),
                "the base-map live 1:1 partial index must exist");
        assertTrue(hasIndex("exam_body_lesion_tag", "uk_exam_body_lesion_tag_live"),
                "the tag body+name live partial index must exist");
    }

    @Test
    void configTablesStayAtZeroPhysicalForeignKeys() {
        for (String table : List.of("exam_body_map", "exam_body_lesion_tag")) {
            Integer fk = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM pg_constraint con "
                            + "JOIN pg_class rel ON rel.oid = con.conrelid "
                            + "JOIN pg_namespace ns ON ns.oid = rel.relnamespace "
                            + "WHERE ns.nspname = 'system' AND rel.relname = ? "
                            + "AND con.contype = 'f'", Integer.class, table);
            assertEquals(0, fk.intValue(), table + " must have zero physical FKs");
        }
    }

    @Test
    void bodyMapSeedReExecutionIsARowCountNoOp() throws Exception {
        Integer before = seedRowCount();
        reExecuteSeed("/db/migration/V77__body_map_menu_seed.sql");
        assertEquals(before, seedRowCount(), "the V77 re-run inserts nothing");
    }

    @Test
    void bodyMapPageAndButtonsSeedExactlyOnceAndRoleOneHoldsThem() {
        Integer page = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM system.menu_info WHERE type = 'C' "
                        + "AND perms = 'setting:bodymap:list' AND deleted = 0",
                Integer.class);
        assertEquals(1, page.intValue(), "the body-map C page seeds exactly once");
        for (String perms : List.of("setting:bodymap:create", "setting:bodymap:update",
                "setting:bodymap:delete")) {
            Integer button = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM system.menu_info WHERE type = 'F' "
                            + "AND perms = ? AND deleted = 0", Integer.class, perms);
            assertEquals(1, button.intValue(), perms + " seeds exactly once");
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
                "SELECT COUNT(*) FROM system.menu_info WHERE deleted = 0 AND ((type = 'C' "
                        + "AND perms = 'setting:bodymap:list') OR (type = 'F' AND perms IN "
                        + "('setting:bodymap:create', 'setting:bodymap:update', "
                        + "'setting:bodymap:delete')))", Integer.class);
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
        for (String sql : java.util.Arrays.stream(stripped.toString().split(";"))
                .map(String::trim).filter(statement -> !statement.isEmpty())
                .toArray(String[]::new)) {
            try (java.sql.Connection connection = java.sql.DriverManager.getConnection(
                    "jdbc:postgresql://" + SettingTestEnv.load()
                            .require(SettingTestEnv.PG_HOST, SettingTestEnv.PG_PORT,
                                    SettingTestEnv.PG_USER, SettingTestEnv.PG_PASSWORD)
                            .get(SettingTestEnv.PG_HOST)
                            + ":" + SettingTestEnv.load().optional(SettingTestEnv.PG_PORT, null)
                            + "/" + SettingTestEnv.load().optional(SettingTestEnv.DB,
                                    SettingTestEnv.DEFAULT_DB),
                    SettingTestEnv.load().require(SettingTestEnv.PG_USER,
                            SettingTestEnv.PG_PASSWORD).get(SettingTestEnv.PG_USER),
                    SettingTestEnv.load().require(SettingTestEnv.PG_PASSWORD)
                            .get(SettingTestEnv.PG_PASSWORD));
                 java.sql.Statement statement = connection.createStatement()) {
                statement.execute(sql);
            }
        }
    }

    private void assertColumns(String table, List<String> expected) {
        List<String> columns = jdbcTemplate.queryForList(
                "SELECT column_name FROM information_schema.columns "
                        + "WHERE table_schema = 'system' AND table_name = ? "
                        + "ORDER BY ordinal_position", String.class, table);
        assertEquals(expected, columns, "system." + table + " shape");
    }

    private boolean hasIndex(String table, String indexName) {
        Integer found = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM pg_indexes WHERE schemaname = 'system' "
                        + "AND tablename = ? AND indexname = ?", Integer.class,
                table, indexName);
        return found != null && found == 1;
    }
}
