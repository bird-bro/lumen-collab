package org.birdbro.lumen.core.report;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.birdbro.lumen.core.KernelIntegrationTestBase;
import org.birdbro.lumen.core.KernelTestServerBootstrap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pins the report partition shapes (report-partition-sev task 1.1): both report tables
 * carry the {@code item_ids} jsonb partition (NOT NULL, appended last) and the retired
 * 1:1 order anchors are gone - no UNIQUE constraint on {@code order_id}.
 *
 * @author birdbro
 */
class ReportPartitionSchemaTests extends KernelIntegrationTestBase {

    private static final List<String> PARTITION_TABLES =
            List.of("exam_report", "exam_report_document");

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void partitionColumnIsNotNullJsonbAppendedLast() {
        for (String table : PARTITION_TABLES) {
            Map<String, Object> column = jdbcTemplate.queryForMap(
                    "SELECT data_type, is_nullable FROM information_schema.columns "
                    + "WHERE table_schema = ? AND table_name = ? AND column_name = 'item_ids'",
                    KernelTestServerBootstrap.CORE_SCHEMA, table);
            assertEquals("jsonb", column.get("data_type"), table + ".item_ids must be jsonb");
            assertEquals("NO", column.get("is_nullable"),
                    table + ".item_ids must be NOT NULL (the coverage partition is mandatory)");
            List<String> tail = jdbcTemplate.queryForList(
                    "SELECT column_name FROM information_schema.columns "
                    + "WHERE table_schema = ? AND table_name = ? "
                    + "ORDER BY ordinal_position DESC LIMIT 2", String.class,
                    KernelTestServerBootstrap.CORE_SCHEMA, table);
            // V10 appended report_id AFTER item_ids: the tail is [report_id, item_ids]
            // for exam_report_document; exam_report (no report_id) tails with item_ids
            if ("exam_report_document".equals(table)) {
                assertEquals(java.util.List.of("report_id", "item_ids"), tail,
                        table + " must append item_ids (V9) then report_id (V10) last");
            } else {
                assertEquals("item_ids", tail.get(0),
                        table + " must append item_ids last (ALTER reality)");
            }
        }
    }

    @Test
    void orderIdUniqueAnchorsAreRetired() {
        for (String table : PARTITION_TABLES) {
            Integer unique = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM pg_constraint con "
                    + "JOIN pg_class rel ON rel.oid = con.conrelid "
                    + "JOIN pg_namespace ns ON ns.oid = rel.relnamespace "
                    + "WHERE con.contype = 'u' AND rel.relname = ? "
                    + "AND ns.nspname = ?", Integer.class, table,
                    KernelTestServerBootstrap.CORE_SCHEMA);
            assertTrue(unique != null && unique == 0,
                    table + " must carry NO table-level UNIQUE after the partition retires "
                    + "the 1:1 order anchor (found " + unique + ")");
        }
    }

    @Test
    @org.springframework.transaction.annotation.Transactional
    void backfillJsonPathExtractsTheItemIdArray() {
        // the V9 backfill maps every pre-existing row to its order's full item id set
        // via jsonb_path_query_array(exam_items, '$[*].itemId') - pin that extraction
        // against a REAL serialized ExamItemRef payload (camelCase keys, numeric ids),
        // the riskiest assumption of the backfill
        jdbcTemplate.update(
                "INSERT INTO exam_order (accession_no, status, patient_uid, exam_items) "
                + "VALUES ('PART-BF-1', 'REGISTERED', 1, CAST(? AS jsonb))",
                "[{\"itemId\":11,\"itemName\":\"肝胆胰脾\",\"modality\":\"US\"},"
                + "{\"itemId\":12,\"itemName\":\"泌尿系\",\"modality\":\"US\"}]");
        Integer orderId = jdbcTemplate.queryForObject(
                "SELECT id FROM exam_order WHERE accession_no = 'PART-BF-1'", Integer.class);
        jdbcTemplate.update(
                "INSERT INTO exam_report (order_id, item_ids) VALUES (?, CAST(? AS jsonb))",
                orderId, "[11,12]");
        Integer covered = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_report r JOIN exam_order o ON o.id = r.order_id "
                + "WHERE o.accession_no = 'PART-BF-1' "
                + "AND r.item_ids = jsonb_path_query_array(o.exam_items, '$[*].itemId')",
                Integer.class);
        assertEquals(1, covered.intValue(),
                "the backfill extraction must reproduce the order's full item id array");
    }
}
