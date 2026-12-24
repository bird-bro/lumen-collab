package org.birdbro.lumen.system.setting;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * V73 body-tree merge proof (body-tree-unify task 1.1; spec deltas exam-setting
 * "Exam Body Group Columns" REMOVED / "Exam Body Columns" MODIFIED): the migration
 * DROPS a column and a table, so the verbatim double-replay of the V71 pattern is
 * impossible - the assertions pin the POST-BOOT merged shape only. Fresh-install
 * convergence is proven by the Flyway ledger itself (V29 create → V53 seed → V73
 * merge) on the shared test database: the context boot applies the full sequence
 * before any assertion runs.
 *
 * @author birdbro
 */
class BodyTreeMergeMigrationTests extends SettingIntegrationTestBase {

    /** The V53 seed band - the demo catalog bodies whose merged shape this pins. */
    private static final long SEED_BODY_FLOOR = 1011;
    private static final long SEED_BODY_CEILING = 1044;
    private static final long SEED_GROUP_COUNT = 23L;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private long count(String sql, Object... args) {
        Long rows = jdbcTemplate.queryForObject(sql, Long.class, args);
        return rows == null ? 0L : rows;
    }

    @Test
    void groupRegistryRetiresTableColumnAndKeepsZeroFks() {
        assertEquals(0L, count("SELECT COUNT(*) FROM information_schema.tables "
                        + "WHERE table_schema = 'system' AND table_name = 'exam_body_group'"),
                "the exam_body_group table must be gone after the merge");
        assertEquals(0L, count("SELECT COUNT(*) FROM information_schema.columns "
                        + "WHERE table_schema = 'system' AND table_name = 'exam_body' "
                        + "AND column_name = 'group_id'"),
                "exam_body.group_id must be gone - nesting is the sole hierarchy");
        assertEquals(0L, count("SELECT COUNT(*) FROM pg_constraint con "
                        + "JOIN pg_class rel ON rel.oid = con.conrelid "
                        + "JOIN pg_namespace ns ON ns.oid = rel.relnamespace "
                        + "WHERE ns.nspname = 'system' AND rel.relname = 'exam_body' "
                        + "AND con.contype = 'f'"),
                "the merge must not introduce any physical FK (the zero-FK contract)");
    }

    @Test
    void formerGroupsLiveAsTopLevelNodesCarryingGroupFields() {
        // V53 seed pair: the US group 腹部 (sort 1) anchors body 1011 肝胆胰脾.
        Map<String, Object> node = jdbcTemplate.queryForMap(
                "SELECT p.name, p.modality, p.sort, p.enable, p.up_id, p.code "
                        + "FROM system.exam_body b JOIN system.exam_body p ON p.id = b.up_id "
                        + "WHERE b.id = 1011");
        assertEquals("腹部", node.get("name"), "the former group's name rides the node");
        assertEquals("US", node.get("modality"), "the former group's modality rides the node");
        assertEquals(Integer.valueOf(1), node.get("sort"),
                "the former group's sort rides the node");
        assertEquals(Integer.valueOf(1), node.get("enable"),
                "the node carries the group's enable");
        assertNull(node.get("up_id"), "the merged node is TOP-LEVEL (up_id NULL)");
        assertNull(node.get("code"), "the merge's internal marker must be cleared from code");
        assertEquals("肝胆胰脾", jdbcTemplate.queryForObject(
                "SELECT name FROM system.exam_body WHERE id = 1011", String.class),
                "the body keeps its identity beneath the node");
    }

    @Test
    void everySeededBodyNestsBeneathItsOwnTopLevelNode() {
        // The V53 seed bodies were group-top-level (up_id NULL) - the merge flattens
        // them directly beneath their group's node (the tree editor re-shapes after).
        assertEquals(0L, count("SELECT COUNT(*) FROM system.exam_body b "
                        + "JOIN system.exam_body p ON p.id = b.up_id "
                        + "WHERE b.id BETWEEN ? AND ? AND (b.up_id IS NULL "
                        + "OR p.up_id IS NOT NULL OR p.modality <> b.modality)",
                SEED_BODY_FLOOR, SEED_BODY_CEILING),
                "every seeded body sits directly beneath a top-level same-modality node");
        assertEquals(34L, count("SELECT COUNT(*) FROM system.exam_body "
                        + "WHERE id BETWEEN ? AND ? AND up_id IS NOT NULL",
                SEED_BODY_FLOOR, SEED_BODY_CEILING),
                "none of the seeded bodies stays un-parented");
        assertEquals(SEED_GROUP_COUNT, count("SELECT COUNT(DISTINCT b.up_id) "
                        + "FROM system.exam_body b WHERE b.id BETWEEN ? AND ? "
                        + "AND b.up_id IS NOT NULL", SEED_BODY_FLOOR, SEED_BODY_CEILING),
                "the 23 former groups each merged into exactly one top-level node");
    }
}
