package org.birdbro.lumen.endo.station;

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

import org.birdbro.lumen.endo.EndoIntegrationTestBase;
import org.birdbro.lumen.endo.EndoTestEnv;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Content, grant, and re-run proofs for ledger V6. Ids are never assumed; anchors are
 * titles/components/perms only, and the workstation parent is mandatory.
 *
 * @author birdbro
 */
class EndoMenuSeedTests extends EndoIntegrationTestBase {

    private static final String W_ANCHOR_SQL =
            "SELECT id FROM system.menu_info "
            + "WHERE up_id = 0 AND type = 'W' AND title = '内镜工作站' AND deleted = 0";

    private static final List<String> BUTTON_PERMS = Arrays.asList(
            "endo:order:create", "endo:order:update", "endo:order:cancel");

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void bothPagesJoinTheEndoWorkstationTree() {
        Integer wCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM (" + W_ANCHOR_SQL + ") w", Integer.class);
        assertEquals(1, wCount.intValue(), "the ENDO workstation W node must exist once");

        for (String[] expected : Arrays.asList(
                new String[] {"registration", "endo/registration/index", "1"},
                new String[] {"worklist", "endo/worklist/index", "2"})) {
            List<Map<String, Object>> page = jdbcTemplate.queryForList(
                    "SELECT title, path, component, perms, sort FROM system.menu_info "
                    + "WHERE type = 'C' AND component = ? AND deleted = 0 "
                    + "AND up_id = (" + W_ANCHOR_SQL + ")", expected[1]);
            assertEquals(1, page.size(), expected[1] + " must exist exactly once");
            // the TITLE is never asserted: later ledgers legitimately rename it
            // (the V61 US twin, the user's V10 诊断列表→诊断) - component/path/perms/sort
            // are the contract
            assertEquals(expected[0], page.get(0).get("path"));
            assertEquals("endo:order:list", page.get(0).get("perms"));
            assertEquals(Integer.parseInt(expected[3]),
                    ((Number) page.get(0).get("sort")).intValue());
        }
    }

    @Test
    void buttonFamilyRidesTheRegistrationPage() {
        for (int i = 0; i < BUTTON_PERMS.size(); i++) {
            String perms = BUTTON_PERMS.get(i);
            List<Map<String, Object>> button = jdbcTemplate.queryForList(
                    "SELECT title, sort FROM system.menu_info "
                    + "WHERE type = 'F' AND perms = ? AND deleted = 0 "
                    + "AND up_id = (SELECT id FROM system.menu_info WHERE type = 'C' "
                    + "AND component = 'endo/registration/index' AND deleted = 0)", perms);
            assertEquals(1, button.size(), "exactly one " + perms + " button");
            assertEquals("新建/登记/取消".split("/")[i], button.get(0).get("title"));
            assertEquals(i + 1, ((Number) button.get(0).get("sort")).intValue());
        }
    }

    @Test
    void adminRoleHoldsTheWholeChain() {
        Integer grants = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM system.role_menu rm JOIN system.menu_info m "
                + "ON m.id = rm.menu_id WHERE rm.role_id = 1 AND rm.deleted = 0 "
                + "AND m.deleted = 0 AND ((m.type = 'W' AND m.title = '内镜工作站') "
                + "OR m.component IN ('endo/registration/index', 'endo/worklist/index') "
                + "OR m.perms IN ('endo:order:create', 'endo:order:update', "
                + "'endo:order:cancel'))", Integer.class);
        assertEquals(6, grants.intValue(), "role 1 holds W + two C pages + three F buttons");
    }

    @Test
    void seededNodeHoldersAlwaysHoldTheWorkstationAncestor() {
        Integer unanchored = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM system.role_menu rm JOIN system.menu_info m "
                + "ON m.id = rm.menu_id WHERE rm.deleted = 0 AND m.deleted = 0 "
                + "AND (m.component IN ('endo/registration/index', 'endo/worklist/index') "
                + "OR m.perms IN ('endo:order:create', 'endo:order:update', "
                + "'endo:order:cancel')) AND NOT EXISTS (SELECT 1 FROM system.role_menu anc "
                + "JOIN system.menu_info w ON w.id = anc.menu_id WHERE anc.role_id = rm.role_id "
                + "AND anc.deleted = 0 AND w.up_id = 0 AND w.type = 'W' "
                + "AND w.title = '内镜工作站' AND w.deleted = 0)", Integer.class);
        assertEquals(0, unanchored.intValue(),
                "every holder of a seeded node holds the W ancestor");
    }

    @Test
    void reExecutionIsARowCountNoOp() throws Exception {
        List<Map<String, Object>> before = seedState();
        reExecuteSeed();
        assertEquals(before, seedState(), "re-running V6 must change no menu/role row");
    }

    @Test
    void missingWorkstationAnchorBreaksLoudly() throws Exception {
        try (Connection connection = openMigrationConnection()) {
            connection.setAutoCommit(false);
            try (Statement statement = connection.createStatement()) {
                statement.execute("UPDATE system.menu_info SET deleted = 1 "
                        + "WHERE up_id = 0 AND type = 'W' AND title = '内镜工作站'");
                SQLException failure = assertThrows(SQLException.class,
                        () -> statement.execute(migrationStatements(
                                "/db/migration/V7__endo_menu_seed.sql").get(0)));
                assertTrue(failure.getMessage().contains("division by zero"),
                        "the guard fails with division by zero, not a silent skip");
            } finally {
                connection.rollback();
            }
        }
    }

    private List<Map<String, Object>> seedState() {
        return jdbcTemplate.queryForList(
                "SELECT (SELECT COUNT(*) FROM system.menu_info WHERE type = 'C' AND "
                + "component IN ('endo/registration/index', 'endo/worklist/index') "
                + "AND deleted = 0) AS page_rows, "
                + "(SELECT COUNT(*) FROM system.menu_info WHERE type = 'F' AND perms IN "
                + "('endo:order:create', 'endo:order:update', 'endo:order:cancel') "
                + "AND deleted = 0) AS button_rows, "
                + "(SELECT COUNT(*) FROM system.role_menu rm JOIN system.menu_info m ON "
                + "m.id = rm.menu_id WHERE rm.role_id = 1 AND rm.deleted = 0 AND m.deleted = 0 "
                + "AND ((m.type = 'W' AND m.title = '内镜工作站') OR m.component IN "
                + "('endo/registration/index', 'endo/worklist/index') OR m.perms IN "
                + "('endo:order:create', 'endo:order:update', 'endo:order:cancel'))) AS admin_grants");
    }

    private static void reExecuteSeed() throws SQLException {
        for (String sql : migrationStatements("/db/migration/V7__endo_menu_seed.sql")) {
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
            throw new java.io.UncheckedIOException(classPathFile + " must stay on the classpath", e);
        }
    }

    private static Connection openMigrationConnection() throws SQLException {
        EndoTestEnv env = EndoTestEnv.load();
        Map<String, String> required = env.require(EndoTestEnv.PG_HOST, EndoTestEnv.PG_PORT,
                EndoTestEnv.PG_USER, EndoTestEnv.PG_PASSWORD);
        String database = env.optional(EndoTestEnv.DB, EndoTestEnv.DEFAULT_DB);
        return DriverManager.getConnection("jdbc:postgresql://" + required.get(EndoTestEnv.PG_HOST)
                + ":" + required.get(EndoTestEnv.PG_PORT) + "/" + database
                + "?currentSchema=endo,public", required.get(EndoTestEnv.PG_USER),
                required.get(EndoTestEnv.PG_PASSWORD));
    }
}
