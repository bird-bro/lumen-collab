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
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * Fresh-install proof for ledger V79: the registration page icon is content-keyed and
 * does not disturb the diagnosis sibling or the shared permission family.
 *
 * @author birdbro
 */
class UsRegisterMenuIconTests extends UsIntegrationTestBase {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void registrationPageCarriesTheRegisterIconWithoutTouchingItsSibling() {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT component, icon FROM system.menu_info "
                + "WHERE type = 'C' AND component IN ('us/registration/index', "
                + "'us/worklist/index') AND deleted = 0 ORDER BY component");
        assertEquals(2, rows.size(), "both US C pages must exist");
        assertEquals("us/registration/index", rows.get(0).get("component"));
        assertEquals("register", rows.get(0).get("icon"),
                "the fresh-install registration page carries the register icon");
        assertEquals("us/worklist/index", rows.get(1).get("component"));
        assertEquals("worklist", rows.get(1).get("icon"),
                "the V60 diagnosis icon remains untouched");
    }

    @Test
    void reExecutionIsARowCountNoOp() throws Exception {
        List<Map<String, Object>> before = jdbcTemplate.queryForList(
                "SELECT id, icon, update_time FROM system.menu_info "
                + "WHERE type = 'C' AND component = 'us/registration/index' AND deleted = 0");

        reExecuteIconUpdate();

        List<Map<String, Object>> after = jdbcTemplate.queryForList(
                "SELECT id, icon, update_time FROM system.menu_info "
                + "WHERE type = 'C' AND component = 'us/registration/index' AND deleted = 0");
        assertNotEquals(0, before.size());
        assertEquals(before, after, "re-running V79 must not change the patched row");
    }

    private static void reExecuteIconUpdate() throws SQLException {
        for (String sql : migrationStatements("/db/migration/V79__us_register_menu_icon_fresh_install.sql")) {
            try (Connection connection = openMigrationConnection();
                 Statement statement = connection.createStatement()) {
                statement.execute(sql);
            }
        }
    }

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
            throw new java.io.UncheckedIOException(classPathFile
                    + " must stay on the classpath for the re-execution proof", e);
        }
    }

    private static Connection openMigrationConnection() throws SQLException {
        UsTestEnv env = UsTestEnv.load();
        Map<String, String> required = env.require(
                UsTestEnv.PG_HOST, UsTestEnv.PG_PORT,
                UsTestEnv.PG_USER, UsTestEnv.PG_PASSWORD);
        String database = env.optional(UsTestEnv.DB, UsTestEnv.DEFAULT_DB);
        return DriverManager.getConnection("jdbc:postgresql://" + required.get(UsTestEnv.PG_HOST)
                + ":" + required.get(UsTestEnv.PG_PORT) + "/" + database
                + "?currentSchema=us,public", required.get(UsTestEnv.PG_USER),
                required.get(UsTestEnv.PG_PASSWORD));
    }
}
