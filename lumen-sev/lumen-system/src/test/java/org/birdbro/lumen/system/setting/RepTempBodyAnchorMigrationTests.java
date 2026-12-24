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
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * V71/V72 body-anchor migration proof (us-template-body-expand-sev task 1.1 +
 * the zero-FK contract repair; spec delta exam-setting "Report Template Columns"
 * - {@code rep_temp.body_id}): the column lands as a NULLABLE integer and the
 * setting schema's ZERO-PHYSICAL-FK ruling (SettingSchemaSeedTests - references
 * are service-enforced) retires the V71 physical FK via V72. The anchor is
 * service-validated (guardBodyAnchor - existence, enable, modality); no index
 * (the table is small, the expand-keys query runs per report open). Re-applying
 * both statements verbatim is a no-op (the IF NOT EXISTS / DROP IF EXISTS
 * replay discipline).
 *
 * @author birdbro
 */
class RepTempBodyAnchorMigrationTests extends SettingIntegrationTestBase {

    private static final String[] MIGRATIONS = {
            "/db/migration/V71__rep_temp_body_anchor.sql",
            "/db/migration/V72__rep_temp_body_anchor_fk_drop.sql"};

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void bodyIdColumnIsNullableIntegerWithTheExamBodyFk() {
        Map<String, Object> column = jdbcTemplate.queryForMap(
                "SELECT data_type, is_nullable FROM information_schema.columns "
                        + "WHERE table_schema = 'system' AND table_name = 'rep_temp' "
                        + "AND column_name = 'body_id'");
        assertEquals("integer", column.get("data_type"),
                "body_id must be an integer column");
        assertEquals("YES", column.get("is_nullable"),
                "body_id must stay NULLABLE - unbound folders are the normal state "
                        + "(the anchor is optional per design D1)");
        assertEquals(0, countBodyIdFks(),
                "zero physical FKs on the anchor column - references are "
                        + "service-enforced (the setting schema's zero-FK contract)");
    }

    @Test
    void migrationReplayIsANoOp() throws Exception {
        // Flyway applied V71+V72 at context boot - the pre-replay shape must already hold.
        assertEquals(0, countBodyIdFks(), "the FK is dropped before any replay (V72)");
        assertEquals("YES", jdbcTemplate.queryForObject(
                "SELECT is_nullable FROM information_schema.columns "
                        + "WHERE table_schema = 'system' AND table_name = 'rep_temp' "
                        + "AND column_name = 'body_id'", String.class),
                "the column is nullable before any replay");

        // Re-apply both statements verbatim: IF NOT EXISTS must skip, never stack;
        // DROP IF EXISTS must not fail on the already-dropped constraint.
        runMigrationStatements();
        runMigrationStatements();

        assertEquals(0, countBodyIdFks(),
                "the replay must NOT resurrect the dropped FK");
        assertEquals("YES", jdbcTemplate.queryForObject(
                "SELECT is_nullable FROM information_schema.columns "
                        + "WHERE table_schema = 'system' AND table_name = 'rep_temp' "
                        + "AND column_name = 'body_id'", String.class),
                "the replay must not change the column shape");
        assertTrue(countRepTempRows() >= 0, "the table survives the replay");
    }

    // ===================== helpers =====================

    /** The physical FKs covering rep_temp.body_id -> exam_body.id (via pg_constraint). */
    private int countBodyIdFks() {
        Integer fks = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM pg_constraint c "
                        + "JOIN pg_attribute a ON a.attrelid = c.conrelid "
                        + "AND a.attnum = ANY (c.conkey) "
                        + "WHERE c.contype = 'f' "
                        + "AND c.conrelid = 'system.rep_temp'::regclass "
                        + "AND c.confrelid = 'system.exam_body'::regclass "
                        + "AND a.attname = 'body_id'", Integer.class);
        return fks == null ? 0 : fks;
    }

    private int countRepTempRows() {
        Integer rows = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM system.rep_temp", Integer.class);
        return rows == null ? 0 : rows;
    }

    /** Both V71/V72 statements; line comments are stripped first so a `;` inside a
     *  comment can never split a comment fragment into a bogus statement. */
    private static List<String> migrationStatements() {
        try {
            StringBuilder bare = new StringBuilder();
            for (String path : MIGRATIONS) {
                String raw = new String(new ClassPathResource(path).getInputStream()
                        .readAllBytes(), StandardCharsets.UTF_8);
                raw.lines()
                        .map(line -> line.substring(0, line.indexOf("--") < 0
                                ? line.length() : line.indexOf("--")))
                        .forEach(line -> bare.append(line).append('\n'));
            }
            return java.util.Arrays.stream(bare.toString().split(";"))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .collect(java.util.stream.Collectors.toList());
        } catch (IOException e) {
            throw new UncheckedIOException("the V71/V72 migrations must stay on the "
                    + "classpath for the replay proof", e);
        }
    }

    private void runMigrationStatements() throws SQLException {
        for (String sql : migrationStatements()) {
            try (Connection connection = openMigrationConnection();
                 Statement statement = connection.createStatement()) {
                statement.execute(sql);
            }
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
