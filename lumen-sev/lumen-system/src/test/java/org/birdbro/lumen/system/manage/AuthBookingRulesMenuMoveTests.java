package org.birdbro.lumen.system.manage;

import java.sql.Connection;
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
 * The V62 booking-rules menu-move proof (the menu-name user ruling 2026-12-03):
 * the L1 设置 gains the L2 「预约规则」 group (icon {@code schedule}, stock AntD - the
 * antd-icons-first ruling), the 放号设置 leaf (ex 预约设置, renamed by the same perms
 * anchor) and the 号码规则 leaf re-parent into it OUT of 检查配置 / 系统→配置 - the
 * two halves of the booking pipeline's rule configuration (the slot policy decides
 * when/how much can be booked; the number rules decide how the numbers issue).
 * Every role holding either moved page receives the new group (the V32 carry-over
 * shape - TreeUtils drops subtrees whose ancestor chain is broken), the admin
 * auto-grant is the V51 NOT-EXISTS shape, and the statements re-execute as a
 * row-count no-op. The perms families NEVER move ({@code setting:slot:*} /
 * {@code system:number:*} stay the contract keys).
 *
 * @author birdbro
 */
class AuthBookingRulesMenuMoveTests extends AuthIntegrationTestBase {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void bookingRulesGroupSeededUnderSettings() {
        Map<String, Object> group = jdbcTemplate.queryForMap(
                "SELECT up_id, icon, sort FROM system.menu_info "
                        + "WHERE type = 'M' AND title = '预约规则' AND deleted = 0");
        Integer underDirectory = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM system.menu_info WHERE id = ? AND up_id = 0 "
                        + "AND type = 'M' AND title = '设置' AND deleted = 0",
                Integer.class, group.get("up_id"));
        assertEquals(1, underDirectory.intValue(),
                "the 预约规则 group must live under the 设置 directory");
        assertEquals("schedule", group.get("icon"),
                "the group rides the stock-AntD schedule glyph (antd-icons-first)");
        assertEquals(3, ((Number) group.get("sort")).intValue(),
                "the group sorts after 检查配置 (1) and 报告配置 (2)");
    }

    @Test
    void movedLeavesConvergeUnderTheNewGroup() {
        Integer groupId = jdbcTemplate.queryForObject(
                "SELECT id FROM system.menu_info WHERE type = 'M' AND title = '预约规则' "
                        + "AND deleted = 0", Integer.class);

        // the 放号设置 leaf: re-parented, renamed, sorts first - the slot F buttons
        // ride along (they hang off the C node, never re-addressed)
        Map<String, Object> slotLeaf = jdbcTemplate.queryForMap(
                "SELECT title, sort FROM system.menu_info "
                        + "WHERE type = 'C' AND perms = 'setting:slot:list' AND deleted = 0");
        // V83 (report-partition-sev) renames the leaf after the V62 move - the switch
        // column rides the page, so the title follows the content (登记设置)
        assertEquals("登记设置", slotLeaf.get("title"), "the V83 menu-name rename");
        assertEquals(1, ((Number) slotLeaf.get("sort")).intValue(), "the slot leaf sorts first");
        Integer slotButtons = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM system.menu_info WHERE up_id = (SELECT id "
                        + "FROM system.menu_info WHERE type = 'C' AND perms = 'setting:slot:list' "
                        + "AND deleted = 0) AND type = 'F' AND deleted = 0", Integer.class);
        // 3 slot buttons (V62) + 2 partition buttons (V79) ride the same C leaf
        assertEquals(5, slotButtons.intValue(), "the slot + partition F buttons ride along");

        // the 号码规则 leaf: re-parented second, the F buttons ride along
        Map<String, Object> numberLeaf = jdbcTemplate.queryForMap(
                "SELECT title, sort FROM system.menu_info "
                        + "WHERE type = 'C' AND perms = 'system:number:list' AND deleted = 0");
        assertEquals("号码规则", numberLeaf.get("title"), "the number leaf keeps its title");
        assertEquals(2, ((Number) numberLeaf.get("sort")).intValue(),
                "the number leaf sorts after the slot leaf");

        Integer parented = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM system.menu_info WHERE type = 'C' "
                        + "AND perms IN ('setting:slot:list', 'system:number:list') "
                        + "AND up_id = ? AND deleted = 0", Integer.class, groupId);
        assertEquals(2, parented.intValue(), "both leaves re-parent under the new group");
    }

    @Test
    void groupAdminAutoGranted() {
        Integer grant = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM system.role_menu rm JOIN system.menu_info m "
                        + "ON m.id = rm.menu_id AND m.deleted = 0 "
                        + "WHERE rm.role_id = 1 AND rm.deleted = 0 "
                        + "AND m.type = 'M' AND m.title = '预约规则'", Integer.class);
        assertEquals(1, grant.intValue(),
                "the admin role must hold the new group (the V51 NOT-EXISTS shape)");
    }

    @Test
    void moveReExecutionIsARowCountNoOp() throws SQLException {
        int nodesBefore = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM system.menu_info WHERE deleted = 0 AND "
                        + "(perms LIKE 'setting:slot:%' OR perms LIKE 'system:number:%' "
                        + "OR (type = 'M' AND title = '预约规则'))", Integer.class);
        int grantsBefore = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM system.role_menu rm JOIN system.menu_info m "
                        + "ON m.id = rm.menu_id AND m.deleted = 0 WHERE rm.role_id = 1 "
                        + "AND (m.perms LIKE 'setting:slot:%' OR m.perms LIKE 'system:number:%' "
                        + "OR (m.type = 'M' AND m.title = '预约规则'))", Integer.class);

        replayMigration("/db/migration/V62__booking_rules_group.sql", true);

        int nodesAfter = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM system.menu_info WHERE deleted = 0 AND "
                        + "(perms LIKE 'setting:slot:%' OR perms LIKE 'system:number:%' "
                        + "OR (type = 'M' AND title = '预约规则'))", Integer.class);
        int grantsAfter = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM system.role_menu rm JOIN system.menu_info m "
                        + "ON m.id = rm.menu_id AND m.deleted = 0 WHERE rm.role_id = 1 "
                        + "AND (m.perms LIKE 'setting:slot:%' OR m.perms LIKE 'system:number:%' "
                        + "OR (m.type = 'M' AND m.title = '预约规则'))", Integer.class);
        assertEquals(nodesBefore, nodesAfter, "the re-executed move must not add nodes");
        assertEquals(grantsBefore, grantsAfter, "the re-executed move must not add grants");
        assertTrue(nodesBefore >= 9,
                "the group + 2 leaves + 6 F buttons must exist");
    }

    // ---------------------------------------------------------------- helpers

    /** Strips comment lines, splits on semicolons, executes into the live schema
     *  (the CONTENT-guard discipline makes the replay a no-op). {@code skipUpdates}
     *  drops the converge UPDATE statements: the replay proves NO-OP ROW CREATION,
     *  and re-playing a historical converge against a LATER migration's converged
     *  shape (V83 renamed the leaf the V62 converge re-titles) would revert that
     *  later migration - not the property under proof. */
    private void replayMigration(String classPathFile, boolean skipUpdates)
            throws SQLException {
        try {
            String raw = new String(new ClassPathResource(classPathFile).getInputStream()
                    .readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            StringBuilder stripped = new StringBuilder();
            for (String line : raw.split("\n", -1)) {
                if (!line.trim().startsWith("--")) {
                    stripped.append(line).append('\n');
                }
            }
            List<String> statements = java.util.Arrays.stream(stripped.toString().split(";"))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .filter(s -> !(skipUpdates
                            && s.toUpperCase().startsWith("UPDATE")))
                    .collect(java.util.stream.Collectors.toList());
            for (String sql : statements) {
                try (Connection connection = openMigrationConnection();
                     Statement statement = connection.createStatement()) {
                    statement.execute(sql);
                }
            }
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(classPathFile + " must stay on the "
                    + "classpath for the re-execution proof", e);
        }
    }

    /** The live-schema connection (the AuthSlotConfigMenuSeedTests replay precedent -
     *  the same env contract, a plain duplicate to keep the suites decoupled). */
    private static Connection openMigrationConnection() throws SQLException {
        AuthTestEnv env = AuthTestEnv.load();
        Map<String, String> required = env.require(
                AuthTestEnv.PG_HOST, AuthTestEnv.PG_PORT,
                AuthTestEnv.PG_USER, AuthTestEnv.PG_PASSWORD);
        String database = env.optional(AuthTestEnv.DB, AuthTestEnv.DEFAULT_DB);
        String url = "jdbc:postgresql://" + required.get(AuthTestEnv.PG_HOST) + ":"
                + required.get(AuthTestEnv.PG_PORT) + "/" + database
                + "?currentSchema=system,public";
        return java.sql.DriverManager.getConnection(url, required.get(AuthTestEnv.PG_USER),
                required.get(AuthTestEnv.PG_PASSWORD));
    }
}
