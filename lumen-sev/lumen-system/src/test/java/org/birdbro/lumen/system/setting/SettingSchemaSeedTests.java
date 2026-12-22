package org.birdbro.lumen.system.setting;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Exam-setting schema migration proof (exam-setting-api task 1.2 as reshaped by
 * body-tree-unify; spec deltas exam-setting "Setting Schema Ownership" / "Exam Body
 * Columns" / "Exam Method Columns" / "Exam Item Columns" / "Exam Item Method Binding" /
 * "Report Template Columns"): the V29 migration creates the five surviving tables in
 * the {@code system} schema (serial Integer PK, EntityBase audit tail, zero physical
 * FKs), the partial unique indexes keep catalog identity unique among LIVE rows. The
 * group table/column pins retired with the V73 merge (BodyTreeMergeMigrationTests
 * pins the merged shape); the V29 re-execution proof retired with it (the V54
 * precedent - replaying a superseded ledger row resurrects dropped objects and
 * poisons the shared schema; Flyway never re-runs one).
 *
 * <p>Shared long-lived database: every assertion is an existence/shape check, never an
 * exact row count outside the migration's own (empty) seed set.</p>
 *
 * @author birdbro
 */
class SettingSchemaSeedTests extends SettingIntegrationTestBase {

    /** Audit tail every table carries (EntityBase columns, the ruled order). */
    private static final String[] AUDIT_TAIL = {
            "deleted", "create_by", "create_time", "update_by", "update_time"};

    private static final String[] BODY_COLUMNS = {
            "id", "modality", "up_id", "name", "code", "device_body_part",
            "sort", "enable", "remark"};
    private static final String[] METHOD_COLUMNS = {
            "id", "modality", "name", "code", "device_desc", "sort", "enable", "remark"};
    private static final String[] ITEM_COLUMNS = {
            "id", "modality", "exam", "code", "device_desc", "external_code", "body_id",
            "price", "rate",
            "tag", "score_rep", "score_aud", "is_common", "sort", "enable", "remark"};
    private static final String[] ITEM_METHOD_COLUMNS = {
            "id", "exam_id", "method_id"};
    private static final String[] TEMP_COLUMNS = {
            "id", "type", "owner_uid", "modality", "flag", "up_id", "body_id", "name",
            "finding", "impression", "content"};

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void settingTablesExistWithRuledColumns() {
        assertTableColumns("exam_body", concat(BODY_COLUMNS));
        assertTableColumns("exam_method", concat(METHOD_COLUMNS));
        assertTableColumns("exam_item", concat(ITEM_COLUMNS));
        assertTableColumns("exam_item_method", concat(ITEM_METHOD_COLUMNS));
        assertTableColumns("rep_temp", concat(TEMP_COLUMNS));

        // NOT NULL anchors the service relies on (spec column rulings).
        assertEquals("YES", columnNullability("exam_body", "up_id"),
                "exam_body.up_id stays nullable - nesting is optional");
        assertEquals("NO", columnNullability("exam_item", "body_id"),
                "exam_item.body_id must be NOT NULL");
        assertEquals("YES", columnNullability("exam_item", "score_rep"),
                "score_rep is an optional weight - NULL excludes the item from scoring");
        assertEquals("YES", columnNullability("rep_temp", "owner_uid"),
                "rep_temp.owner_uid is NULL for public rows, set for private rows");
    }

    @Test
    void externalMappingCodeColumnStaysNullableAndUnindexed() {
        // V37 (exam-item-external-code-sev): the generic external mapping code is an
        // OPTIONAL anchor - nullable varchar(32) with NO unique index. 打包计费 (one
        // HIS charge item ↔ several catalog items) is a legal multi-to-one mapping,
        // in deliberate contrast to the院内 code's live-row partial unique index.
        assertEquals("YES", columnNullability("exam_item", "external_code"),
                "external_code must stay nullable - external mapping is optional");
        Integer length = jdbcTemplate.queryForObject(
                "SELECT character_maximum_length FROM information_schema.columns "
                        + "WHERE table_schema = 'system' AND table_name = 'exam_item' "
                        + "AND column_name = 'external_code'",
                Integer.class);
        assertEquals(Integer.valueOf(32), length,
                "external_code must be varchar(32), aligned with the院内 code");
        Integer uniqueOnExternal = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM pg_indexes WHERE schemaname = 'system' "
                        + "AND tablename = 'exam_item' AND indexdef LIKE '%UNIQUE%' "
                        + "AND indexdef LIKE '%external_code%'",
                Integer.class);
        assertEquals(0, uniqueOnExternal.intValue(),
                "external_code must carry NO unique index (打包计费 multi-to-one is legal)");
    }

    @Test
    void settingTablesStayAtZeroPhysicalForeignKeys() {
        for (String table : new String[] {"exam_body", "exam_method",
                "exam_item", "exam_item_method", "rep_temp"}) {
            Integer fk = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM pg_constraint con "
                            + "JOIN pg_class rel ON rel.oid = con.conrelid "
                            + "JOIN pg_namespace ns ON ns.oid = rel.relnamespace "
                            + "WHERE ns.nspname = 'system' AND rel.relname = ? "
                            + "AND con.contype = 'f'",
                    Integer.class, table);
            assertEquals(0, fk.intValue(),
                    table + " must carry zero physical FKs - references are service-enforced");
        }
    }

    @Test
    void liveRowUniquenessIsPartialIndexBacked() {
        // (modality, code) item + method / (exam_id, method_id) join - all scoped to
        // LIVE rows (WHERE deleted = 0) so soft-deleted rows free their identity for
        // reuse. The group's live-name index retired with the V73 merge (the merged
        // tree carries no name-uniqueness backstop - the former groups' names were
        // already unique per modality among live rows).
        assertTrue(hasIndex("exam_item", "exam_item_live_code_uidx"),
                "the item live-code partial unique index must exist");
        assertTrue(hasIndex("exam_method", "exam_method_live_code_uidx"),
                "the method live-code partial unique index must exist");
        assertTrue(hasIndex("exam_item_method", "exam_item_method_uidx"),
                "the item-method join unique index must exist");

        Integer nonPartial = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM pg_indexes WHERE schemaname = 'system' "
                        + "AND indexname IN ('exam_item_live_code_uidx', "
                        + "'exam_method_live_code_uidx') "
                        + "AND position('deleted = 0' in indexdef) = 0",
                Integer.class);
        assertEquals(0, nonPartial.intValue(),
                "the catalog identity indexes must be PARTIAL (WHERE deleted = 0)");
    }

    // ===================== helpers =====================

    private void assertTableColumns(String table, String[] expected) {
        for (String column : expected) {
            Integer found = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM information_schema.columns "
                            + "WHERE table_schema = 'system' AND table_name = ? "
                            + "AND column_name = ?",
                    Integer.class, table, column);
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

    private String columnNullability(String table, String column) {
        return jdbcTemplate.queryForObject(
                "SELECT is_nullable FROM information_schema.columns "
                        + "WHERE table_schema = 'system' AND table_name = ? "
                        + "AND column_name = ?",
                String.class, table, column);
    }

    private boolean hasIndex(String table, String indexName) {
        Integer found = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM pg_indexes WHERE schemaname = 'system' "
                        + "AND tablename = ? AND indexname = ?",
                Integer.class, table, indexName);
        return found != null && found == 1;
    }

    private static String[] concat(String[] business) {
        String[] all = new String[business.length + AUDIT_TAIL.length];
        System.arraycopy(business, 0, all, 0, business.length);
        System.arraycopy(AUDIT_TAIL, 0, all, business.length, AUDIT_TAIL.length);
        return all;
    }
}
