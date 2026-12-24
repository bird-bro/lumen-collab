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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * V63 one-shot content migration proof (rep-temp-content-v3 task 1.2; spec delta
 * exam-setting "Content v3 One-Shot Migration"): a SQL-inserted v2 row re-runs the
 * V63 statement verbatim and the rebuild converts every v2 content row to the v3
 * measurement skeleton - the global {@code content.impression} restored into the
 * impression COLUMN (a NULL or missing content.impression never wipes a filled
 * column - the hand-aligned demo-row convergence), the {@code finding} column left
 * untouched (the per-section findings die with the v2 shape - nothing to restore),
 * every section finding key and the top-level impression key stripped, section order
 * kept (WITH ORDINALITY), and every measure object verbatim. Simple (content NULL)
 * and directory rows are untouched, and replay over v3 rows is a byte-identical
 * no-op (the version=2 guard skips v3 rows).
 *
 * <p>Shared long-lived database: the fixture row is timestamped under the
 * sweep-registered 「ut模板」 prefix family and hard-deleted afterwards
 * (user ruling 2026-11-07).</p>
 *
 * @author birdbro
 */
class RepTempContentV3MigrationTests extends SettingIntegrationTestBase {

    private static final String MIGRATION = "/db/migration/V63__rep_temp_content_v3.sql";

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /**
     * The v2 content fixture: 3 sections (finding-bearing measures, an empty array,
     * a bare null-measures section) + the global impression - every stripping rule
     * in one document.
     */
    private static final String V2_CONTENT = "{\"version\":2,\"sections\":[{"
            + "\"name\":\"心脏\",\"finding\":\"节内所见文本\",\"measures\":["
            + "{\"code\":\"AO\",\"label\":\"主动脉根部内径\",\"unit\":\"mm\",\"normal\":{\"kind\":\"range\",\"min\":21,\"max\":37}},"
            + "{\"code\":\"LAD\",\"label\":\"冠状动脉左前降支\",\"unit\":null,\"normal\":null}]},"
            + "{\"name\":\"肝脏\",\"finding\":null,\"measures\":[]},"
            + "{\"name\":\"裸节\",\"finding\":\"裸节所见\",\"measures\":null}],"
            + "\"impression\":\"肝胆胰脾肾声像图未见明显异常\"}";

    /** The v2 section array verbatim (the measures byte-equality anchor). */
    private static final String V2_MEASURES = "[{\"code\":\"AO\",\"label\":\"主动脉根部内径\","
            + "\"unit\":\"mm\",\"normal\":{\"kind\":\"range\",\"min\":21,\"max\":37}},"
            + "{\"code\":\"LAD\",\"label\":\"冠状动脉左前降支\",\"unit\":null,\"normal\":null}]";

    @Test
    void migrationConvertsV2RowToV3WithTheImpressionRestored() throws Exception {
        long ts = System.currentTimeMillis();
        int temp = insertV2Row("ut模板_v3迁移_" + ts, V2_CONTENT, null, null);

        // Re-run the V63 statement verbatim (the V47 replay discipline: conversion
        // is proven, not assumed).
        runMigrationStatements();

        Map<String, Object> stored = jdbcTemplate.queryForMap(
                "SELECT content->>'version' AS version, finding, impression, "
                        + "jsonb_exists(content, 'impression') AS has_impression "
                        + "FROM system.rep_temp WHERE id = ?", temp);
        assertEquals("3", stored.get("version"), "the migrated row must be version 3");
        assertEquals("肝胆胰脾肾声像图未见明显异常", stored.get("impression"),
                "the global impression must restore into the column");
        assertNull(stored.get("finding"),
                "the finding column stays untouched (v2 rows carry it NULL and the "
                        + "per-section findings die with the v2 shape)");
        assertFalse((Boolean) stored.get("has_impression"),
                "the retired top-level impression key must be stripped");

        // Sections in order, no finding keys, measures byte-identical.
        assertEquals(java.util.Arrays.asList("心脏", "肝脏", "裸节"),
                jdbcTemplate.queryForList(
                        "SELECT s.el->>'name' FROM jsonb_array_elements("
                                + "(SELECT content->'sections' FROM system.rep_temp "
                                + "WHERE id = ?)) WITH ORDINALITY AS s(el, ord) "
                                + "ORDER BY ord", String.class, temp),
                "the section order must survive the rebuild");
        Integer findingKeys = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM jsonb_array_elements("
                        + "(SELECT content->'sections' FROM system.rep_temp WHERE id = ?)) "
                        + "AS s(el) WHERE jsonb_exists(s.el, 'finding')", Integer.class, temp);
        assertEquals(0, findingKeys.intValue(),
                "every section finding key must be stripped");
        Boolean measuresVerbatim = jdbcTemplate.queryForObject(
                "SELECT content->'sections'->0->'measures' = CAST(? AS jsonb) "
                        + "FROM system.rep_temp WHERE id = ?",
                Boolean.class, V2_MEASURES, temp);
        assertTrue(measuresVerbatim,
                "the measures must ride verbatim (jsonb value equality - the normal "
                        + "union objects included; jsonb canonical key order makes the "
                        + "::text bytes meaningless)");

        // Structural edges: [] measures stays an array, null measures stays null.
        String empty = jdbcTemplate.queryForObject(
                "SELECT jsonb_typeof(content->'sections'->1->'measures') "
                        + "FROM system.rep_temp WHERE id = ?", String.class, temp);
        assertEquals("array", empty, "an empty measures array must survive as an array");
        String bare = jdbcTemplate.queryForObject(
                "SELECT content->'sections'->2->>'measures' "
                        + "FROM system.rep_temp WHERE id = ?", String.class, temp);
        assertNull(bare, "a null measures list must survive as null");

        hardDelete(temp);
    }

    @Test
    void missingContentImpressionNeverWipesAFilledColumn() throws Exception {
        // The hand-aligned demo-row shape: content already v3-shaped with version 2
        // and NO impression key while the impression COLUMN carries the prose - the
        // rebuild must keep it (a missing source leaves the column as it stands).
        long ts = System.currentTimeMillis();
        String stripped = "{\"version\":2,\"sections\":[{"
                + "\"name\":\"心脏\",\"measures\":[{\"code\":\"AO\",\"label\":\"主动脉\","
                + "\"unit\":\"mm\",\"normal\":null}]}]}";
        int temp = insertV2Row("ut模板_v3迁移列_" + ts, stripped, "已填所见", "已填意见");

        runMigrationStatements();

        Map<String, Object> stored = jdbcTemplate.queryForMap(
                "SELECT content->>'version' AS version, finding, impression "
                        + "FROM system.rep_temp WHERE id = ?", temp);
        assertEquals("3", stored.get("version"), "the version converges to 3");
        assertEquals("已填意见", stored.get("impression"),
                "a missing content.impression must NOT wipe the filled column");
        assertEquals("已填所见", stored.get("finding"),
                "the finding column is never touched");

        hardDelete(temp);
    }

    @Test
    void simpleAndDirectoryRowsAreUntouched() throws Exception {
        long ts = System.currentTimeMillis();
        int prose = insertProseRow("ut模板_v3迁移散文_" + ts);
        int folder = insertFolderRow("ut模板目录_v3迁移_" + ts);

        runMigrationStatements();

        Map<String, Object> proseRow = jdbcTemplate.queryForMap(
                "SELECT content, finding, impression FROM system.rep_temp WHERE id = ?",
                prose);
        assertNull(proseRow.get("content"), "a simple row's content stays NULL");
        assertEquals("散文所见", proseRow.get("finding"), "the prose pair stays");
        assertEquals("散文意见", proseRow.get("impression"), "the prose pair stays");
        Map<String, Object> folderRow = jdbcTemplate.queryForMap(
                "SELECT content, finding, impression FROM system.rep_temp WHERE id = ?",
                folder);
        assertNull(folderRow.get("content"), "a directory row's content stays NULL");

        hardDelete(prose);
        hardDelete(folder);
    }

    @Test
    void migrationReplayIsANoOpOverV3Rows() throws Exception {
        long ts = System.currentTimeMillis();
        int temp = insertV2Row("ut模板_v3迁移重放_" + ts, V2_CONTENT, null, null);
        runMigrationStatements();
        Map<String, Object> afterFirst = jdbcTemplate.queryForMap(
                "SELECT content::text AS content_text, finding, impression "
                        + "FROM system.rep_temp WHERE id = ?", temp);

        // Replay: the version=2 guard must skip the now-v3 row byte-for-byte.
        runMigrationStatements();
        Map<String, Object> afterSecond = jdbcTemplate.queryForMap(
                "SELECT content::text AS content_text, finding, impression "
                        + "FROM system.rep_temp WHERE id = ?", temp);
        assertEquals(afterFirst.get("content_text"), afterSecond.get("content_text"),
                "the replay must not touch a v3 row's content");
        assertEquals(afterFirst.get("finding"), afterSecond.get("finding"),
                "the replay must not touch the finding column");
        assertEquals(afterFirst.get("impression"), afterSecond.get("impression"),
                "the replay must not touch the impression column");

        hardDelete(temp);
    }

    // ===================== helpers =====================

    /**
     * Direct SQL fixture: the v2 shape is rejected by the API after this change, so
     * the migration's input rows ride raw INSERTs (the V47 discipline).
     */
    private int insertV2Row(String name, String content, String finding,
            String impression) {
        jdbcTemplate.update(
                "INSERT INTO system.rep_temp (type, owner_uid, modality, flag, name, "
                        + "finding, impression, content) "
                        + "VALUES (1, NULL, 'CT', 1, ?, CAST(? AS text), CAST(? AS text), "
                        + "CAST(? AS jsonb))",
                name, finding, impression, content);
        return jdbcTemplate.queryForObject(
                "SELECT id FROM system.rep_temp WHERE name = ?", Integer.class, name);
    }

    /** A simple (prose) row: content NULL, the pair filled. */
    private int insertProseRow(String name) {
        jdbcTemplate.update(
                "INSERT INTO system.rep_temp (type, owner_uid, modality, flag, name, "
                        + "finding, impression) "
                        + "VALUES (1, NULL, 'CT', 1, ?, '散文所见', '散文意见')", name);
        return jdbcTemplate.queryForObject(
                "SELECT id FROM system.rep_temp WHERE name = ?", Integer.class, name);
    }

    /** A directory row: flag=0, no prose, no content. */
    private int insertFolderRow(String name) {
        jdbcTemplate.update(
                "INSERT INTO system.rep_temp (type, owner_uid, modality, flag, name) "
                        + "VALUES (1, NULL, 'CT', 0, ?)", name);
        return jdbcTemplate.queryForObject(
                "SELECT id FROM system.rep_temp WHERE name = ?", Integer.class, name);
    }

    private void runMigrationStatements() throws SQLException {
        for (String sql : migrationStatements()) {
            try (Connection connection = openMigrationConnection();
                 Statement statement = connection.createStatement()) {
                statement.execute(sql);
            }
        }
    }

    private void hardDelete(int id) {
        jdbcTemplate.update("DELETE FROM system.rep_temp WHERE id = ?", id);
    }

    /** Every V63 statement, split on the semicolons the comments never contain. */
    private static List<String> migrationStatements() {
        try {
            String raw = new String(new ClassPathResource(MIGRATION).getInputStream()
                    .readAllBytes(), StandardCharsets.UTF_8);
            return java.util.Arrays.stream(raw.split(";"))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .collect(java.util.stream.Collectors.toList());
        } catch (IOException e) {
            throw new UncheckedIOException("V63 migration must stay on the classpath "
                    + "for the replay proof", e);
        }
    }

    /** Plain-JDBC connection (the migration runs outside the pooled datasource). */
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
