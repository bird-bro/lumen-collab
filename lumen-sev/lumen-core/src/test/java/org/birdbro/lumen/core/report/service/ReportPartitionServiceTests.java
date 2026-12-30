package org.birdbro.lumen.core.report.service;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.birdbro.common.exception.BusinessException;
import org.birdbro.lumen.core.KernelIntegrationTestBase;
import org.birdbro.lumen.core.exam.entity.ExamExecution;
import org.birdbro.lumen.core.exam.entity.ExamItemRef;
import org.birdbro.lumen.core.exam.entity.ExamOrder;
import org.birdbro.lumen.core.exam.entity.ExamOrderStatus;
import org.birdbro.lumen.core.exam.entity.ExamReport;
import org.birdbro.lumen.core.report.dto.ReportBundleView;
import org.birdbro.lumen.core.report.entity.ReportContent;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The manual partition adjustment proof (report-partition task 5; spec delta
 * exam-report ADDED "Manual Report Partition Adjustment"): merge folds the absorbed
 * rows into the kept row and deletes them (the union partition), split expands one
 * row per item, and the pre-writing window guard refuses a locked, written or 已出
 * order WHOLESALE - the exactly-once coverage re-proves on every write.
 *
 * @author birdbro
 */
class ReportPartitionServiceTests extends KernelIntegrationTestBase {

    private static final List<Integer> ITEMS = List.of(101, 102);

    @Autowired
    private ReportPartitionService partitionService;

    @Autowired
    private org.birdbro.lumen.core.exam.service.ExamOrderAggregateService aggregateService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** Seeds a SPLIT_ALL two-row order; returns {orderId, firstRowId, secondRowId}. */
    private Map.Entry<Integer, List<Integer>> seedTwoRows(int uid) {
        org.mockito.Mockito.when(settingPartitionStrategyApi.strategyMap())
                .thenReturn(org.birdbro.common.core.R.ofSuccess(
                        Collections.singletonMap("US", "SPLIT_ALL")));
        ExamOrder order = ExamOrder.builder()
                .patientUid(uid)
                .accessionNo("AC" + System.nanoTime())
                .status(ExamOrderStatus.REGISTERED)
                .examItems(Arrays.asList(
                        ExamItemRef.builder().itemId(101).itemName("肝胆胰脾").modality("US").build(),
                        ExamItemRef.builder().itemId(102).itemName("泌尿系").modality("US").build()))
                .build();
        Integer orderId = aggregateService.insertWithMembers(order,
                ExamExecution.builder().build(), ExamReport.builder().build());
        List<Integer> rowIds = jdbcTemplate.queryForList(
                "SELECT id FROM exam_report WHERE order_id = ? AND deleted = 0 "
                + "ORDER BY id", Integer.class, orderId);
        assertEquals(2, rowIds.size(), "the split seed carries two rows");
        return Map.entry(orderId, rowIds);
    }

    @Test
    void mergeFoldsAbsorbedRowsIntoTheKeptRow() {
        var seed = seedTwoRows(990201);
        Integer orderId = seed.getKey();
        Integer first = seed.getValue().get(0);
        Integer second = seed.getValue().get(1);

        ReportBundleView bundle = partitionService.merge(orderId, first, List.of(second));

        assertEquals(1, bundle.getInstances().size(), "the merge leaves ONE row");
        Integer rows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_report WHERE order_id = ? AND deleted = 0",
                Integer.class, orderId);
        assertEquals(1, rows, "the absorbed row is deleted");
        Integer itemIds = jdbcTemplate.queryForObject(
                "SELECT jsonb_array_length(item_ids) FROM exam_report WHERE id = ?",
                Integer.class, first);
        assertEquals(2, itemIds, "the kept row covers the union partition");
        Integer deleted = jdbcTemplate.queryForObject(
                "SELECT deleted FROM exam_report WHERE id = ?", Integer.class, second);
        assertEquals(1, deleted, "the absorbed row soft-deletes (history kept)");
    }

    @Test
    void splitExpandsOneRowPerItem() {
        var seed = seedTwoRows(990202);
        Integer orderId = seed.getKey();
        Integer first = seed.getValue().get(0);
        Integer second = seed.getValue().get(1);
        partitionService.merge(orderId, first, List.of(second));

        ReportBundleView bundle = partitionService.split(orderId, first);

        assertEquals(2, bundle.getInstances().size(), "the split restores one row per item");
        List<Integer> lengths = jdbcTemplate.queryForList(
                "SELECT jsonb_array_length(item_ids) FROM exam_report "
                + "WHERE order_id = ? AND deleted = 0 ORDER BY id", Integer.class, orderId);
        assertEquals(Arrays.asList(1, 1), lengths, "each row covers exactly one item");
    }

    @Test
    void splitASingleItemRowIsANoOp() {
        var seed = seedTwoRows(990203);
        Integer orderId = seed.getKey();
        Integer first = seed.getValue().get(0);

        ReportBundleView bundle = partitionService.split(orderId, first);

        assertEquals(2, bundle.getInstances().size(),
                "the single-item split is a no-op (already atomic)");
    }

    @Test
    void writtenContentRefusesTheWholeOrder() {
        var seed = seedTwoRows(990204);
        Integer orderId = seed.getKey();
        Integer first = seed.getValue().get(0);
        seedDocument(orderId, first);
        // one row drafted BEYOND the empty skeleton - the guard refuses the order
        jdbcTemplate.update(
                "UPDATE exam_report_document SET content = ?::jsonb WHERE report_id = ?",
                "{\"version\":1,\"sections\":[],\"findingsText\":\"已写所见\",\"impression\":\"\"}",
                first);

        BusinessException refused = assertThrows(BusinessException.class,
                () -> partitionService.merge(orderId, first,
                        List.of(seed.getValue().get(1))));
        assertTrue(refused.getMessage().contains("已有书写内容"),
                "the written-content guard names the refusal: " + refused.getMessage());
    }

    @Test
    void aHeldLockRefusesTheWholeOrder() {
        var seed = seedTwoRows(990205);
        Integer orderId = seed.getKey();
        Integer first = seed.getValue().get(0);
        seedDocument(orderId, first);
        jdbcTemplate.update(
                "UPDATE exam_report_document SET lock_owner_uid = 990205, lock_at = NOW()"
                + " WHERE report_id = ?", first);

        BusinessException refused = assertThrows(BusinessException.class,
                () -> partitionService.split(orderId, first));
        assertTrue(refused.getMessage().contains("报告锁定中"),
                "the lock guard names the refusal: " + refused.getMessage());
    }

    @Test
    void anIssuedRowRefusesTheWholeOrder() {
        var seed = seedTwoRows(990206);
        Integer orderId = seed.getKey();
        Integer first = seed.getValue().get(0);
        jdbcTemplate.update("UPDATE exam_report SET status = 'ISSUED' WHERE id = ?", first);

        BusinessException refused = assertThrows(BusinessException.class,
                () -> partitionService.merge(orderId, first,
                        List.of(seed.getValue().get(1))));
        assertTrue(refused.getMessage().contains("已有已出报告"),
                "the 已出 guard names the refusal: " + refused.getMessage());
    }

    @Test
    void foreignRowsRefuseByName() {
        var seed = seedTwoRows(990207);
        Integer orderId = seed.getKey();
        Integer first = seed.getValue().get(0);
        Integer second = seed.getValue().get(1);

        // a kept row that does not exist / an absorbed row equal to the kept row
        assertThrows(BusinessException.class,
                () -> partitionService.merge(orderId, 999999, List.of(second)));
        assertThrows(BusinessException.class,
                () -> partitionService.merge(orderId, first, List.of(first)));
        assertThrows(BusinessException.class,
                () -> partitionService.merge(orderId, first, Collections.emptyList()));
    }


    /** Creates the document row for a status row (the enter's skeleton shape). */
    private void seedDocument(Integer orderId, Integer repId) {
        jdbcTemplate.update(
                "INSERT INTO exam_report_document (order_id, report_id, item_ids, content,"
                + " status) VALUES (?, ?,"
                + " (SELECT COALESCE(jsonb_path_query_array(o.exam_items, '$[*].itemId'),"
                + " '[]'::jsonb) FROM exam_order o WHERE o.id = ?), '{}', 'IN_DIAGNOSIS')",
                orderId, repId, orderId);
    }
    private ReportContent skeleton() {
        return ReportContent.builder().version(1)
                .sections(new java.util.ArrayList<>()).build();
    }
}
