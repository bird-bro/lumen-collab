package org.birdbro.lumen.core.exam.service;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import org.birdbro.lumen.core.KernelIntegrationTestBase;
import org.birdbro.lumen.core.KernelTestServerBootstrap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pins the canonical operation-log shape added by kernel V6, including the post-V73
 * structured changes and snapshot columns.
 *
 * @author birdbro
 */
class OperationLogSchemaTests extends KernelIntegrationTestBase {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void canonicalOperationLogTableAndColumnsExist() {
        String schema = KernelTestServerBootstrap.CORE_SCHEMA;
        Integer tables = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables "
                        + "WHERE table_schema = ? AND table_name = 'exam_order_operation_log'",
                Integer.class, schema);
        assertEquals(1, tables, "kernel V6 creates exam_order_operation_log");

        List<String> columns = jdbcTemplate.queryForList(
                "SELECT column_name FROM information_schema.columns "
                        + "WHERE table_schema = ? AND table_name = 'exam_order_operation_log' "
                        + "ORDER BY ordinal_position", String.class, schema);
        assertEquals(List.of("id", "order_id", "report_id", "action", "detail",
                "operate_time", "deleted", "create_by", "create_time", "update_by",
                "update_time", "changes", "snapshot"), columns,
                "the canonical V6 column order must stay stable");

        String actionType = jdbcTemplate.queryForObject(
                "SELECT data_type || '(' || character_maximum_length || ')' "
                        + "FROM information_schema.columns WHERE table_schema = ? "
                        + "AND table_name = 'exam_order_operation_log' "
                        + "AND column_name = 'action'", String.class, schema);
        assertTrue("character varying(32)".equals(actionType),
                "the action token keeps the post-V73 varchar(32) width: " + actionType);
    }

    @Test
    void flywayRecordsKernelV6() {
        Integer ledgerRows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM " + KernelTestServerBootstrap.CORE_SCHEMA
                        + ".flyway_schema_history WHERE version = '6'", Integer.class);
        assertEquals(1, ledgerRows, "the kernel ledger records canonical V6");
    }
}
