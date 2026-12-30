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
    void tagColorDictionarySeedPinsDeterministicRows() {
        Integer catalogue = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM public.dict_catal WHERE id = 1038 "
                        + "AND name = '标记颜色' AND enable = 1 AND deleted = 0",
                Integer.class);
        assertEquals(1, catalogue.intValue(), "the tagColor catalogue seeds at id 1038");

        List<Integer> ids = jdbcTemplate.queryForList(
                "SELECT id FROM public.dict_detail WHERE ca_id = 1038 AND deleted = 0 "
                        + "ORDER BY id", Integer.class);
        List<Integer> codes = jdbcTemplate.queryForList(
                "SELECT code FROM public.dict_detail WHERE ca_id = 1038 AND deleted = 0 "
                        + "ORDER BY id", Integer.class);
        List<String> values = jdbcTemplate.queryForList(
                "SELECT value FROM public.dict_detail WHERE ca_id = 1038 AND deleted = 0 "
                        + "ORDER BY id", String.class);
        assertEquals(List.of(1038001, 1038002, 1038003, 1038004, 1038005, 1038006),
                ids, "tag-color detail ids are deterministic");
        assertEquals(List.of(103801, 103802, 103803, 103804, 103805, 103806),
                codes, "tag-color detail codes follow the catalogue family");
        assertEquals(List.of("BLUE", "GREEN", "AMBER", "CYAN", "PURPLE", "GOLD"),
                values, "tagColor carries the legacy plus new palette tokens");

        Integer extraRows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM public.dict_detail WHERE ca_id = 1038 "
                        + "AND deleted = 0", Integer.class);
        Integer redRows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM public.dict_detail WHERE ca_id = 1038 "
                        + "AND deleted = 0 AND value = 'RED'", Integer.class);
        Integer disabledRows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM public.dict_detail WHERE ca_id = 1038 "
                        + "AND deleted = 0 AND enable <> 1", Integer.class);
        assertEquals(6, extraRows.intValue(), "tagColor seeds exactly six rows");
        assertEquals(0, redRows.intValue(), "red stays outside the tag palette");
        assertEquals(0, disabledRows.intValue(), "every seeded tag color is enabled");
    }

    @Test
    void tagColorDictionaryRowsCarryChineseDisplayLabels() {
        List<String> tags = jdbcTemplate.queryForList(
                "SELECT COALESCE(tag, '') FROM public.dict_detail WHERE ca_id = 1038 "
                        + "AND deleted = 0 ORDER BY id", String.class);
        Integer blankLabels = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM public.dict_detail WHERE ca_id = 1038 "
                        + "AND deleted = 0 AND (tag IS NULL OR tag = '')", Integer.class);
        assertEquals(List.of("蓝", "绿", "琥珀", "青", "紫", "金"), tags,
                "tagColor display labels ride the V9 tag metadata column");
        assertEquals(0, blankLabels.intValue(), "every seeded tag color carries a label");
    }

    @Test
    void tagColorDictionaryLabelBackfillReExecutionIsARowCountNoOp() throws Exception {
        List<String> before = jdbcTemplate.queryForList(
                "SELECT COALESCE(tag, '') FROM public.dict_detail WHERE ca_id = 1038 "
                        + "AND deleted = 0 ORDER BY id", String.class);
        reExecuteSeed("/db/migration/V81__tag_color_dict_labels.sql");
        List<String> after = jdbcTemplate.queryForList(
                "SELECT COALESCE(tag, '') FROM public.dict_detail WHERE ca_id = 1038 "
                        + "AND deleted = 0 ORDER BY id", String.class);
        assertEquals(List.of("蓝", "绿", "琥珀", "青", "紫", "金"), before,
                "the Flyway-applied labels exist before the replay");
        assertEquals(before, after, "the V81 replay changes no label values");
    }

    @Test
    void tagColorDictionarySeedReExecutionIsARowCountNoOp() throws Exception {
        Integer beforeCatalogue = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM public.dict_catal WHERE id = 1038 "
                        + "AND name = '标记颜色' AND deleted = 0", Integer.class);
        Integer beforeDetails = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM public.dict_detail WHERE ca_id = 1038 "
                        + "AND deleted = 0", Integer.class);
        reExecuteSeed("/db/migration/V80__tag_color_dict.sql");
        Integer afterCatalogue = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM public.dict_catal WHERE id = 1038 "
                        + "AND name = '标记颜色' AND deleted = 0", Integer.class);
        Integer afterDetails = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM public.dict_detail WHERE ca_id = 1038 "
                        + "AND deleted = 0", Integer.class);
        assertEquals(Integer.valueOf(1), beforeCatalogue,
                "the Flyway-applied catalogue exists before the replay");
        assertEquals(Integer.valueOf(6), beforeDetails,
                "the Flyway-applied details exist before the replay");
        assertEquals(beforeCatalogue, afterCatalogue, "the V80 replay inserts no catalogue");
        assertEquals(beforeDetails, afterDetails, "the V80 replay inserts no details");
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
    void bodyMapMenuMergeReExecutionIsARowCountNoOp() throws Exception {
        Integer before = seedRowCount();
        reExecuteSeed("/db/migration/V79__body_map_menu_merge.sql");
        assertEquals(before, seedRowCount(), "the V79 re-run inserts nothing");
    }

    @Test
    void bodyMapButtonsMergeUnderExamBodyPage() {
        Integer retiredPage = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM system.menu_info "
                        + "WHERE component = 'setting/body-map/index'", Integer.class);
        assertEquals(0, retiredPage.intValue(),
                "the standalone body-map page must retire with its grants");
        Integer retiredGrants = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM system.role_menu rm JOIN system.menu_info m "
                        + "ON m.id = rm.menu_id WHERE m.component = 'setting/body-map/index'",
                Integer.class);
        assertEquals(0, retiredGrants.intValue(),
                "the standalone body-map page grants must retire");

        Integer examBodyPage = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM system.menu_info WHERE type = 'C' "
                        + "AND component = 'setting/exam-body/index' AND deleted = 0",
                Integer.class);
        assertEquals(1, examBodyPage.intValue(), "the exam-body C page anchors the merge");
        for (String perms : List.of("setting:bodymap:list", "setting:bodymap:create",
                "setting:bodymap:update", "setting:bodymap:delete")) {
            Integer button = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM system.menu_info f JOIN system.menu_info c "
                            + "ON c.id = f.up_id WHERE f.type = 'F' AND f.perms = ? "
                            + "AND f.deleted = 0 AND c.type = 'C' "
                            + "AND c.component = 'setting/exam-body/index' "
                            + "AND c.deleted = 0", Integer.class, perms);
            assertEquals(1, button.intValue(), perms + " seeds exactly once under exam-body");
            Integer granted = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM system.role_menu rm JOIN system.menu_info f "
                            + "ON f.id = rm.menu_id JOIN system.menu_info c ON c.id = f.up_id "
                            + "WHERE rm.role_id = 1 AND rm.deleted = 0 AND f.deleted = 0 "
                            + "AND f.type = 'F' AND f.perms = ? AND c.type = 'C' "
                            + "AND c.component = 'setting/exam-body/index' "
                            + "AND c.deleted = 0", Integer.class, perms);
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
